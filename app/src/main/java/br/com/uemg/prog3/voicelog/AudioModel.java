package br.com.uemg.prog3.voicelog;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Registro de voz (uma "página" do diário). Espelha a tabela registros_voz.
 * O áudio em si fica em um arquivo .m4a no armazenamento privado do app.
 */
public class AudioModel {

    private static final String[] MESES_CURTOS = {
            "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez"
    };
    private static final String[] MESES = {
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    };
    private static final String[] DIAS = {
            "Domingo", "Segunda-feira", "Terça-feira", "Quarta-feira",
            "Quinta-feira", "Sexta-feira", "Sábado"
    };

    private long id;
    private final long diarioId;
    private String titulo;
    private String anotacao;
    private final String caminhoArquivo;
    private final String dataHora;   // "yyyy-MM-dd HH:mm:ss"
    private final long duracaoMs;
    private boolean favorito;
    private final long dataMillis;   // dataHora convertida (calculada uma vez)

    public AudioModel(long id, long diarioId, String titulo, String anotacao,
                      String caminhoArquivo, String dataHora, long duracaoMs, boolean favorito) {
        this.id = id;
        this.diarioId = diarioId;
        this.titulo = titulo;
        this.anotacao = anotacao == null ? "" : anotacao;
        this.caminhoArquivo = caminhoArquivo;
        this.dataHora = dataHora;
        this.duracaoMs = duracaoMs;
        this.favorito = favorito;
        this.dataMillis = parse(dataHora);
    }

    private static long parse(String texto) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(texto);
            return d == null ? 0 : d.getTime();
        } catch (ParseException | NullPointerException e) {
            return 0;
        }
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getDiarioId() { return diarioId; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getAnotacao() { return anotacao; }
    public void setAnotacao(String anotacao) { this.anotacao = anotacao == null ? "" : anotacao; }
    public String getCaminhoArquivo() { return caminhoArquivo; }
    public String getDataHora() { return dataHora; }
    public long getDuracaoMs() { return duracaoMs; }
    public boolean isFavorito() { return favorito; }
    public void setFavorito(boolean favorito) { this.favorito = favorito; }

    /** Data curta para a lista: "25 Nov • 10:30". */
    public String getDataCurta() {
        Calendar c = calendar();
        return String.format(Locale.US, "%02d %s • %02d:%02d",
                c.get(Calendar.DAY_OF_MONTH), MESES_CURTOS[c.get(Calendar.MONTH)],
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    /** Cabeçalho de página de diário: "QUARTA-FEIRA, 25 DE NOVEMBRO DE 2026 • 10:30". */
    public String getDataCabecalho() {
        Calendar c = calendar();
        String texto = String.format(Locale.US, "%s, %d de %s de %d • %02d:%02d",
                DIAS[c.get(Calendar.DAY_OF_WEEK) - 1], c.get(Calendar.DAY_OF_MONTH),
                MESES[c.get(Calendar.MONTH)], c.get(Calendar.YEAR),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
        return texto.toUpperCase(new Locale("pt", "BR"));
    }

    private Calendar calendar() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dataMillis);
        return c;
    }

    /** Converte milissegundos em "mm:ss" (ou "h:mm:ss" para mais de uma hora). */
    public static String formatDuration(long millis) {
        long totalSeconds = millis / 1000;
        long h = totalSeconds / 3600;
        long m = (totalSeconds % 3600) / 60;
        long s = totalSeconds % 60;
        if (h > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        }
        return String.format(Locale.US, "%02d:%02d", m, s);
    }
}
