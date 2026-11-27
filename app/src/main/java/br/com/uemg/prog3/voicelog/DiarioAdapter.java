package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** Adapter da estante: um card por sub-diário (caderno). */
public class DiarioAdapter extends RecyclerView.Adapter<DiarioAdapter.DiarioViewHolder> {

    public interface Listener {
        void onOpen(DiarioModel diario);

        void onEdit(DiarioModel diario);

        void onDelete(DiarioModel diario);
    }

    private final List<DiarioModel> diarios;
    private final Listener listener;

    public DiarioAdapter(List<DiarioModel> diarios, Listener listener) {
        this.diarios = diarios;
        this.listener = listener;
    }

    @NonNull
    @Override
    public DiarioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_diario, parent, false);
        return new DiarioViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull DiarioViewHolder h, int position) {
        DiarioModel d = diarios.get(position);
        Context ctx = h.itemView.getContext();

        h.viewTag.setBackgroundColor(d.getCorInt());
        h.tvNome.setText(d.getNome());

        String desc = d.getDescricao();
        boolean temDescricao = desc != null && !desc.trim().isEmpty();
        h.tvDescricao.setVisibility(temDescricao ? View.VISIBLE : View.GONE);
        h.tvDescricao.setText(desc);

        int total = d.getTotalRegistros();
        h.tvTotal.setText(total == 1
                ? ctx.getString(R.string.registros_one)
                : ctx.getString(R.string.registros_many, total));
    }

    @Override
    public int getItemCount() {
        return diarios.size();
    }

    class DiarioViewHolder extends RecyclerView.ViewHolder {
        final View viewTag;
        final TextView tvNome;
        final TextView tvDescricao;
        final TextView tvTotal;

        DiarioViewHolder(@NonNull View itemView) {
            super(itemView);
            viewTag = itemView.findViewById(R.id.viewTag);
            tvNome = itemView.findViewById(R.id.tvNome);
            tvDescricao = itemView.findViewById(R.id.tvDescricao);
            tvTotal = itemView.findViewById(R.id.tvTotal);

            itemView.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) listener.onOpen(diarios.get(pos));
            });
            itemView.findViewById(R.id.ivEdit).setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) listener.onEdit(diarios.get(pos));
            });
            itemView.findViewById(R.id.ivDelete).setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) listener.onDelete(diarios.get(pos));
            });
        }
    }
}
