package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;

/**
 * Encapsula o MediaRecorder: iniciar, pausar/retomar, parar e cancelar,
 * além do cronômetro (descontando o tempo em pausa).
 */
public class VoiceRecorder {

    private final Context context;
    private MediaRecorder recorder;
    private File file;
    private boolean recording = false;
    private boolean paused = false;
    private long elapsedBeforePause = 0;
    private long segmentStart = 0;

    public VoiceRecorder(Context context) {
        this.context = context;
    }

    public boolean isRecording() { return recording; }
    public boolean isPaused() { return paused; }

    public long getElapsedMillis() {
        return elapsedBeforePause + (paused ? 0 : SystemClock.elapsedRealtime() - segmentStart);
    }

    /** Cria o MediaRecorder sem usar o construtor depreciado no Android 12+. */
    @SuppressWarnings("deprecation")
    private MediaRecorder create() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new MediaRecorder(context)
                : new MediaRecorder();
    }

    /** Começa a gravar em "output". Retorna false se algo falhar. */
    public boolean start(File output) {
        file = output;
        try {
            recorder = create();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(128000);
            recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(output.getAbsolutePath());
            recorder.prepare();
            recorder.start();
        } catch (IOException | RuntimeException e) {
            release();
            deleteFile();
            return false;
        }
        recording = true;
        paused = false;
        elapsedBeforePause = 0;
        segmentStart = SystemClock.elapsedRealtime();
        return true;
    }

    /** Alterna entre pausar e retomar. Retorna false se não foi possível. */
    public boolean togglePause() {
        if (!recording) {
            return false;
        }
        try {
            if (paused) {
                recorder.resume();
                segmentStart = SystemClock.elapsedRealtime();
                paused = false;
            } else {
                recorder.pause();
                elapsedBeforePause += SystemClock.elapsedRealtime() - segmentStart;
                paused = true;
            }
        } catch (IllegalStateException e) {
            return false;
        }
        return true;
    }

    /** Finaliza a gravação. Retorna o arquivo pronto, ou null se ficou curta demais. */
    public File stop() {
        if (!recording) {
            return null;
        }
        recording = false;
        boolean ok = true;
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            ok = false; // stop() falha quando a gravação é muito curta
        }
        release();
        File result = file;
        file = null;
        if (!ok || result == null || !result.exists() || result.length() == 0) {
            if (result != null) {
                //noinspection ResultOfMethodCallIgnored
                result.delete();
            }
            return null;
        }
        return result;
    }

    /** Aborta a gravação e apaga o arquivo parcial. */
    public void cancel() {
        recording = false;
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException ignored) {
                // gravação curta demais: nada a aproveitar
            }
        }
        release();
        deleteFile();
    }

    private void release() {
        if (recorder != null) {
            recorder.release();
            recorder = null;
        }
    }

    private void deleteFile() {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        file = null;
    }
}
