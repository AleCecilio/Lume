package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Adapter da lista de registros.
 * Garante UMA única instância de MediaPlayer ativa por vez, atualiza a SeekBar
 * em tempo real via Handler e trata renomear/excluir (registro + arquivo físico).
 */
public class AudioAdapter extends RecyclerView.Adapter<AudioAdapter.AudioViewHolder> {

    /** Avisa a Activity que a lista mudou (para salvar e atualizar contador). */
    public interface OnDataChangedListener {
        void onDataChanged();
    }

    private static final long NO_ID = -1L;
    private static final long TICK_MS = 200; // intervalo de atualização da SeekBar

    private final Context context;
    private final List<AudioModel> audios;
    private final OnDataChangedListener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private MediaPlayer player;            // única instância ativa
    private long playingId = NO_ID;        // id do registro carregado no player
    private AudioViewHolder activeHolder;  // holder atualmente visível desse registro
    private boolean userSeeking = false;   // usuário arrastando a SeekBar

    /** Atualiza a SeekBar do item ativo enquanto o áudio toca. */
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (player != null && player.isPlaying()) {
                if (activeHolder != null && !userSeeking) {
                    activeHolder.seekBar.setProgress(player.getCurrentPosition());
                }
                handler.postDelayed(this, TICK_MS);
            }
        }
    };

    public AudioAdapter(Context context, List<AudioModel> audios, OnDataChangedListener listener) {
        this.context = context;
        this.audios = audios;
        this.listener = listener;
    }

    @NonNull
    @Override
    public AudioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_audio, parent, false);
        return new AudioViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AudioViewHolder holder, int position) {
        AudioModel audio = audios.get(position);
        boolean isActive = audio.getId() == playingId && player != null;
        boolean isPlaying = isActive && player.isPlaying();

        holder.tvTitle.setText(audio.getTitle());
        holder.tvDate.setText(audio.getFormattedDate());
        holder.tvDuration.setText(AudioModel.formatDuration(audio.getDurationMillis()));

        // Quadrado verde só enquanto toca; pausado volta ao cinza com ícone de play
        holder.btnPlay.setSelected(isPlaying);
        holder.ivPlay.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);

        holder.seekBar.setMax((int) audio.getDurationMillis());
        holder.seekBar.setProgress(isActive ? player.getCurrentPosition() : 0);

        if (isActive) {
            activeHolder = holder;
        }
    }

    @Override
    public void onViewRecycled(@NonNull AudioViewHolder holder) {
        if (holder == activeHolder) {
            activeHolder = null;
        }
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return audios.size();
    }

    // ------------------------------------------------------------------
    // Reprodução
    // ------------------------------------------------------------------

    private void togglePlayback(AudioModel audio) {
        // Mesmo registro: alterna play/pause
        if (audio.getId() == playingId && player != null) {
            if (player.isPlaying()) {
                player.pause();
                handler.removeCallbacks(ticker);
            } else {
                player.start();
                handler.post(ticker);
            }
            notifyItemChangedById(audio.getId());
            return;
        }

        // Outro registro: encerra o anterior e cria um novo player
        stopPlayback();
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            player.setDataSource(audio.getFilePath());
            player.prepare(); // arquivo local e curto: prepare síncrono é suficiente
            player.setOnCompletionListener(mp -> stopPlayback());
            player.start();

            playingId = audio.getId();
            handler.post(ticker);
            notifyItemChangedById(playingId);
        } catch (IOException | RuntimeException e) {
            releasePlayer();
            Toast.makeText(context, R.string.playback_error, Toast.LENGTH_SHORT).show();
        }
    }

    /** Para e libera o player atual (chamado também pela Activity em onStop/onDestroy). */
    public void stopPlayback() {
        long previousId = playingId;
        releasePlayer();
        if (previousId != NO_ID) {
            notifyItemChangedById(previousId);
        }
    }

    private void releasePlayer() {
        handler.removeCallbacks(ticker);
        if (player != null) {
            player.release();
            player = null;
        }
        playingId = NO_ID;
        activeHolder = null;
        userSeeking = false;
    }

    // ------------------------------------------------------------------
    // Renomear / Excluir
    // ------------------------------------------------------------------

    private void showRenameDialog(AudioModel audio) {
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        input.setText(audio.getTitle());
        input.setSelectAllOnFocus(true);

        FrameLayout container = new FrameLayout(context);
        container.setPadding(dp(24), dp(8), dp(24), 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.rename_title)
                .setView(container)
                .setPositiveButton(R.string.action_save, (dialog, which) -> {
                    String newTitle = input.getText().toString().trim();
                    if (newTitle.isEmpty()) {
                        return; // mantém o título antigo
                    }
                    audio.setTitle(newTitle);
                    notifyItemChangedById(audio.getId());
                    listener.onDataChanged();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showDeleteDialog(AudioModel audio) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.delete_title)
                .setMessage(context.getString(R.string.delete_message, audio.getTitle()))
                .setPositiveButton(R.string.action_delete, (dialog, which) -> deleteAudio(audio))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void deleteAudio(AudioModel audio) {
        if (audio.getId() == playingId) {
            stopPlayback(); // libera o arquivo antes de apagar
        }
        File file = new File(audio.getFilePath());
        if (file.exists() && !file.delete()) {
            Toast.makeText(context, R.string.delete_error, Toast.LENGTH_SHORT).show();
        }
        int index = indexOfId(audio.getId());
        if (index >= 0) {
            audios.remove(index);
            notifyItemRemoved(index);
        }
        listener.onDataChanged();
    }

    // ------------------------------------------------------------------
    // Utilitários
    // ------------------------------------------------------------------

    private int indexOfId(long id) {
        for (int i = 0; i < audios.size(); i++) {
            if (audios.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    private void notifyItemChangedById(long id) {
        int index = indexOfId(id);
        if (index >= 0) {
            notifyItemChanged(index);
        }
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------
    // ViewHolder
    // ------------------------------------------------------------------

    class AudioViewHolder extends RecyclerView.ViewHolder {
        final View btnPlay;
        final ImageView ivPlay;
        final TextView tvTitle;
        final TextView tvDate;
        final TextView tvDuration;
        final SeekBar seekBar;

        AudioViewHolder(@NonNull View itemView) {
            super(itemView);
            btnPlay = itemView.findViewById(R.id.btnPlay);
            ivPlay = itemView.findViewById(R.id.ivPlay);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvDuration = itemView.findViewById(R.id.tvDuration);
            seekBar = itemView.findViewById(R.id.sbProgress);
            ImageView ivRename = itemView.findViewById(R.id.ivRename);
            ImageView ivDelete = itemView.findViewById(R.id.ivDelete);

            btnPlay.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    togglePlayback(audios.get(pos));
                }
            });
            ivRename.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    showRenameDialog(audios.get(pos));
                }
            });
            ivDelete.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    showDeleteDialog(audios.get(pos));
                }
            });

            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                    if (!fromUser) {
                        return;
                    }
                    int pos = getBindingAdapterPosition();
                    if (pos == RecyclerView.NO_POSITION) {
                        return;
                    }
                    // Só permite avançar o registro que está carregado no player
                    if (audios.get(pos).getId() == playingId && player != null) {
                        player.seekTo(progress);
                    } else {
                        sb.setProgress(0);
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar sb) {
                    userSeeking = true;
                }

                @Override
                public void onStopTrackingTouch(SeekBar sb) {
                    userSeeking = false;
                }
            });
        }
    }
}
