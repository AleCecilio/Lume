package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.IOException;

/**
 * Controla a ÚNICA instância de MediaPlayer do app, compartilhada pela
 * lista e pelas páginas do diário. Avisa quem estiver ouvindo (adapters)
 * quando o estado muda e a cada 200 ms enquanto toca (para a SeekBar).
 */
public class PlayerController {

    public interface Listener {
        /** Play/pause/stop mudou para este registro: redesenhe o item. */
        void onPlaybackChanged(long audioId);

        /** Posição atual (ms) do registro que está tocando. */
        void onPlaybackProgress(long audioId, int positionMs);
    }

    public static final long NO_ID = -1L;
    private static final long TICK_MS = 200;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Listener listener;
    private MediaPlayer player;
    private long playingId = NO_ID;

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

    /** Este registro está carregado no player (tocando OU pausado)? */
    public boolean isLoaded(long id) {
        return player != null && playingId == id;
    }

    public boolean isPlaying(long id) {
        return isLoaded(id) && player.isPlaying();
    }

    public int getPosition() {
        return player != null ? player.getCurrentPosition() : 0;
    }

    /** Toca/pausa o registro. Se for outro registro, troca o player. */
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

        stop();
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            player.setDataSource(audio.getCaminhoArquivo());
            player.prepare(); // arquivo local e curto: prepare síncrono basta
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

    /** Para e libera o player (também chamado em onStop/onDestroy). */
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
