package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * Modo PÁGINAS: cada registro é uma página de diário com cabeçalho de data,
 * título, player completo (play, SeekBar, tempo decorrido/total) e bloco de notas.
 */
public class AudioPageAdapter extends RecyclerView.Adapter<AudioPageAdapter.PageViewHolder>
        implements PlayerController.Listener {

    private final Context context;
    private final List<AudioModel> audios;
    private final PlayerController player;
    private final AudioActionListener actions;

    private PageViewHolder activeHolder;
    private boolean userSeeking = false;

    public AudioPageAdapter(Context context, List<AudioModel> audios,
                            PlayerController player, AudioActionListener actions) {
        this.context = context;
        this.audios = audios;
        this.player = player;
        this.actions = actions;
    }

    @NonNull
    @Override
    public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_page_diario, parent, false);
        return new PageViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull PageViewHolder h, int position) {
        AudioModel audio = audios.get(position);
        boolean loaded = player.isLoaded(audio.getId());
        boolean playing = player.isPlaying(audio.getId());

        h.boundId = audio.getId();
        h.tvPageDate.setText(audio.getDataCabecalho());
        h.tvPageTitle.setText(audio.getTitulo());

        h.ivFav.setImageResource(audio.isFavorito() ? R.drawable.ic_star : R.drawable.ic_star_outline);
        h.ivFav.setColorFilter(ContextCompat.getColor(context,
                audio.isFavorito() ? R.color.chess_amber : R.color.text_secondary));

        h.btnPlay.setSelected(playing);
        h.ivPlay.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);

        int pos = loaded ? player.getPosition() : 0;
        h.seekBar.setMax((int) audio.getDuracaoMs());
        h.seekBar.setProgress(pos);
        h.tvElapsed.setText(AudioModel.formatDuration(pos));
        h.tvTotal.setText(AudioModel.formatDuration(audio.getDuracaoMs()));

        // "binding" evita que o setText abaixo seja gravado como se o usuário tivesse digitado
        h.binding = true;
        h.etNote.setText(audio.getAnotacao());
        h.binding = false;

        if (loaded) {
            activeHolder = h;
        }
    }

    @Override
    public void onViewRecycled(@NonNull PageViewHolder holder) {
        if (holder == activeHolder) {
            activeHolder = null;
        }
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return audios.size();
    }

    @Override
    public void onPlaybackChanged(long audioId) {
        notifyAudioChanged(audioId);
    }

    @Override
    public void onPlaybackProgress(long audioId, int positionMs) {
        if (activeHolder != null && activeHolder.boundId == audioId && !userSeeking) {
            activeHolder.seekBar.setProgress(positionMs);
            activeHolder.tvElapsed.setText(AudioModel.formatDuration(positionMs));
        }
    }

    /** Redesenha apenas a página deste registro. */
    public void notifyAudioChanged(long audioId) {
        for (int i = 0; i < audios.size(); i++) {
            if (audios.get(i).getId() == audioId) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    class PageViewHolder extends RecyclerView.ViewHolder {
        final TextView tvPageDate;
        final TextView tvPageTitle;
        final ImageView ivFav;
        final View btnPlay;
        final ImageView ivPlay;
        final SeekBar seekBar;
        final TextView tvElapsed;
        final TextView tvTotal;
        final EditText etNote;
        long boundId = -1;
        boolean binding = false;

        PageViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPageDate = itemView.findViewById(R.id.tvPageDate);
            tvPageTitle = itemView.findViewById(R.id.tvPageTitle);
            ivFav = itemView.findViewById(R.id.ivFav);
            btnPlay = itemView.findViewById(R.id.btnPlay);
            ivPlay = itemView.findViewById(R.id.ivPlay);
            seekBar = itemView.findViewById(R.id.sbProgress);
            tvElapsed = itemView.findViewById(R.id.tvElapsed);
            tvTotal = itemView.findViewById(R.id.tvTotal);
            etNote = itemView.findViewById(R.id.etNote);

            btnPlay.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) player.toggle(audios.get(pos));
            });
            ivFav.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) actions.onToggleFavorite(audios.get(pos));
            });
            itemView.findViewById(R.id.ivShare).setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) actions.onShare(audios.get(pos));
            });
            itemView.findViewById(R.id.ivRename).setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) actions.onRename(audios.get(pos));
            });
            itemView.findViewById(R.id.ivDelete).setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) actions.onDelete(audios.get(pos));
            });

            // Salva a nota a cada alteração (SQLite local: custo desprezível)
            etNote.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    if (binding) return;
                    int pos = getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        actions.onNoteChanged(audios.get(pos), s.toString());
                    }
                }
            });

            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    int pos = getBindingAdapterPosition();
                    if (pos == RecyclerView.NO_POSITION) return;
                    if (player.isLoaded(audios.get(pos).getId())) {
                        player.seekTo(progress);
                        tvElapsed.setText(AudioModel.formatDuration(progress));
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
