package br.com.uemg.prog3.voicelog;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

// Estante: capas dos sub-diarios (mais o card virtual de Favoritos)
public class MainActivity extends AppCompatActivity implements DiarioAdapter.Listener {

    private DatabaseHelper db;
    private final List<DiarioModel> diarios = new ArrayList<>();
    private DiarioAdapter adapter;
    private TextView tvCount;
    private int totalDiariosReais = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_main);

        db = DatabaseHelper.getInstance(this);
        db.importarLegadoSePreciso(this);

        tvCount = findViewById(R.id.tvCount);
        RecyclerView rv = findViewById(R.id.rvDiarios);
        adapter = new DiarioAdapter(diarios, this);
        rv.setLayoutManager(new GridLayoutManager(this, 2));
        rv.setAdapter(adapter);

        findViewById(R.id.btnNew).setOnClickListener(v -> showDiarioDialog(null));
        setupInsets();
    }

    // Recarrega ao voltar: contadores e card de Favoritos podem ter mudado
    @Override
    protected void onResume() {
        super.onResume();
        recarregar();
    }

    private void setupInsets() {
        View root = findViewById(R.id.main);
        View topBar = findViewById(R.id.topBar);
        View footer = findViewById(R.id.footer);
        final int topBase = topBar.getPaddingTop();
        final int footerBase = footer.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            topBar.setPadding(topBar.getPaddingLeft(), topBase + bars.top,
                    topBar.getPaddingRight(), topBar.getPaddingBottom());
            footer.setPadding(footer.getPaddingLeft(), footer.getPaddingTop(),
                    footer.getPaddingRight(), footerBase + bars.bottom);
            v.setPadding(bars.left, 0, bars.right, 0);
            return insets;
        });
    }

    private void recarregar() {
        diarios.clear();
        List<DiarioModel> reais = db.listarDiarios();
        totalDiariosReais = reais.size();

        // Card de Favoritos so existe enquanto houver ao menos um favorito
        int favoritos = db.contarFavoritos();
        if (favoritos > 0) {
            diarios.add(DiarioModel.favoritos(favoritos,
                    getString(R.string.favoritos_nome), getString(R.string.favoritos_desc)));
        }
        diarios.addAll(reais);
        adapter.notifyDataSetChanged();

        tvCount.setText(totalDiariosReais == 1
                ? getString(R.string.cadernos_one)
                : getString(R.string.cadernos_many, totalDiariosReais));
    }

    @Override
    public void onOpen(DiarioModel diario) {
        Intent intent = new Intent(this, DiarioActivity.class);
        intent.putExtra(DiarioActivity.EXTRA_DIARIO_ID, diario.getId());
        startActivity(intent);
    }

    @Override
    public void onEdit(DiarioModel diario) {
        showDiarioDialog(diario);
    }

    @Override
    public void onDelete(DiarioModel diario) {
        // Sempre fica ao menos um diario para receber gravacoes
        if (totalDiariosReais <= 1) {
            Toast.makeText(this, R.string.error_last_diario, Toast.LENGTH_LONG).show();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_diario_title)
                .setMessage(getString(R.string.delete_diario_message,
                        diario.getNome(), diario.getTotalRegistros()))
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    db.excluirDiario(diario.getId());
                    recarregar();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    // existente == null cria um novo sub-diario
    private void showDiarioDialog(DiarioModel existente) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_diario, null);
        EditText etNome = view.findViewById(R.id.etNome);
        EditText etDescricao = view.findViewById(R.id.etDescricao);
        LinearLayout colorRow = view.findViewById(R.id.colorRow);

        final String[] corEscolhida = {existente != null
                ? existente.getCorEtiqueta() : DiarioModel.CORES[0]};

        if (existente != null) {
            etNome.setText(existente.getNome());
            etDescricao.setText(existente.getDescricao());
        }
        montarBolinhasDeCor(colorRow, corEscolhida);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existente == null ? R.string.dialog_diario_new_title
                        : R.string.dialog_diario_edit_title)
                .setView(view)
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialog.show();

        // Listener proprio para nao fechar o dialogo com nome vazio
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String nome = etNome.getText().toString().trim();
            if (nome.isEmpty()) {
                etNome.setError(getString(R.string.error_nome));
                return;
            }
            String descricao = etDescricao.getText().toString().trim();
            if (existente == null) {
                db.inserirDiario(nome, descricao, corEscolhida[0]);
            } else {
                existente.setNome(nome);
                existente.setDescricao(descricao);
                existente.setCorEtiqueta(corEscolhida[0]);
                db.atualizarDiario(existente);
            }
            dialog.dismiss();
            recarregar();
        });
    }

    // Bolinhas de cor; a selecionada ganha contorno branco
    private void montarBolinhasDeCor(LinearLayout row, String[] corEscolhida) {
        row.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int size = Math.round(36 * density);
        int margin = Math.round(10 * density);
        int stroke = Math.round(3 * density);

        for (String cor : DiarioModel.CORES) {
            View dot = new View(this);
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(Color.parseColor(cor));
            if (cor.equalsIgnoreCase(corEscolhida[0])) {
                shape.setStroke(stroke, Color.WHITE);
            }
            dot.setBackground(shape);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(margin);
            dot.setLayoutParams(lp);
            dot.setOnClickListener(v -> {
                corEscolhida[0] = cor;
                montarBolinhasDeCor(row, corEscolhida);
            });
            row.addView(dot);
        }
    }
}
