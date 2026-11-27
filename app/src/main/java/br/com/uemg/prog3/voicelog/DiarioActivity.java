package br.com.uemg.prog3.voicelog;

import android.Manifest;
import android.content.Intent;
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
import android.text.TextWatcher;
import android.view.LayoutInflater;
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

/**
 * Um sub-diário aberto. Mostra os registros de voz em dois modos:
 *  - PÁGINAS: ViewPager2 com efeito de virar página, player completo e bloco de notas;
 *  - LISTA: cards rápidos, estilo bloco de notas.
 * Tem busca (título/nota), filtro de favoritos, gravação com pausa e compartilhamento.
 */
public class DiarioActivity extends AppCompatActivity implements AudioActionListener {

    public static final String EXTRA_DIARIO_ID = "diario_id";
    private static final long TIMER_TICK_MS = 200;

    private DatabaseHelper db;
    private DiarioModel diario;
    private final List<AudioModel> registros = new ArrayList<>();

    private PlayerController player;
    private AudioListAdapter listAdapter;
    private AudioPageAdapter pageAdapter;
    private VoiceRecorder recorder;

    private ViewPager2 viewPager;
    private RecyclerView rvList;
    private TextView tvEmpty;
    private TextView tvPageIndicator;
    private TextView tabPages;
    private TextView tabList;
    private EditText etSearch;
    private ImageView btnFilterFav;

    private boolean modoPaginas = true;
    private boolean somenteFavoritos = false;
    private String busca = "";

    // Painel de gravação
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
        diario = db.buscarDiario(getIntent().getLongExtra(EXTRA_DIARIO_ID, -1));
        if (diario == null) { // diário não existe mais
            finish();
            return;
        }
        setContentView(R.layout.activity_diario);

        recorder = new VoiceRecorder(this);
        player = new PlayerController(this);

        bindViews();
        setupAdapters();
        setupSearch();
        setupInsets();

        findViewById(R.id.btnNew).setOnClickListener(v -> onNewRecordingClicked());
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        tabPages.setOnClickListener(v -> setModo(true));
        tabList.setOnClickListener(v -> setModo(false));

        ((TextView) findViewById(R.id.tvDiarioNome)).setText(diario.getNome());
        findViewById(R.id.colorStrip).setBackgroundColor(diario.getCorInt());

