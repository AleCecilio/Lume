package br.com.uemg.prog3.voicelog;

import java.util.Calendar;
import java.util.Locale;

/**
 * Modelo de dados de um registro de voz.
 * Guarda apenas metadados: o áudio em si fica em um arquivo .m4a
 * no armazenamento privado do app (getExternalFilesDir).
 */
public class AudioModel {

    private static final String[] MESES = {
            "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez"
    };

    private final long id;              // identificador único (timestamp de criação)
    private String title;               // título editável pelo usuário
    private final String filePath;      // caminho absoluto do arquivo de áudio
    private final long dateMillis;      // data/hora da gravação
    private final long durationMillis;  // duração total em milissegundos

    public AudioModel(long id, String title, String filePath, long dateMillis, long durationMillis) {
        this.id = id;
        this.title = title;
        this.filePath = filePath;
        this.dateMillis = dateMillis;
        this.durationMillis = durationMillis;
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getFilePath() {
        return filePath;
    }

    public long getDateMillis() {
        return dateMillis;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    /** Data no formato "25 Nov • 10:30". */
    public String getFormattedDate() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dateMillis);
        return String.format(Locale.US, "%02d %s • %02d:%02d",
                c.get(Calendar.DAY_OF_MONTH),
                MESES[c.get(Calendar.MONTH)],
                c.get(Calendar.HOUR_OF_DAY),
                c.get(Calendar.MINUTE));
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
