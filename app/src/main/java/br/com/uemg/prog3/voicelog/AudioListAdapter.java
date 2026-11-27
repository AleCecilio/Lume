package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/**
 * Modo LISTA (bloco de notas): um card por registro, com play, SeekBar,
 * favorito e menu (renomear / compartilhar / excluir).
 */
public class AudioListAdapter extends RecyclerView.Adapter<AudioListAdapter.AudioViewHolder>
        implements PlayerController.Listener {

    private static final int MENU_RENAME = 1;
    private static final int MENU_SHARE = 2;
    private static final int MENU_DELETE = 3;

    private final Context context;
    private final List<AudioModel> audios;
    private final PlayerController player;
    private final AudioActionListener actions;

    private AudioViewHolder activeHolder;
    private boolean userSeeking = false;

    public AudioListAdapter(Context context, List<AudioModel> audios,
                            PlayerController player, AudioActionListener actions) {
        this.context = context;
        this.audios = audios;
        this.player = player;
        this.actions = actions;
    }

    @NonNull
    @Override
    public AudioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_audio, parent, false);
        return new AudioViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull AudioViewHolder h, int position) {
        AudioModel audio = audios.get(position);
        boolean loaded = player.isLoaded(audio.getId());
        boolean playing = player.isPlaying(audio.getId());

        h.boundId = audio.getId();
        h.tvTitle.setText(audio.getTitulo());
        h.tvDate.setText(audio.getDataCurta());
        h.tvDuration.setText(AudioModel.formatDuration(audio.getDuracaoMs()));

        h.btnPlay.setSelected(playing);
        h.ivPlay.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);

        h.ivFav.setImageResource(audio.isFavorito() ? R.drawable.ic_star : R.drawable.ic_star_outline);
        h.ivFav.setColorFilter(ContextCompat.getColor(context,
                audio.isFavorito() ? R.color.chess_amber : R.color.text_secondary));

        h.seekBar.setMax((int) audio.getDuracaoMs());
        h.seekBar.setProgress(loaded ? player.getPosition() : 0);

        if (loaded) {
            activeHolder = h;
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

    // --- Atualizações vindas do PlayerController ---

    @Override
    public void onPlaybackChanged(long audioId) {
        notifyAudioChanged(audioId);
    }

    @Override
    public void onPlaybackProgress(long audioId, int positionMs) {
        if (activeHolder != null && activeHolder.boundId == audioId && !userSeeking) {
            activeHolder.seekBar.setProgress(positionMs);
        }
    }

    /** Redesenha apenas o item deste registro. */
    public void notifyAudioChanged(long audioId) {
        for (int i = 0; i < audios.size(); i++) {
            if (audios.get(i).getId() == audioId) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    class AudioViewHolder extends RecyclerView.ViewHolder {
        final View btnPlay;
        final ImageView ivPlay;
        final ImageView ivFav;
        final TextView tvTitle;
        final TextView tvDate;
        final TextView tvDuration;
        final SeekBar seekBar;
        long boundId = -1;

        AudioViewHolder(@NonNull View itemView) {
            super(itemView);
            btnPlay = itemView.findViewById(R.id.btnPlay);
            ivPlay = itemView.findViewById(R.id.ivPlay);
            ivFav = itemView.findViewById(R.id.ivFav);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvDuration = itemView.findViewById(R.id.tvDuration);
            seekBar = itemView.findViewById(R.id.sbProgress);
            ImageView ivMore = itemView.findViewById(R.id.ivMore);

            // Toque no card: abre este registro como página do diário
            itemView.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) actions.onOpenPage(pos);
            });

            btnPlay.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) player.toggle(audios.get(pos));
            });

            ivFav.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) actions.onToggleFavorite(audios.get(pos));
            });

            ivMore.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                AudioModel audio = audios.get(pos);
                PopupMenu menu = new PopupMenu(context, v);
                menu.getMenu().add(0, MENU_RENAME, 0, R.string.menu_rename);
                menu.getMenu().add(0, MENU_SHARE, 1, R.string.menu_share);
                menu.getMenu().add(0, MENU_DELETE, 2, R.string.menu_delete);
                menu.setOnMenuItemClickListener(item -> {
                    switch (item.getItemId()) {
                        case MENU_RENAME:
                            actions.onRename(audio);
                            return true;
                        case MENU_SHARE:
                            actions.onShare(audio);
                            return true;
                        case MENU_DELETE:
                            actions.onDelete(audio);
                            return true;
                        default:
                            return false;
                    }
                });
                menu.show();
            });

            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    int pos = getBindingAdapterPosition();
                    if (pos == RecyclerView.NO_POSITION) return;
                    // Só dá para avançar o registro que está carregado no player
                    if (player.isLoaded(audios.get(pos).getId())) {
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