        setModo(true);
        recarregar();
    }

    private void bindViews() {
        viewPager = findViewById(R.id.viewPager);
        rvList = findViewById(R.id.rvList);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvPageIndicator = findViewById(R.id.tvPageIndicator);
        tabPages = findViewById(R.id.tabPages);
        tabList = findViewById(R.id.tabList);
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
                atualizarIndicador(position);
                // Virou a página: para o áudio da página anterior
                long tocando = player.getPlayingId();
                if (tocando != PlayerController.NO_ID && (position >= registros.size()
                        || registros.get(position).getId() != tocando)) {
                    player.stop();
                }
            }
        });

        // Um único player alimenta os dois adapters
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

    /** Insets das barras do sistema + teclado (o rodapé some enquanto o teclado está aberto). */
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
            footer.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
            footer.setPadding(footer.getPaddingLeft(), footer.getPaddingTop(),
                    footer.getPaddingRight(), footerBase + bars.bottom);
            v.setPadding(bars.left, 0, bars.right, imeVisible ? ime.bottom : 0);
            return insets;
        });
    }

    // ------------------------------------------------------------------
    // Dados e estado da tela
    // ------------------------------------------------------------------

    /** Relê os registros do SQLite aplicando busca e filtro, e atualiza as duas visões. */
    private void recarregar() {
        registros.clear();
        registros.addAll(db.listarRegistros(diario.getId(), busca, somenteFavoritos));
        listAdapter.notifyDataSetChanged();
        pageAdapter.notifyDataSetChanged();

        boolean vazio = registros.isEmpty();
        boolean filtrando = !busca.isEmpty() || somenteFavoritos;
        tvEmpty.setText(filtrando ? R.string.empty_search : R.string.empty_diario);
        tvEmpty.setVisibility(vazio ? View.VISIBLE : View.GONE);
        atualizarIndicador(viewPager.getCurrentItem());
    }

    private void atualizarIndicador(int position) {
        if (registros.isEmpty()) {
            tvPageIndicator.setText(R.string.page_indicator_none);
        } else {
            int p = Math.min(position, registros.size() - 1);
            tvPageIndicator.setText(getString(R.string.page_indicator, p + 1, registros.size()));
        }
    }

    private void setModo(boolean paginas) {
        modoPaginas = paginas;
        viewPager.setVisibility(paginas ? View.VISIBLE : View.GONE);
        rvList.setVisibility(paginas ? View.GONE : View.VISIBLE);
        tvPageIndicator.setVisibility(paginas ? View.VISIBLE : View.INVISIBLE);
        estilizarTab(tabPages, paginas);
        estilizarTab(tabList, !paginas);
        hideKeyboard();
    }

    private void estilizarTab(TextView tab, boolean selecionada) {
        tab.setBackgroundResource(selecionada ? R.drawable.bg_segment_on : 0);
        tab.setTextColor(ContextCompat.getColor(this,
                selecionada ? R.color.text_primary : R.color.text_secondary));
    }

    // ------------------------------------------------------------------
    // Ações dos registros (AudioActionListener)
    // ------------------------------------------------------------------

    @Override
    public void onToggleFavorite(AudioModel audio) {
        audio.setFavorito(!audio.isFavorito());
        db.atualizarFavorito(audio.getId(), audio.isFavorito());
        if (somenteFavoritos && !audio.isFavorito()) {
            recarregar(); // saiu do filtro de favoritos
        } else {
            listAdapter.notifyAudioChanged(audio.getId());
            pageAdapter.notifyAudioChanged(audio.getId());
        }
    }

    @Override
    public void onRename(AudioModel audio) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        input.setText(audio.getTitulo());
        input.setSelectAllOnFocus(true);

        FrameLayout container = new FrameLayout(this);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, Math.round(8 * getResources().getDisplayMetrics().density), pad, 0);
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
                        player.stop(); // libera o arquivo antes de apagar
                    }
                    db.excluirRegistro(audio); // arquivo .m4a + linha do SQLite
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
        setModo(true);
        viewPager.setCurrentItem(position, false);
        atualizarIndicador(position);
    }

    /** Envia o .m4a por qualquer app (WhatsApp, e-mail, Drive...) via FileProvider. */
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

    // ------------------------------------------------------------------
    // Permissão do microfone
    // ------------------------------------------------------------------

    private void onNewRecordingClicked() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            openRecorderSheet();
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void handlePermissionDenied() {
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

    // ------------------------------------------------------------------
    // Painel de gravação
    // ------------------------------------------------------------------

    private void openRecorderSheet() {
        player.stop(); // o microfone não deve captar o áudio que está tocando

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
        String typed = etTitle.getText().toString().trim();
        timerHandler.removeCallbacks(timerRunnable);

        File file = recorder.stop();
        dismissSheet();

        if (file == null) {
            Toast.makeText(this, R.string.recording_too_short, Toast.LENGTH_SHORT).show();
            return;
        }

        long duracao = readDuration(file, elapsed);
        String titulo = typed.isEmpty()
                ? getString(R.string.default_title,
                new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date()))
                : typed;

        AudioModel novo = new AudioModel(0, diario.getId(), titulo, "",
                file.getAbsolutePath(), DatabaseHelper.agora(), duracao, false);
        long novoId = db.inserirRegistro(novo);
        if (novoId < 0) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            Toast.makeText(this, R.string.save_error, Toast.LENGTH_SHORT).show();
            return;
        }

        // Limpa filtros para o novo registro aparecer na primeira página
        somenteFavoritos = false;
        atualizarIconeFiltro();
        busca = "";
        etSearch.setText(""); // dispara recarregar() pelo TextWatcher
        recarregar();
        viewPager.setCurrentItem(0, false);
        rvList.scrollToPosition(0);
    }

    private void discardRecording() {
        timerHandler.removeCallbacks(timerRunnable);
        recorder.cancel();
        dismissSheet();
    }

    /** Lê a duração real do arquivo; usa o cronômetro como plano B. */
    private long readDuration(File file, long fallbackMillis) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(file.getAbsolutePath());
            String value = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (value != null) {
                return Long.parseLong(value);
            }
        } catch (RuntimeException ignored) {
            // usa o fallback
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
                // em alguns SDKs release() declara IOException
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

    // ------------------------------------------------------------------
    // Ciclo de vida
    // ------------------------------------------------------------------

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) {
            player.stop();
        }
        // Em segundo plano o Android silencia o microfone: pausa a gravação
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
