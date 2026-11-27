package br.com.uemg.prog3.voicelog;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Camada de dados SQLite nativa (padrão clássico de aula: SQLiteOpenHelper).
 *
 * Tabelas:
 *  - diarios        : sub-diários / cadernos
 *  - registros_voz  : áudios (páginas), ligados a um diário por diario_id
 *
 * Ao excluir um diário, os registros caem em cascata (ON DELETE CASCADE) e os
 * arquivos .m4a são apagados por código (o SQLite não apaga arquivos).
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "voicelog.db";
    private static final int DB_VERSION = 1;

    private static final String T_DIARIOS = "diarios";
    private static final String T_REGISTROS = "registros_voz";

    private static DatabaseHelper instance;

    /** Uma única instância para o app todo (evita conexões duplicadas). */
    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    /** Ativa as chaves estrangeiras (desligadas por padrão no SQLite). */
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T_DIARIOS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "nome TEXT NOT NULL, "
                + "descricao TEXT, "
                + "cor_etiqueta TEXT, "
                + "data_criacao TEXT)");

        db.execSQL("CREATE TABLE " + T_REGISTROS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "diario_id INTEGER NOT NULL, "
                + "titulo TEXT NOT NULL, "
                + "anotacao_texto TEXT, "
                + "caminho_arquivo TEXT NOT NULL, "
                + "data_hora TEXT, "
                + "duracao_ms INTEGER, "
                + "favorito INTEGER DEFAULT 0, "
                + "FOREIGN KEY (diario_id) REFERENCES " + T_DIARIOS + "(id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX idx_registros_diario ON " + T_REGISTROS + "(diario_id)");

        // Sub-diário padrão: o app já abre funcional e nenhum registro fica órfão
        ContentValues cv = new ContentValues();
        cv.put("nome", "Diário Geral");
        cv.put("descricao", "Seus registros de voz do dia a dia");
        cv.put("cor_etiqueta", DiarioModel.CORES[0]);
        cv.put("data_criacao", agora());
        db.insert(T_DIARIOS, null, cv);
    }

    /** Versão didática: recria as tabelas. (Em produção, migraria os dados.) */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + T_REGISTROS);
        db.execSQL("DROP TABLE IF EXISTS " + T_DIARIOS);
        onCreate(db);
    }

    /** Data/hora atual no formato guardado no banco. */
    public static String agora() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    // ==================================================================
    // DIÁRIOS
    // ==================================================================

    public long inserirDiario(String nome, String descricao, String cor) {
        ContentValues cv = new ContentValues();
        cv.put("nome", nome);
        cv.put("descricao", descricao);
        cv.put("cor_etiqueta", cor);
        cv.put("data_criacao", agora());
        return getWritableDatabase().insert(T_DIARIOS, null, cv);
    }

    public void atualizarDiario(DiarioModel d) {
        ContentValues cv = new ContentValues();
        cv.put("nome", d.getNome());
        cv.put("descricao", d.getDescricao());
        cv.put("cor_etiqueta", d.getCorEtiqueta());
        getWritableDatabase().update(T_DIARIOS, cv, "id = ?", new String[]{String.valueOf(d.getId())});
    }

    /** Apaga os arquivos de áudio do diário, os registros e o próprio diário. */
    public void excluirDiario(long id) {
        SQLiteDatabase db = getWritableDatabase();
        String[] args = {String.valueOf(id)};
        try (Cursor c = db.rawQuery(
                "SELECT caminho_arquivo FROM " + T_REGISTROS + " WHERE diario_id = ?", args)) {
            while (c.moveToNext()) {
                //noinspection ResultOfMethodCallIgnored
                new File(c.getString(0)).delete();
            }
        }
        db.delete(T_REGISTROS, "diario_id = ?", args); // garantia extra além do CASCADE
        db.delete(T_DIARIOS, "id = ?", args);
    }

    public List<DiarioModel> listarDiarios() {
        List<DiarioModel> lista = new ArrayList<>();
        String sql = "SELECT d.id, d.nome, d.descricao, d.cor_etiqueta, d.data_criacao, "
                + "(SELECT COUNT(*) FROM " + T_REGISTROS + " r WHERE r.diario_id = d.id) "
                + "FROM " + T_DIARIOS + " d ORDER BY d.id";
        try (Cursor c = getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) {
                lista.add(new DiarioModel(c.getLong(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getString(4), c.getInt(5)));
            }
        }
        return lista;
    }

    /** Retorna o diário ou null se não existir. */
    public DiarioModel buscarDiario(long id) {
        String sql = "SELECT d.id, d.nome, d.descricao, d.cor_etiqueta, d.data_criacao, "
                + "(SELECT COUNT(*) FROM " + T_REGISTROS + " r WHERE r.diario_id = d.id) "
                + "FROM " + T_DIARIOS + " d WHERE d.id = ?";
        try (Cursor c = getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(id)})) {
            if (c.moveToFirst()) {
                return new DiarioModel(c.getLong(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getString(4), c.getInt(5));
            }
        }
        return null;
    }

    private long primeiroDiarioId() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM " + T_DIARIOS + " ORDER BY id LIMIT 1", null)) {
            return c.moveToFirst() ? c.getLong(0) : -1;
        }
    }

    // ==================================================================
    // REGISTROS DE VOZ
    // ==================================================================

    /** Insere e devolve o novo id (ou -1 em caso de erro). */
    public long inserirRegistro(AudioModel a) {
        ContentValues cv = new ContentValues();
        cv.put("diario_id", a.getDiarioId());
        cv.put("titulo", a.getTitulo());
        cv.put("anotacao_texto", a.getAnotacao());
        cv.put("caminho_arquivo", a.getCaminhoArquivo());
        cv.put("data_hora", a.getDataHora());
        cv.put("duracao_ms", a.getDuracaoMs());
        cv.put("favorito", a.isFavorito() ? 1 : 0);
        return getWritableDatabase().insert(T_REGISTROS, null, cv);
    }

    /**
     * Lista os registros de um diário, do mais recente para o mais antigo.
     * @param busca           texto procurado no título OU na anotação (vazio = sem filtro)
     * @param somenteFavoritos true = só os marcados com estrela
     */
    public List<AudioModel> listarRegistros(long diarioId, String busca, boolean somenteFavoritos) {
        StringBuilder where = new StringBuilder("diario_id = ?");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(diarioId));

        if (busca != null && !busca.isEmpty()) {
            where.append(" AND (titulo LIKE ? OR anotacao_texto LIKE ?)");
            String like = "%" + busca + "%";
            args.add(like);
            args.add(like);
        }
        if (somenteFavoritos) {
            where.append(" AND favorito = 1");
        }

        List<AudioModel> lista = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(T_REGISTROS, null, where.toString(),
                args.toArray(new String[0]), null, null, "data_hora DESC, id DESC")) {
            while (c.moveToNext()) {
                lista.add(new AudioModel(
                        c.getLong(c.getColumnIndexOrThrow("id")),
                        c.getLong(c.getColumnIndexOrThrow("diario_id")),
                        c.getString(c.getColumnIndexOrThrow("titulo")),
                        c.getString(c.getColumnIndexOrThrow("anotacao_texto")),
                        c.getString(c.getColumnIndexOrThrow("caminho_arquivo")),
                        c.getString(c.getColumnIndexOrThrow("data_hora")),
                        c.getLong(c.getColumnIndexOrThrow("duracao_ms")),
                        c.getInt(c.getColumnIndexOrThrow("favorito")) == 1));
            }
        }
        return lista;
    }

    public void atualizarTitulo(long id, String titulo) {
        atualizarCampo(id, "titulo", titulo);
    }

    public void atualizarAnotacao(long id, String texto) {
        atualizarCampo(id, "anotacao_texto", texto);
    }

    public void atualizarFavorito(long id, boolean favorito) {
        ContentValues cv = new ContentValues();
        cv.put("favorito", favorito ? 1 : 0);
        getWritableDatabase().update(T_REGISTROS, cv, "id = ?", new String[]{String.valueOf(id)});
    }

    private void atualizarCampo(long id, String coluna, String valor) {
        ContentValues cv = new ContentValues();
        cv.put(coluna, valor);
        getWritableDatabase().update(T_REGISTROS, cv, "id = ?", new String[]{String.valueOf(id)});
    }

    /** Apaga o arquivo físico e a linha do banco. */
    public void excluirRegistro(AudioModel a) {
        //noinspection ResultOfMethodCallIgnored
        new File(a.getCaminhoArquivo()).delete();
        getWritableDatabase().delete(T_REGISTROS, "id = ?", new String[]{String.valueOf(a.getId())});
    }

    // ==================================================================
    // MIGRAÇÃO da versão 1 (SharedPreferences/JSON) -> SQLite
    // ==================================================================

    /** Importa, uma única vez, os registros antigos para o primeiro sub-diário. */
    public void importarLegadoSePreciso(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("voicelog_prefs", Context.MODE_PRIVATE);
        String json = prefs.getString("audios", null);
        if (json == null) {
            return;
        }
        long diarioId = primeiroDiarioId();
        if (diarioId < 0) {
            return;
        }
        try {
            JSONArray array = new JSONArray(json);
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                String path = o.getString("filePath");
                if (!new File(path).exists()) {
                    continue;
                }
                inserirRegistro(new AudioModel(0, diarioId, o.getString("title"), "", path,
                        fmt.format(new Date(o.getLong("dateMillis"))),
                        o.getLong("durationMillis"), false));
            }
        } catch (JSONException e) {
            // JSON antigo corrompido: ignora
        }
        prefs.edit().remove("audios").apply();
    }
}
