package br.com.uemg.prog3.lume;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// Sub-diario aberto: modo caderno (ViewPager2) ou lista, busca, ordenacao e gravacao.
// Com id = ID_FAVORITOS mostra os favoritos de todos os diarios (sem gravar).
public class DiarioActivity extends AppCompatActivity implements AudioActionListener {

    public static final String EXTRA_DIARIO_ID = "diario_id";

    private static final String PREFS = "lume_prefs";
    private static final String KEY_PAGINAS = "modo_paginas";
    private static final String KEY_ORDEM = "ordenacao";
    private static final long TIMER_TICK_MS = 200;

    // Ids do menu Exibicao
    private static final int G_VIEW = 1;
    private static final int G_SORT = 2;
    private static final int M_NOTEBOOK = 100;
    private static final int M_LIST = 101;
    private static final int M_RECENT = 200;
    private static final int M_OLDEST = 201;
    private static final int M_FAV_FIRST = 202;
    private static final int M_TITLE = 203;

    private DatabaseHelper db;
    private DiarioModel diario;
    private boolean favoritosMode;
    private final List<AudioModel> registros = new ArrayList<>();

    private PlayerController player;
    private AudioListAdapter listAdapter;
    private AudioPageAdapter pageAdapter;
    private VoiceRecorder recorder;
    private SharedPreferences prefs;

    private ViewPager2 viewPager;
    private RecyclerView rvList;
    private View emptyState;
    private TextView tvEmpty;
    private View searchRow;
    private EditText etSearch;
    private ImageView btnFilterFav;

    private boolean modoPaginas = true;
    private int ordem = DatabaseHelper.ORDEM_RECENTE;
    private boolean somenteFavoritos = false;
    private String busca = "";

