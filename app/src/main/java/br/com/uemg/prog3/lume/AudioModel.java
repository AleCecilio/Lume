package br.com.uemg.prog3.voicelog;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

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
    private final String dataHora; // yyyy-MM-dd HH:mm:ss
    private final long duracaoMs;
    private boolean favorito;
    private final long dataMillis;

    // Preenchidos so na consulta de favoritos
    private String origemNome;
    private int origemPagina;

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

    public void setOrigem(String nome, int pagina) {
        this.origemNome = nome;
        this.origemPagina = pagina;
    }

    public boolean hasOrigem() { return origemNome != null; }
    public String getOrigemNome() { return origemNome; }
    public int getOrigemPagina() { return origemPagina; }

    private Calendar calendar() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dataMillis);
        return c;
    }

    // "25 Nov • 10:30"
    public String getDataCurta() {
        Calendar c = calendar();
        return String.format(Locale.US, "%02d %s • %02d:%02d",
                c.get(Calendar.DAY_OF_MONTH), MESES_CURTOS[c.get(Calendar.MONTH)],
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    // "QUARTA-FEIRA, 25 DE NOVEMBRO DE 2026 • 10:30"
    public String getDataCabecalho() {
        Calendar c = calendar();
        String texto = String.format(Locale.US, "%s, %d de %s de %d • %02d:%02d",
                DIAS[c.get(Calendar.DAY_OF_WEEK) - 1], c.get(Calendar.DAY_OF_MONTH),
                MESES[c.get(Calendar.MONTH)], c.get(Calendar.YEAR),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
        return texto.toUpperCase(new Locale("pt", "BR"));
    }

    // mm:ss (ou h:mm:ss)
    public static String formatDuration(long millis) {
        long total = millis / 1000;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        if (h > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        }
        return String.format(Locale.US, "%02d:%02d", m, s);
    }
}
