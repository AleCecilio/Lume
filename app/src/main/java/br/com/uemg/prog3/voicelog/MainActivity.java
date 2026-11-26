package br.com.uemg.prog3.voicelog;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Tela principal do VoiceLog (Diário de Voz).
 * - Lista os registros (RecyclerView + AudioAdapter)
 * - Pede a permissão do microfone em tempo de execução
 * - Grava com MediaRecorder (pausar/retomar) dentro de um BottomSheetDialog
 * - Persiste os metadados via AudioStorage
 */
public class MainActivity extends AppCompatActivity
        implements AudioAdapter.OnDataChangedListener {

    private static final long TIMER_TICK_MS = 200;

    // --- Tela principal ---
    private RecyclerView rvAudios;
    private TextView tvCount;
    private TextView tvEmpty;
    private TextView btnNew;

    private AudioStorage storage;
    private List<AudioModel> audios;
    private AudioAdapter adapter;

    // --- Gravação ---
    private MediaRecorder recorder;
    private File currentFile;
    private boolean isRecording = false;
    private boolean isPaused = false;
    private long elapsedBeforePause = 0;  // tempo acumulado antes da última pausa
    private long segmentStart = 0;        // início do trecho atual (elapsedRealtime)

    // --- Painel de gravação (BottomSheetDialog) ---
    private BottomSheetDialog sheet;
    private TextView tvTimer;
    private TextView tvStatus;
    private TextView btnPause;
    private EditText etTitle;

    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isRecording) {
                return;
            }
            if (tvTimer != null) {
                tvTimer.setText(AudioModel.formatDuration(getElapsedMillis()));
            }
            timerHandler.postDelayed(this, TIMER_TICK_MS);
        }
    };

    /** API moderna de permissões (substitui onRequestPermissionsResult). */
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
        // Barras do sistema transparentes com ícones claros (tema sempre escuro)
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_main);

        rvAudios = findViewById(R.id.rvAudios);
        tvCount = findViewById(R.id.tvCount);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnNew = findViewById(R.id.btnNew);

        setupInsets();

        // Dados + lista
        storage = new AudioStorage(this);
        audios = storage.loadAll();
        adapter = new AudioAdapter(this, audios, this);
        rvAudios.setLayoutManager(new LinearLayoutManager(this));
        rvAudios.setAdapter(adapter);
        RecyclerView.ItemAnimator animator = rvAudios.getItemAnimator();
        if (animator instanceof SimpleItemAnimator) {
            // Evita o "piscar" do item a cada atualização de play/pause
            ((SimpleItemAnimator) animator).setSupportsChangeAnimations(false);
        }

        btnNew.setOnClickListener(v -> onNewRecordingClicked());
        updateUi();
    }

    /** Aplica os insets das barras do sistema na top bar e no rodapé (EdgeToEdge). */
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

    // ------------------------------------------------------------------
    // UI principal
    // ------------------------------------------------------------------

    private void updateUi() {
        int n = audios.size();
        tvCount.setText(n == 1 ? getString(R.string.notes_one) : getString(R.string.notes_many, n));
        tvEmpty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
    }

    /** Chamado pelo adapter após renomear/excluir. */
    @Override
    public void onDataChanged() {
        storage.saveAll(audios);
        updateUi();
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
        // Se o sistema não vai mais perguntar, leva o usuário às configurações do app
        if (!ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.permission_settings_title)
                    .setMessage(R.string.permission_settings_message)
                    .setPositiveButton(R.string.action_open_settings, (d, w) -> {
                        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null));
                        startActivity(intent);
                    })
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
        adapter.stopPlayback(); // o microfone não deve captar o áudio que está tocando

        // Armazenamento privado do app: não exige permissão de storage (evita Scoped Storage)
        File dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (dir == null) {
            dir = getFilesDir();
        }
        if (!dir.exists() && !dir.mkdirs()) {
            Toast.makeText(this, R.string.recording_error, Toast.LENGTH_SHORT).show();
            return;
        }
        currentFile = new File(dir, "voz_" + System.currentTimeMillis() + ".m4a");

        if (!startRecorder()) {
            Toast.makeText(this, R.string.recording_error, Toast.LENGTH_SHORT).show();
            return;
        }

        sheet = new BottomSheetDialog(this);
        sheet.setContentView(R.layout.bottom_sheet_record);
        sheet.setCancelable(false); // só fecha por "Parar e salvar" ou "Descartar"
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
        TextView btnStop = sheet.findViewById(R.id.btnStop);
        TextView tvDiscard = sheet.findViewById(R.id.tvDiscard);

        btnStop.setOnClickListener(v -> stopAndSave());
        btnPause.setOnClickListener(v -> togglePause());
        tvDiscard.setOnClickListener(v -> discardRecording());

        updateRecordingUi();
        sheet.show();
        timerHandler.post(timerRunnable);
    }

    /** Cria o MediaRecorder sem usar o construtor depreciado no Android 12+. */
    @SuppressWarnings("deprecation")
    private MediaRecorder createRecorder() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new MediaRecorder(this)
                : new MediaRecorder();
    }

    private boolean startRecorder() {
        try {
            recorder = createRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(128000);
            recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(currentFile.getAbsolutePath());
            recorder.prepare();
            recorder.start();
        } catch (IOException | RuntimeException e) {
            releaseRecorder();
            deleteCurrentFile();
            return false;
        }
        isRecording = true;
        isPaused = false;
        elapsedBeforePause = 0;
        segmentStart = SystemClock.elapsedRealtime();
        return true;
    }

    private long getElapsedMillis() {
        return elapsedBeforePause + (isPaused ? 0 : SystemClock.elapsedRealtime() - segmentStart);
    }

    private void togglePause() {
        if (!isRecording) {
            return;
        }
        try {
            if (isPaused) {
                recorder.resume();
                segmentStart = SystemClock.elapsedRealtime();
                isPaused = false;
            } else {
                recorder.pause();
                elapsedBeforePause += SystemClock.elapsedRealtime() - segmentStart;
                isPaused = true;
            }
        } catch (IllegalStateException e) {
            return;
        }
        updateRecordingUi();
    }

    private void updateRecordingUi() {
        if (tvStatus == null || btnPause == null) {
            return;
        }
        if (isPaused) {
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
        if (!isRecording) {
            return;
        }
        long elapsed = getElapsedMillis();
        String typedTitle = etTitle.getText().toString().trim();

        isRecording = false;
        timerHandler.removeCallbacks(timerRunnable);

        boolean ok = true;
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            ok = false; // stop() falha se a gravação foi curta demais
        }
        releaseRecorder();
        dismissSheet();

        if (!ok || currentFile == null || !currentFile.exists() || currentFile.length() == 0) {
            deleteCurrentFile();
            Toast.makeText(this, R.string.recording_too_short, Toast.LENGTH_SHORT).show();
            return;
        }

        long duration = readDuration(currentFile, elapsed);
        long now = System.currentTimeMillis();
        String title = typedTitle.isEmpty()
                ? getString(R.string.default_title,
                new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(now)))
                : typedTitle;

        AudioModel model = new AudioModel(now, title, currentFile.getAbsolutePath(), now, duration);
        audios.add(0, model); // mais recente primeiro
        storage.saveAll(audios);
        adapter.notifyItemInserted(0);
        rvAudios.scrollToPosition(0);
        updateUi();
        currentFile = null;
    }

    /** Descarta a gravação em andamento e apaga o arquivo parcial. */
    private void discardRecording() {
        isRecording = false;
        timerHandler.removeCallbacks(timerRunnable);
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException ignored) {
                // gravação curta demais: nada a salvar de qualquer forma
            }
        }
        releaseRecorder();
        deleteCurrentFile();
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
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return fallbackMillis;
    }

    private void releaseRecorder() {
        if (recorder != null) {
            recorder.release();
            recorder = null;
        }
    }

    private void deleteCurrentFile() {
        if (currentFile != null && currentFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            currentFile.delete();
        }
        currentFile = null;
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
        adapter.stopPlayback();
        // Em segundo plano o Android silencia o microfone: pausa para não gravar silêncio
        if (isRecording && !isPaused) {
            togglePause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        timerHandler.removeCallbacks(timerRunnable);
        if (isRecording) {
            discardRecording();
        }
        adapter.stopPlayback();
    }
}