    // Painel de gravacao
    private BottomSheetDialog sheet;
    private TextView tvTimer;
    private TextView tvStatus;
    private TextView btnPause;
    private EditText etTitle;
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!recorder.isRecording()) {
                return;
            }
            if (tvTimer != null) {
                tvTimer.setText(AudioModel.formatDuration(recorder.getElapsedMillis()));
            }
            timerHandler.postDelayed(this, TIMER_TICK_MS);
        }
    };

    private final ActivityResultLauncher<String> micPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    openRecorderSheet();
                } else {
                    handlePermissionDenied();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));

        db = DatabaseHelper.getInstance(this);
        long id = getIntent().getLongExtra(EXTRA_DIARIO_ID, 0);
        favoritosMode = id == DiarioModel.ID_FAVORITOS;
        diario = favoritosMode
                ? DiarioModel.favoritos(0, getString(R.string.favoritos_nome), "")
                : db.buscarDiario(id);
        if (diario == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_diario);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        modoPaginas = prefs.getBoolean(KEY_PAGINAS, true);
        ordem = prefs.getInt(KEY_ORDEM, DatabaseHelper.ORDEM_RECENTE);

        recorder = new VoiceRecorder(this);
        player = new PlayerController(this);

        bindViews();
        setupAdapters();
        setupSearch();
        setupInsets();

        findViewById(R.id.btnNew).setOnClickListener(v -> onNewRecordingClicked());
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        findViewById(R.id.tvDisplay).setOnClickListener(this::showDisplayMenu);
        findViewById(R.id.ivSearch).setOnClickListener(v -> toggleSearch());

        ((TextView) findViewById(R.id.tvDiarioNome)).setText(diario.getNome());
        findViewById(R.id.colorStrip).setBackgroundColor(diario.getCorInt());

        // Em Favoritos nao ha gravacao nem filtro de favoritos
        if (favoritosMode) {
            btnFilterFav.setVisibility(View.GONE);
        }

        aplicarModo();
        recarregar();
    }

    private void bindViews() {
        viewPager = findViewById(R.id.viewPager);
        rvList = findViewById(R.id.rvList);
        emptyState = findViewById(R.id.emptyState);
        tvEmpty = findViewById(R.id.tvEmpty);
        searchRow = findViewById(R.id.searchRow);
        etSearch = findViewById(R.id.etSearch);
        btnFilterFav = findViewById(R.id.btnFilterFav);
    }

    private void setupAdapters() {
        listAdapter = new AudioListAdapter(this, registros, player, this);
        pageAdapter = new AudioPageAdapter(this, registros, player, this);

        rvList.setLayoutManager(new LinearLayoutManager(this));
        rvList.setAdapter(listAdapter);
        RecyclerView.ItemAnimator animator = rvList.getItemAnimator();
        if (animator instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) animator).setSupportsChangeAnimations(false);
        }

        viewPager.setAdapter(pageAdapter);
        viewPager.setPageTransformer(new PageFlipTransformer());
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                viewPager.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                // Libera o MediaPlayer ao trocar de pagina
                long tocando = player.getPlayingId();
                if (tocando != PlayerController.NO_ID && (position >= registros.size()
                        || registros.get(position).getId() != tocando)) {
                    player.stop();
                }
            }
        });

        player.setListener(new PlayerController.Listener() {
            @Override
            public void onPlaybackChanged(long audioId) {
                listAdapter.onPlaybackChanged(audioId);
                pageAdapter.onPlaybackChanged(audioId);
            }

            @Override
            public void onPlaybackProgress(long audioId, int positionMs) {
                listAdapter.onPlaybackProgress(audioId, positionMs);
                pageAdapter.onPlaybackProgress(audioId, positionMs);
            }
        });
    }

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                busca = s.toString().trim();
                recarregar();
            }
        });
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                return true;
            }
            return false;
        });

        btnFilterFav.setOnClickListener(v -> {
            somenteFavoritos = !somenteFavoritos;
            atualizarIconeFiltro();
            recarregar();
        });
    }

    private void toggleSearch() {
        boolean abrir = searchRow.getVisibility() != View.VISIBLE;
        searchRow.setVisibility(abrir ? View.VISIBLE : View.GONE);
        if (abrir) {
            etSearch.requestFocus();
            WindowCompat.getInsetsController(getWindow(), etSearch).show(WindowInsetsCompat.Type.ime());
        } else {
            // Fechar a busca limpa texto e filtro
            somenteFavoritos = false;
            atualizarIconeFiltro();
            etSearch.setText("");
            hideKeyboard();
        }
    }

    private void atualizarIconeFiltro() {
        btnFilterFav.setImageResource(somenteFavoritos ? R.drawable.ic_star : R.drawable.ic_star_outline);
        btnFilterFav.setColorFilter(ContextCompat.getColor(this,
                somenteFavoritos ? R.color.chess_amber : R.color.text_secondary));
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            WindowCompat.getInsetsController(getWindow(), focus).hide(WindowInsetsCompat.Type.ime());
            focus.clearFocus();
        }
    }

    // Em Favoritos o rodape de gravacao some; sem ele o root assume o inset da barra de navegacao
    private void setupInsets() {
        View root = findViewById(R.id.main);
        View topBar = findViewById(R.id.topBar);
        View footer = findViewById(R.id.footer);
        final int topBase = topBar.getPaddingTop();
        final int footerBase = footer.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());

            topBar.setPadding(topBar.getPaddingLeft(), topBase + bars.top,
                    topBar.getPaddingRight(), topBar.getPaddingBottom());
            footer.setVisibility(imeVisible || favoritosMode ? View.GONE : View.VISIBLE);
            footer.setPadding(footer.getPaddingLeft(), footer.getPaddingTop(),
                    footer.getPaddingRight(), footerBase + bars.bottom);

            int bottom = imeVisible ? ime.bottom : (favoritosMode ? bars.bottom : 0);
            v.setPadding(bars.left, 0, bars.right, bottom);
            return insets;
        });
    }

    // ---------------- exibicao: modo e ordenacao ----------------

    private void showDisplayMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        Menu m = menu.getMenu();

        m.add(0, 0, 0, R.string.menu_view_header).setEnabled(false);
        MenuItem caderno = m.add(G_VIEW, M_NOTEBOOK, 1, R.string.view_notebook);
        MenuItem lista = m.add(G_VIEW, M_LIST, 2, R.string.view_list);
        m.setGroupCheckable(G_VIEW, true, true);
        // Grupo exclusivo: setChecked(false) tambem marca o item, entao so o ativo e chamado
        (modoPaginas ? caderno : lista).setChecked(true);

        m.add(0, 0, 3, R.string.menu_sort_header).setEnabled(false);
        MenuItem recente = m.add(G_SORT, M_RECENT, 4, R.string.sort_recent);
        MenuItem antiga = m.add(G_SORT, M_OLDEST, 5, R.string.sort_oldest);
        MenuItem favoritos = m.add(G_SORT, M_FAV_FIRST, 6, R.string.sort_fav_first);
        MenuItem titulo = m.add(G_SORT, M_TITLE, 7, R.string.sort_title);
        m.setGroupCheckable(G_SORT, true, true);
        // Mesma regra: marca apenas a ordenacao atual (indices iguais aos das constantes ORDEM_*)
        MenuItem[] porOrdem = {recente, antiga, favoritos, titulo};
        porOrdem[Math.max(0, Math.min(ordem, porOrdem.length - 1))].setChecked(true);

        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case M_NOTEBOOK:
                    modoPaginas = true;
                    salvarExibicao();
                    aplicarModo();
                    return true;
                case M_LIST:
                    modoPaginas = false;
                    salvarExibicao();
                    aplicarModo();
                    return true;
                case M_RECENT:
                    mudarOrdem(DatabaseHelper.ORDEM_RECENTE);
                    return true;
                case M_OLDEST:
                    mudarOrdem(DatabaseHelper.ORDEM_ANTIGA);
                    return true;
                case M_FAV_FIRST:
                    mudarOrdem(DatabaseHelper.ORDEM_FAVORITOS);
                    return true;
                case M_TITLE:
                    mudarOrdem(DatabaseHelper.ORDEM_TITULO);
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    private void mudarOrdem(int novaOrdem) {
        ordem = novaOrdem;
        salvarExibicao();
        recarregar();
        viewPager.setCurrentItem(0, false);
        rvList.scrollToPosition(0);
    }

    private void salvarExibicao() {
        prefs.edit().putBoolean(KEY_PAGINAS, modoPaginas).putInt(KEY_ORDEM, ordem).apply();
    }

    private void aplicarModo() {
        viewPager.setVisibility(modoPaginas ? View.VISIBLE : View.GONE);
        rvList.setVisibility(modoPaginas ? View.GONE : View.VISIBLE);
        hideKeyboard();
    }

    // ---------------- dados ----------------

    private void recarregar() {
        registros.clear();
        if (favoritosMode) {
            registros.addAll(db.listarFavoritos(busca, ordem));
        } else {
            registros.addAll(db.listarRegistros(diario.getId(), busca, somenteFavoritos, ordem));
        }
        listAdapter.notifyDataSetChanged();
        pageAdapter.notifyDataSetChanged();

        boolean filtrando = !busca.isEmpty() || somenteFavoritos;
        if (filtrando) {
            tvEmpty.setText(R.string.empty_search);
        } else {
            tvEmpty.setText(favoritosMode ? R.string.empty_favoritos : R.string.empty_diario);
        }
        emptyState.setVisibility(registros.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private int posicaoDoRegistro(long id) {
        for (int i = 0; i < registros.size(); i++) {
            if (registros.get(i).getId() == id) {
                return i;
            }
        }
        return 0;
    }

    // ---------------- acoes dos registros ----------------

    @Override
    public void onToggleFavorite(AudioModel audio) {
        audio.setFavorito(!audio.isFavorito());
        db.atualizarFavorito(audio.getId(), audio.isFavorito());
        // Em Favoritos (ou com filtro ativo) o item sai da lista ao desfavoritar
        if (favoritosMode || (somenteFavoritos && !audio.isFavorito())) {
            recarregar();
        } else {
            listAdapter.notifyAudioChanged(audio.getId());
            pageAdapter.notifyAudioChanged(audio.getId());
        }
    }

    @Override
    public void onRename(AudioModel audio) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        input.setText(audio.getTitulo());
        input.setSelectAllOnFocus(true);

        float density = getResources().getDisplayMetrics().density;
        FrameLayout container = new FrameLayout(this);
        container.setPadding(Math.round(24 * density), Math.round(8 * density),
                Math.round(24 * density), 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.rename_title)
                .setView(container)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    String novo = input.getText().toString().trim();
                    if (novo.isEmpty()) return;
                    audio.setTitulo(novo);
                    db.atualizarTitulo(audio.getId(), novo);
                    listAdapter.notifyAudioChanged(audio.getId());
                    pageAdapter.notifyAudioChanged(audio.getId());
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    @Override
    public void onDelete(AudioModel audio) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_title)
                .setMessage(getString(R.string.delete_message, audio.getTitulo()))
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    if (player.getPlayingId() == audio.getId()) {
                        player.stop(); // solta o arquivo antes de apagar
                    }
                    db.excluirRegistro(audio);
                    recarregar();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    @Override
    public void onNoteChanged(AudioModel audio, String note) {
        audio.setAnotacao(note);
        db.atualizarAnotacao(audio.getId(), note);
    }

    @Override
    public void onOpenPage(int position) {
        modoPaginas = true;
        salvarExibicao();
        aplicarModo();
        viewPager.setCurrentItem(position, false);
    }

    @Override
    public void onNavigate(int delta) {
        int destino = viewPager.getCurrentItem() + delta;
        if (destino >= 0 && destino < registros.size()) {
            viewPager.setCurrentItem(destino, true);
        }
    }

    // Compartilha o .m4a via FileProvider (evita FileUriExposedException)
    @Override
    public void onShare(AudioModel audio) {
        File file = new File(audio.getCaminhoArquivo());
        if (!file.exists()) {
            Toast.makeText(this, R.string.share_error, Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("audio/mp4");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_SUBJECT, audio.getTitulo());
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, getString(R.string.share_chooser)));
    }

    // ---------------- permissao do microfone ----------------

    private void onNewRecordingClicked() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            openRecorderSheet();
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void handlePermissionDenied() {
        // Sem rationale = negado permanentemente, so resolve nas configuracoes
        if (!ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.permission_settings_title)
                    .setMessage(R.string.permission_settings_message)
                    .setPositiveButton(R.string.action_open_settings, (d, w) -> startActivity(
                            new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", getPackageName(), null))))
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
        } else {
            Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------- gravacao ----------------

    private void openRecorderSheet() {
        player.stop();

        // Armazenamento privado do app: dispensa permissao de storage
        File dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (dir == null) {
            dir = getFilesDir();
        }
        if (!dir.exists() && !dir.mkdirs()) {
            Toast.makeText(this, R.string.recording_error, Toast.LENGTH_SHORT).show();
            return;
        }
        File file = new File(dir, "voz_" + System.currentTimeMillis() + ".m4a");
        if (!recorder.start(file)) {
            Toast.makeText(this, R.string.recording_error, Toast.LENGTH_SHORT).show();
            return;
        }

        sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.bottom_sheet_record);
        sheet.setCancelable(false);
        sheet.setOnShowListener(d -> {
            BottomSheetBehavior<?> behavior = sheet.getBehavior();
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            behavior.setSkipCollapsed(true);
            behavior.setDraggable(false);
        });
        Window window = sheet.getWindow();
        if (window != null) {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        tvTimer = sheet.findViewById(R.id.tvTimer);
        tvStatus = sheet.findViewById(R.id.tvStatus);
        btnPause = sheet.findViewById(R.id.btnPause);
        etTitle = sheet.findViewById(R.id.etTitle);
        sheet.findViewById(R.id.btnStop).setOnClickListener(v -> stopAndSave());
        btnPause.setOnClickListener(v -> togglePause());
        sheet.findViewById(R.id.tvDiscard).setOnClickListener(v -> discardRecording());

        updateRecordingUi();
        sheet.show();
        timerHandler.post(timerRunnable);
    }

    private void togglePause() {
        if (recorder.togglePause()) {
            updateRecordingUi();
        }
    }

    private void updateRecordingUi() {
        if (tvStatus == null || btnPause == null) {
            return;
        }
        if (recorder.isPaused()) {
            tvStatus.setText(R.string.status_paused);
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            btnPause.setText(R.string.btn_resume);
        } else {
            tvStatus.setText(R.string.status_recording);
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.chess_red));
            btnPause.setText(R.string.btn_pause);
        }
    }

    private void stopAndSave() {
        if (!recorder.isRecording()) {
            return;
        }
        long elapsed = recorder.getElapsedMillis();
        String digitado = etTitle.getText().toString().trim();
        timerHandler.removeCallbacks(timerRunnable);

        File file = recorder.stop();
        dismissSheet();

        if (file == null) {
            Toast.makeText(this, R.string.recording_too_short, Toast.LENGTH_SHORT).show();
            return;
        }

        long duracao = readDuration(file, elapsed);
        // Titulo vazio vira "Registro dd/MM/yyyy HH:mm"
        String titulo = digitado.isEmpty()
                ? getString(R.string.default_title,
                new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date()))
                : digitado;

        AudioModel novo = new AudioModel(0, diario.getId(), titulo, "",
                file.getAbsolutePath(), DatabaseHelper.agora(), duracao, false);
        long novoId = db.inserirRegistro(novo);
        if (novoId < 0) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            Toast.makeText(this, R.string.save_error, Toast.LENGTH_SHORT).show();
            return;
        }

        // Limpa filtros para o novo registro aparecer e vai ate ele
        somenteFavoritos = false;
        atualizarIconeFiltro();
        busca = "";
        etSearch.setText("");
        recarregar();
        int posicao = posicaoDoRegistro(novoId);
        viewPager.setCurrentItem(posicao, false);
        rvList.scrollToPosition(posicao);
    }

    private void discardRecording() {
        timerHandler.removeCallbacks(timerRunnable);
        recorder.cancel();
        dismissSheet();
    }

    // Duracao real do arquivo; se falhar usa o cronometro
    private long readDuration(File file, long fallbackMillis) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(file.getAbsolutePath());
            String value = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (value != null) {
                return Long.parseLong(value);
            }
        } catch (RuntimeException ignored) {
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
        return fallbackMillis;
    }

    private void dismissSheet() {
        if (sheet != null) {
            sheet.dismiss();
            sheet = null;
        }
        tvTimer = null;
        tvStatus = null;
        btnPause = null;
        etTitle = null;
    }

    // ---------------- ciclo de vida ----------------

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) {
            player.stop();
        }
        // Em segundo plano o microfone e silenciado, entao pausa a gravacao
        if (recorder != null && recorder.isRecording() && !recorder.isPaused()) {
            togglePause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        timerHandler.removeCallbacks(timerRunnable);
        if (recorder != null && recorder.isRecording()) {
            recorder.cancel();
        }
        dismissSheet();
        if (player != null) {
            player.stop();
        }
    }
}
