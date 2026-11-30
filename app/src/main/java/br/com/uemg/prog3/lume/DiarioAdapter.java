package br.com.uemg.prog3.voicelog;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

// Capas de caderno da estante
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

        // A cor do caderno tinge a capa de couro
        h.viewTint.setBackgroundTintList(ColorStateList.valueOf(d.getCorInt()));
        h.tvNome.setText(d.getNome());

        String desc = d.getDescricao();
        boolean temDescricao = desc != null && !desc.trim().isEmpty();
        h.tvDescricao.setVisibility(temDescricao ? View.VISIBLE : View.GONE);
        h.tvDescricao.setText(desc);

        int total = d.getTotalRegistros();
        h.tvTotal.setText(total == 1
                ? ctx.getString(R.string.registros_one)
                : ctx.getString(R.string.registros_many, total));

        // Favoritos e virtual: sem editar/excluir e com estrela na capa
        int acoes = d.isFavoritos() ? View.GONE : View.VISIBLE;
        h.ivEdit.setVisibility(acoes);
        h.ivDelete.setVisibility(acoes);
        h.ivEmblem.setImageResource(d.isFavoritos() ? R.drawable.ic_star : R.drawable.ic_book);
    }

    @Override
    public int getItemCount() {
        return diarios.size();
    }

    class DiarioViewHolder extends RecyclerView.ViewHolder {
        final View viewTint;
        final ImageView ivEmblem;
        final TextView tvNome;
        final TextView tvDescricao;
        final TextView tvTotal;
        final View ivEdit;
        final View ivDelete;

        DiarioViewHolder(@NonNull View itemView) {
            super(itemView);
            viewTint = itemView.findViewById(R.id.viewTint);
            ivEmblem = itemView.findViewById(R.id.ivEmblem);
            tvNome = itemView.findViewById(R.id.tvNome);
            tvDescricao = itemView.findViewById(R.id.tvDescricao);
            tvTotal = itemView.findViewById(R.id.tvTotal);
            ivEdit = itemView.findViewById(R.id.ivEdit);
            ivDelete = itemView.findViewById(R.id.ivDelete);

            itemView.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) listener.onOpen(diarios.get(pos));
            });
            ivEdit.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) listener.onEdit(diarios.get(pos));
            });
            ivDelete.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) listener.onDelete(diarios.get(pos));
            });
        }
    }
}
