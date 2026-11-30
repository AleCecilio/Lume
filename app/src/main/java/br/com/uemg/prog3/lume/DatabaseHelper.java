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

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "voicelog.db";
    private static final int DB_VERSION = 1;

    private static final String T_DIARIOS = "diarios";
    private static final String T_REGISTROS = "registros_voz";

    // Ordenacoes da tela do diario
    public static final int ORDEM_RECENTE = 0;
    public static final int ORDEM_ANTIGA = 1;
    public static final int ORDEM_FAVORITOS = 2;
    public static final int ORDEM_TITULO = 3;

    // Colunas lidas por listarRegistros/listarFavoritos (alias r)
    private static final String COLUNAS = "r.id, r.diario_id, r.titulo, r.anotacao_texto, "
            + "r.caminho_arquivo, r.data_hora, r.duracao_ms, r.favorito";

    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    // Liga as chaves estrangeiras (vem desligado no SQLite)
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

        // Diario padrao para o app abrir ja utilizavel
        ContentValues cv = new ContentValues();
        cv.put("nome", "Diário Geral");
        cv.put("descricao", "Seus registros de voz do dia a dia");
        cv.put("cor_etiqueta", DiarioModel.CORES[0]);
        cv.put("data_criacao", agora());
        db.insert(T_DIARIOS, null, cv);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + T_REGISTROS);
        db.execSQL("DROP TABLE IF EXISTS " + T_DIARIOS);
        onCreate(db);
    }

    public static String agora() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    // ---------------- diarios ----------------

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

    // Apaga os .m4a do diario; os registros saem por CASCADE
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
        db.delete(T_REGISTROS, "diario_id = ?", args);
        db.delete(T_DIARIOS, "id = ?", args);
    }

    private static final String SQL_DIARIO = "SELECT d.id, d.nome, d.descricao, d.cor_etiqueta, "
            + "d.data_criacao, (SELECT COUNT(*) FROM " + T_REGISTROS + " r WHERE r.diario_id = d.id) "
            + "FROM " + T_DIARIOS + " d";

    private DiarioModel mapearDiario(Cursor c) {
        return new DiarioModel(c.getLong(0), c.getString(1), c.getString(2),
                c.getString(3), c.getString(4), c.getInt(5));
    }

    public List<DiarioModel> listarDiarios() {
        List<DiarioModel> lista = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(SQL_DIARIO + " ORDER BY d.id", null)) {
            while (c.moveToNext()) {
                lista.add(mapearDiario(c));
            }
        }
        return lista;
    }

    public DiarioModel buscarDiario(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(SQL_DIARIO + " WHERE d.id = ?",
                new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? mapearDiario(c) : null;
        }
    }

    private long primeiroDiarioId() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id FROM " + T_DIARIOS + " ORDER BY id LIMIT 1", null)) {
            return c.moveToFirst() ? c.getLong(0) : -1;
        }
    }

    // ---------------- registros ----------------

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

    private static String orderBy(int ordem) {
        switch (ordem) {
            case ORDEM_ANTIGA:
                return "r.data_hora ASC, r.id ASC";
            case ORDEM_FAVORITOS:
                return "r.favorito DESC, r.data_hora DESC, r.id DESC";
            case ORDEM_TITULO:
                return "r.titulo COLLATE NOCASE ASC, r.id ASC";
            default:
                return "r.data_hora DESC, r.id DESC";
        }
    }

    private AudioModel mapearRegistro(Cursor c) {
        return new AudioModel(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3),
                c.getString(4), c.getString(5), c.getLong(6), c.getInt(7) == 1);
    }

    // Registros de um diario, com busca (titulo ou nota) e filtro de favoritos
    public List<AudioModel> listarRegistros(long diarioId, String busca,
                                            boolean somenteFavoritos, int ordem) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUNAS
                + " FROM " + T_REGISTROS + " r WHERE r.diario_id = ?");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(diarioId));

        if (busca != null && !busca.isEmpty()) {
            sql.append(" AND (r.titulo LIKE ? OR r.anotacao_texto LIKE ?)");
            args.add("%" + busca + "%");
            args.add("%" + busca + "%");
        }
        if (somenteFavoritos) {
            sql.append(" AND r.favorito = 1");
        }
        sql.append(" ORDER BY ").append(orderBy(ordem));

        List<AudioModel> lista = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                lista.add(mapearRegistro(c));
            }
        }
        return lista;
    }

    // Favoritos de todos os diarios + nome do diario de origem e numero da pagina
    // (posicao na ordem padrao: mais recente primeiro)
    public List<AudioModel> listarFavoritos(String busca, int ordem) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUNAS + ", d.nome, "
                + "(SELECT COUNT(*) FROM " + T_REGISTROS + " r2 WHERE r2.diario_id = r.diario_id "
                + "AND (r2.data_hora > r.data_hora OR (r2.data_hora = r.data_hora AND r2.id > r.id))) + 1 "
                + "FROM " + T_REGISTROS + " r JOIN " + T_DIARIOS + " d ON d.id = r.diario_id "
                + "WHERE r.favorito = 1");
        List<String> args = new ArrayList<>();

        if (busca != null && !busca.isEmpty()) {
            sql.append(" AND (r.titulo LIKE ? OR r.anotacao_texto LIKE ?)");
            args.add("%" + busca + "%");
            args.add("%" + busca + "%");
        }
        sql.append(" ORDER BY ").append(orderBy(ordem));

        List<AudioModel> lista = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                AudioModel a = mapearRegistro(c);
                a.setOrigem(c.getString(8), c.getInt(9));
                lista.add(a);
            }
        }
        return lista;
    }

    public int contarFavoritos() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + T_REGISTROS + " WHERE favorito = 1", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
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

    // Arquivo fisico + linha do banco
    public void excluirRegistro(AudioModel a) {
        //noinspection ResultOfMethodCallIgnored
        new File(a.getCaminhoArquivo()).delete();
        getWritableDatabase().delete(T_REGISTROS, "id = ?", new String[]{String.valueOf(a.getId())});
    }

    // Importa uma vez os audios da v1 (SharedPreferences/JSON) para o primeiro diario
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
            // json antigo invalido, ignora
        }
        prefs.edit().remove("audios").apply();
    }
}
