package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.IOException;

// Unico MediaPlayer do app, usado pela lista e pelas paginas
public class PlayerController {

    public interface Listener {
        void onPlaybackChanged(long audioId);

        void onPlaybackProgress(long audioId, int positionMs);
    }

    public static final long NO_ID = -1L;
    private static final long TICK_MS = 200;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Listener listener;
    private MediaPlayer player;
    private long playingId = NO_ID;

    // Avisa a posicao a cada 200 ms enquanto toca
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (player != null && player.isPlaying()) {
                if (listener != null) {
                    listener.onPlaybackProgress(playingId, player.getCurrentPosition());
                }
                handler.postDelayed(this, TICK_MS);
            }
        }
    };

    public PlayerController(Context context) {
        this.context = context;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public long getPlayingId() {
        return playingId;
    }

    // Carregado no player (tocando ou pausado)
    public boolean isLoaded(long id) {
        return player != null && playingId == id;
    }

    public boolean isPlaying(long id) {
        return isLoaded(id) && player.isPlaying();
    }

    public int getPosition() {
        return player != null ? player.getCurrentPosition() : 0;
    }

    public void toggle(AudioModel audio) {
        if (isLoaded(audio.getId())) {
            if (player.isPlaying()) {
                player.pause();
                handler.removeCallbacks(ticker);
            } else {
                player.start();
                handler.post(ticker);
            }
            notifyChanged(audio.getId());
            return;
        }

        // Outro audio: libera o player anterior antes de criar o novo
        stop();
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            player.setDataSource(audio.getCaminhoArquivo());
            player.prepare();
            player.setOnCompletionListener(mp -> stop());
            player.start();
            playingId = audio.getId();
            handler.post(ticker);
            notifyChanged(playingId);
        } catch (IOException | RuntimeException e) {
            release();
            Toast.makeText(context, R.string.playback_error, Toast.LENGTH_SHORT).show();
        }
    }

    public void seekTo(int positionMs) {
        if (player != null) {
            player.seekTo(positionMs);
        }
    }

    public void stop() {
        long previous = playingId;
        release();
        if (previous != NO_ID) {
            notifyChanged(previous);
        }
    }

    private void release() {
        handler.removeCallbacks(ticker);
        if (player != null) {
            player.release();
            player = null;
        }
        playingId = NO_ID;
    }

    private void notifyChanged(long id) {
        if (listener != null) {
            listener.onPlaybackChanged(id);
        }
    }
}
