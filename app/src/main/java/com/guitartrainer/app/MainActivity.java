package com.guitartrainer.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 100% Native Java Android Guitar Scales and Arpeggios Trainer
 * styled after a classic Marshall JCM / Plexi amplifier, redesigned for
 * beginner accessibility and habit-building.
 */
public class MainActivity extends AppCompatActivity {

    private static final int[] ARP_PATTERN = {0, 2, 3, 2, 1, 2, 3, 2};
    private static final String[] PR_VALUES = {"tono", "modo_fijo", "modo_pos", "arp"};
    private static final String[] BR_VALUES = {"str", "sus", "arp"};
    private static final int[] PBR_VALUES = {1, 2, 4};
    private static final String[] TM_VALUES = {"ac", "el", "sat"};

    // Filtered index lists for Beginner mode (low cognitive load)
    private static final int[] BEGINNER_SCALES = {17, 0, 5, 18, 19}; // Pent menor, Mayor, Menor, Pent mayor, Blues
    private static final int[] BEGINNER_PROGS = {1, 0, 12, 10}; // Pop, I-IV-V-I, Andaluza, Blues 12

    // App state
    private String mode = "esc"; // "esc", "arp", "prg"
    private boolean beginnerMode = true;
    private boolean octave3Str = true; // Beginner-friendly default: 3-string octave
    private boolean zoomFretboard = true; // Zoomed readable view on mobile
    private int chordIdx = 1;
    private int styleIdx = 2;
    private int root = 9; // A
    private int scaleIdx = 17; // Pentatónica menor
    private int pos = 4;
    private int selS = 0;
    private int selJ = 0;
    private int bpm = 60;
    private int sub = 1;
    private int latMs = 90;
    private boolean showFingers = true;
    private boolean spanishNames = false;
    private boolean running = false;
    private boolean practicing = false;
    private boolean waitMode = false; // "Espera mi nota" mode (no metronome)

    private int progIdx = 1;
    private String pracType = "tono";
    private int area = 7;
    private int pbr = 1;
    private String backingRhythm = "str";
    private boolean bassOn = true;
    private boolean drumsOn = false;
    private boolean guideOn = true;
    private boolean backingOn = true;
    private boolean headphones = false;
    private boolean clickOn = true;
    private String timbre = "ac";
    private float volGuide = 0.8f;
    private float volBacking = 0.7f;

    // Wait-mode state
    private int waitIdx = 0;
    private int waitStableMidi = -1;
    private int waitStableCount = 0;
    private boolean waitAdvancePending = false;
    private long waitAdvanceAtMs = 0;
    private final Map<Integer, String> waitResults = new HashMap<>();

    // Soft speed-trainer state
    private int lastEvaluatedRound = -1;
    private int consecutiveCleanRounds = 0;
    private int suggestedBpm = 0;

    // Active music data
    private MusicTheory.Bundle curBundle;
    private MusicTheory.ProgBuild curProg = new MusicTheory.ProgBuild();
    private int[] activeScaleIds = BEGINNER_SCALES;
    private int[] activeProgIds = BEGINNER_PROGS;

    // Audio, pitch, tracker
    private AudioEngine audio;
    private PitchDetector pitchDetector;
    private PracticeTracker tracker;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    // Tuner dialog state
    @Nullable private AlertDialog tunerDialog;
    @Nullable private TextView tunerNoteTv, tunerFreqTv, tunerStatusTv;
    @Nullable private View tunerIndicator;
    private boolean tunerActive = false;
    private boolean pendingTunerLaunch = false;
    private boolean pendingWaitLaunch = false;

    private static final class BeatEvent {
        final double t;
        final boolean accent;
        final int ci;
        final int bar;
        final int beat;

        BeatEvent(double t, boolean accent, int ci, int bar, int beat) {
            this.t = t;
            this.accent = accent;
            this.ci = ci;
            this.bar = bar;
            this.beat = beat;
        }
    }

    private static final class StepEvent {
        final double t;
        final double d;
        final int g;
        final int k;
        final int midi;
        final MusicTheory.NotePos note;
        final MusicTheory.Bundle bundle;
        final int grp;
        final int rd;
        final int ci;
        @Nullable String res;
        @Nullable Double hit;

        StepEvent(double t, double d, int g, int k, int midi, MusicTheory.NotePos note,
                  MusicTheory.Bundle bundle, int grp, int rd, int ci) {
            this.t = t;
            this.d = d;
            this.g = g;
            this.k = k;
            this.midi = midi;
            this.note = note;
            this.bundle = bundle;
            this.grp = grp;
            this.rd = rd;
            this.ci = ci;
        }
    }

    private final List<StepEvent> steps = new ArrayList<>();
    private final Deque<BeatEvent> beatLog = new ArrayDeque<>();
    private double nbT, nsT;
    private int nb, stepG, beatsSeen;
    private int lastP = -1;
    private int lastBlk = -1;
    private int lastK = 0;
    private MusicTheory.NotePos lastQ = null;
    private boolean lastUp = true;
    private int lastCi = -2;
    private String lastSig = "";
    private boolean micOK = false;
    private long lastTrackMs = 0;
    private boolean resetConfirmArmed = false;
    private boolean updatingUi = false;

    // Layout containers
    private LinearLayout rootFrame;
    private LinearLayout contentHost;
    private LinearLayout quickStartBar;
    private LinearLayout selBlock;
    private LinearLayout leftBlock;
    private LinearLayout panelBlock;

    // Header & quick-start views
    private TextView titleView;
    private Button btnTuner;
    private View powerJewel;
    private Button btnQuickStart;
    private Button btnLevel;
    private TextView tvRecordBadge;

    // Selector views
    private Button tabEsc, tabArp, tabPrg;
    private Spinner spRoot, spScale, spChord, spProg, spPrType, spScale2, spStyle, spSpan;
    private View lScale, lChord, lProg, rowPrType, lScale2, rowStyle, rowSpan;
    private TextView tvHint;

    // Left / Fretboard views
    private FretboardView fretboardView;
    private Button btnZoom;
    private TextView tvPosInfo;
    private FlowLayout pstripFlow;
    private TextView tvNow;
    private FlowLayout seqFlow;
    private TextView tvStat;
    private LinearLayout speedSuggestBar;
    private TextView tvSpeedSuggest;
    private Button btnSpeedAccept;
    private Button btnSkipWait;

    // Daily practice views
    private TextView tvTodayTime;
    private View barFill;
    private TextView tvStreak;
    private Button btnGoal5, btnGoal10, btnGoal15;
    private FlowLayout daysFlow;

    // Control panel views
    private View plexiPlate;
    private TextView tvBpmVal;
    private View pulseDot;
    private SeekBar sbBpm;
    private Spinner spSub;
    private View lPosWrap, lPnWrap;
    private TextView tvPosVal;
    private SeekBar sbPos;
    private Button btnMetro, btnPrac, btnWait;
    private Button chipGuide, chipHp;
    private View backingBox;
    private Button chipBase, chipBass, chipDrums;
    private Spinner spBackingRhythm, spPbr;
    private TextView tvHeard, tvMsg;

    // Settings views
    private TextView tvSettingsHeader;
    private LinearLayout settingsBody;
    private Spinner spTimbre;
    private TextView tvVolGuide, tvVolBacking, tvLatVal;
    private SeekBar sbVolGuide, sbVolBacking, sbLat;
    private Button btnClick, btnLabels, btnNames, btnReset;

    private final ActivityResultLauncher<String> micPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (pendingTunerLaunch) {
                    pendingTunerLaunch = false;
                    if (granted) showTunerDialog();
                    else tvMsg.setText("Permiso de micrófono denegado: no puedo abrir el afinador.");
                    return;
                }
                if (pendingWaitLaunch) {
                    pendingWaitLaunch = false;
                    startWaitModeInternal(granted);
                    return;
                }
                startSessionInternal(true, granted);
            });

    private final Runnable loopRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            if (waitMode) {
                tickWaitMode();
            } else {
                tick();
                judge();
                frame();
            }
            uiHandler.postDelayed(this, 20);
        }
    };

    private final Runnable tunerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!tunerActive) return;
            updateTunerUi();
            uiHandler.postDelayed(this, 60);
        }
    };

    private final Runnable trackRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            long now = System.currentTimeMillis();
            float dt = Math.min(2f, (now - lastTrackMs) / 1000f);
            lastTrackMs = now;
            tracker.addSeconds(dt);
            showProgress();
            uiHandler.postDelayed(this, 1000);
        }
    };

    private final Runnable resetDisarmRunnable = () -> {
        resetConfirmArmed = false;
        if (btnReset != null) btnReset.setText("Borrar historial de práctica");
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        audio = new AudioEngine();
        pitchDetector = new PitchDetector();
        tracker = new PracticeTracker(this);

        // Restore last practice session (P0)
        PracticeTracker.SavedSession saved = tracker.loadSession();
        mode = saved.mode;
        beginnerMode = saved.beginnerMode;
        octave3Str = saved.octave3Str;
        zoomFretboard = saved.zoomFretboard;
        root = saved.root;
        scaleIdx = saved.scaleIdx;
        chordIdx = saved.chordIdx;
        styleIdx = saved.styleIdx;
        progIdx = saved.progIdx;
        pracType = saved.pracType;
        pos = saved.pos;
        selS = saved.selS;
        selJ = saved.selJ;
        area = saved.area;
        bpm = saved.bpm;
        sub = saved.sub;
        guideOn = saved.guideOn;
        headphones = saved.headphones;
        spanishNames = saved.spanishNames;
        showFingers = saved.showFingers;
        timbre = saved.timbre;

        buildUi();
        setContentView(rootFrame);

        ViewCompat.setOnApplyWindowInsetsListener(rootFrame, (v, insets) -> {
            Insets sys = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        populateSelectors();
        if (!tracker.hasSavedSession()) {
            defSel();
            defPos();
        }
        updateModeUi();
        setBpm(bpm);
        refresh();
        updateActionButtons();
        showProgress();
        applyOrientationLayout(getResources().getConfiguration());
    }

    private void persistSession() {
        PracticeTracker.SavedSession s = new PracticeTracker.SavedSession();
        s.mode = mode;
        s.beginnerMode = beginnerMode;
        s.octave3Str = octave3Str;
        s.zoomFretboard = zoomFretboard;
        s.root = root;
        s.scaleIdx = scaleIdx;
        s.chordIdx = chordIdx;
        s.styleIdx = styleIdx;
        s.progIdx = progIdx;
        s.pracType = pracType;
        s.pos = pos;
        s.selS = selS;
        s.selJ = selJ;
        s.area = area;
        s.bpm = bpm;
        s.sub = sub;
        s.guideOn = guideOn;
        s.headphones = headphones;
        s.spanishNames = spanishNames;
        s.showFingers = showFingers;
        s.timbre = timbre;
        s.goalMinutes = Math.round(tracker.getGoalSec() / 60f);
        tracker.saveSession(s);
    }

    private String currentRecordKey() {
        if ("arp".equals(mode)) return "arp_" + root + "_" + chordIdx + "_" + styleIdx;
        if ("prg".equals(mode)) return "prg_" + root + "_" + progIdx + "_" + pracType;
        return "esc_" + root + "_" + scaleIdx + "_" + (octave3Str ? "3s" : "6s");
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyOrientationLayout(newConfig);
    }

    @Override
    protected void onPause() {
        super.onPause();
        persistSession();
        if (running) {
            long now = System.currentTimeMillis();
            float dt = Math.min(2f, (now - lastTrackMs) / 1000f);
            lastTrackMs = now;
            tracker.addSeconds(dt);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        closeTunerDialog();
        if (!running) {
            pitchDetector.stop();
            micOK = false;
            audio.stop();
        }
    }

    @Override
    protected void onDestroy() {
        closeTunerDialog();
        stopEngine(true);
        pitchDetector.stop();
        audio.stop();
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ---------- UI Construction (Marshall Amp Style) ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildUi() {
        rootFrame = new LinearLayout(this);
        rootFrame.setOrientation(LinearLayout.VERTICAL);
        rootFrame.setBackground(MarshallTheme.createTolexBackground(this));

        // Marshall Amp Nameplate Header + Tuner button + Power lamp
        LinearLayout headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setBackground(MarshallTheme.createNameplateHeader(this));
        headerBar.setPadding(dp(10), dp(7), dp(10), dp(7));

        titleView = new TextView(this);
        titleView.setText("GUITAR TRAINER");
        titleView.setTextColor(MarshallTheme.COL_CREAM);
        titleView.setTypeface(Typeface.create("serif", Typeface.BOLD_ITALIC));
        titleView.setLetterSpacing(0.06f);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleView.setShadowLayer(4f, 0f, 1.5f, Color.BLACK);
        headerBar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnTuner = new Button(this);
        btnTuner.setText("Afinador");
        btnTuner.setAllCaps(false);
        btnTuner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnTuner.setTypeface(null, Typeface.BOLD);
        btnTuner.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        btnTuner.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 8, 1));
        btnTuner.setPadding(dp(9), dp(4), dp(9), dp(4));
        btnTuner.setMinimumHeight(0);
        btnTuner.setMinHeight(0);
        btnTuner.setOnClickListener(v -> openTuner());
        LinearLayout.LayoutParams tunerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tunerLp.rightMargin = dp(8);
        headerBar.addView(btnTuner, tunerLp);

        powerJewel = new View(this);
        powerJewel.setBackground(MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_DARK, MarshallTheme.COL_GOLD));
        headerBar.addView(powerJewel, new LinearLayout.LayoutParams(dp(13), dp(13)));

        rootFrame.addView(headerBar, lpMatchWrap(dp(10), dp(8), dp(10), dp(4)));

        // Quick-Start Bar (Low-friction entry for procrastinators)
        quickStartBar = new LinearLayout(this);
        quickStartBar.setOrientation(LinearLayout.HORIZONTAL);
        quickStartBar.setGravity(Gravity.CENTER_VERTICAL);
        quickStartBar.setPadding(dp(10), 0, dp(10), dp(4));

        btnQuickStart = new Button(this);
        btnQuickStart.setText("▶ Retomar (2 min)");
        btnQuickStart.setAllCaps(false);
        btnQuickStart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnQuickStart.setTypeface(null, Typeface.BOLD);
        btnQuickStart.setTextColor(MarshallTheme.COL_INK);
        btnQuickStart.setBackground(MarshallTheme.createGoldPrimaryButton(this, 9));
        btnQuickStart.setPadding(dp(10), dp(8), dp(10), dp(8));
        btnQuickStart.setMinimumHeight(0);
        btnQuickStart.setMinHeight(0);
        btnQuickStart.setOnClickListener(v -> {
            if (running) stopEngine(false);
            else if (beginnerMode) startWaitMode();
            else handlePracticeTap();
        });
        addWeighted(quickStartBar, btnQuickStart, 1.35f, 0, 0, dp(6), 0);

        btnLevel = new Button(this);
        btnLevel.setAllCaps(false);
        btnLevel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnLevel.setTypeface(null, Typeface.BOLD);
        btnLevel.setPadding(dp(8), dp(8), dp(8), dp(8));
        btnLevel.setMinimumHeight(0);
        btnLevel.setMinHeight(0);
        btnLevel.setOnClickListener(v -> {
            beginnerMode = !beginnerMode;
            if (beginnerMode) {
                if (!containsInt(BEGINNER_SCALES, scaleIdx)) scaleIdx = 17;
                if (!containsInt(BEGINNER_PROGS, progIdx)) progIdx = 1;
                octave3Str = true;
                defSel();
            }
            populateSelectors();
            updateModeUi();
            onParamChanged();
        });
        addWeighted(quickStartBar, btnLevel, 0.9f, 0, 0, 0, 0);

        rootFrame.addView(quickStartBar, lpMatchWrap(0, 0, 0, dp(2)));

        contentHost = new LinearLayout(this);
        contentHost.setOrientation(LinearLayout.VERTICAL);
        rootFrame.addView(contentHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildSelBlock();
        buildLeftBlock();
        buildPanelBlock();
    }

    private void applyOrientationLayout(Configuration cfg) {
        boolean landscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE;
        contentHost.removeAllViews();
        detach(selBlock);
        detach(leftBlock);
        detach(panelBlock);

        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, landscape ? 14 : 16);

        if (landscape) {
            LinearLayout cols = new LinearLayout(this);
            cols.setOrientation(LinearLayout.HORIZONTAL);
            cols.setPadding(dp(10), 0, dp(10), dp(8));

            ScrollView leftScroll = new ScrollView(this);
            leftScroll.setFillViewport(true);
            leftScroll.addView(leftBlock);
            LinearLayout.LayoutParams lpLeft = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.45f);
            lpLeft.rightMargin = dp(10);
            cols.addView(leftScroll, lpLeft);

            ScrollView rightScroll = new ScrollView(this);
            rightScroll.setFillViewport(true);
            LinearLayout rightCol = new LinearLayout(this);
            rightCol.setOrientation(LinearLayout.VERTICAL);
            rightCol.addView(selBlock);
            rightCol.addView(panelBlock);
            rightScroll.addView(rightCol);
            cols.addView(rightScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));

            contentHost.addView(cols, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(10), 0, dp(10), dp(18));
            col.addView(selBlock);
            col.addView(leftBlock);
            col.addView(panelBlock);
            scroll.addView(col);
            contentHost.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    private void detach(View v) {
        if (v.getParent() instanceof ViewGroup) {
            ((ViewGroup) v.getParent()).removeView(v);
        }
    }

    private void buildSelBlock() {
        selBlock = new LinearLayout(this);
        selBlock.setOrientation(LinearLayout.VERTICAL);
        selBlock.setBackground(MarshallTheme.createChassisPanel(this, 12));
        selBlock.setPadding(dp(10), dp(9), dp(10), dp(7));
        selBlock.setLayoutParams(lpMatchWrap(0, dp(2), 0, dp(4)));

        // Tabs
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabEsc = makeTabButton("Escalas", () -> setMode("esc"));
        tabArp = makeTabButton("Arpegios", () -> setMode("arp"));
        tabPrg = makeTabButton("Progresiones", () -> setMode("prg"));
        addWeighted(tabs, tabEsc, 1f, 0, 0, dp(6), 0);
        addWeighted(tabs, tabArp, 1f, 0, 0, dp(6), 0);
        addWeighted(tabs, tabPrg, 1f, 0, 0, 0, 0);
        selBlock.addView(tabs, lpMatchWrap(0, 0, 0, dp(7)));

        // Row 1: Root + Scale / Chord / Prog
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        spRoot = makeSpinner();
        spScale = makeSpinner();
        spChord = makeSpinner();
        spProg = makeSpinner();

        View lRoot = wrapLabeled("TÓNICA", spRoot);
        lScale = wrapLabeled("ESCALA", spScale);
        lChord = wrapLabeled("ACORDE", spChord);
        lProg = wrapLabeled("PROGRESIÓN", spProg);

        addWeighted(row1, lRoot, 0.7f, 0, 0, dp(8), 0);
        addWeighted(row1, lScale, 1.3f, 0, 0, 0, 0);
        addWeighted(row1, lChord, 1.3f, 0, 0, 0, 0);
        addWeighted(row1, lProg, 1.3f, 0, 0, 0, 0);
        selBlock.addView(row1, lpMatchWrap(0, dp(2), 0, dp(4)));

        // Row 2: Progression practice mode + Scale2
        LinearLayout rPr = new LinearLayout(this);
        rPr.setOrientation(LinearLayout.HORIZONTAL);
        spPrType = makeSpinner();
        spScale2 = makeSpinner();
        View lPr = wrapLabeled("MODO DE PRÁCTICA", spPrType);
        lScale2 = wrapLabeled("ESCALA BASE", spScale2);
        addWeighted(rPr, lPr, 1.15f, 0, 0, dp(8), 0);
        addWeighted(rPr, lScale2, 0.95f, 0, 0, 0, 0);
        rowPrType = rPr;
        selBlock.addView(rowPrType, lpMatchWrap(0, dp(4), 0, dp(4)));

        // Row 3: Scale Span
        spSpan = makeSpinner();
        rowSpan = wrapLabeled("RANGO DE ESCALA", spSpan);
        selBlock.addView(rowSpan, lpMatchWrap(0, dp(4), 0, dp(4)));

        // Row 4: Arpeggio Style
        spStyle = makeSpinner();
        rowStyle = wrapLabeled("ESTILO", spStyle);
        selBlock.addView(rowStyle, lpMatchWrap(0, dp(4), 0, dp(4)));

        tvHint = makeHintText();
        selBlock.addView(tvHint, lpMatchWrap(dp(2), dp(2), dp(2), dp(2)));

        // Listeners
        setSpinnerListener(spRoot, idx -> {
            root = idx;
            defSel();
            defPos();
            onParamChanged();
        });
        setSpinnerListener(spScale, posIdx -> setScaleIdx(activeScaleIds[posIdx]));
        setSpinnerListener(spScale2, posIdx -> setScaleIdx(activeScaleIds[posIdx]));
        setSpinnerListener(spChord, idx -> {
            chordIdx = idx;
            onParamChanged();
        });
        setSpinnerListener(spProg, posIdx -> {
            progIdx = activeProgIds[posIdx];
            scaleIdx = MusicTheory.PROGRESSIONS[progIdx].recScale;
            if (beginnerMode && !containsInt(BEGINNER_SCALES, scaleIdx)) {
                scaleIdx = 0;
            }
            syncScaleSpinners();
            onParamChanged();
        });
        setSpinnerListener(spPrType, idx -> {
            pracType = PR_VALUES[idx];
            updateModeUi();
            onParamChanged();
        });
        setSpinnerListener(spSpan, idx -> {
            octave3Str = (idx == 1);
            defSel();
            onParamChanged();
        });
        setSpinnerListener(spStyle, idx -> {
            styleIdx = idx;
            applyStyleDefaultSub();
            defPos();
            updateModeUi();
            onParamChanged();
        });
    }

    private void buildLeftBlock() {
        leftBlock = new LinearLayout(this);
        leftBlock.setOrientation(LinearLayout.VERTICAL);

        // Fretboard Cabinet Frame (Marshall Basketweave Grille + Gold Piping)
        FrameLayout bw = new FrameLayout(this);
        bw.setBackground(MarshallTheme.createGrilleCard(this, 12));
        bw.setPadding(dp(6), dp(9), dp(6), dp(9));
        fretboardView = new FretboardView(this);
        fretboardView.setOnFretTapListener(this::onFretboardTap);
        bw.addView(fretboardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftBlock.addView(bw, lpMatchWrap(0, dp(4), 0, dp(4)));

        // Info + Zoom + Record row
        LinearLayout infoRow = new LinearLayout(this);
        infoRow.setOrientation(LinearLayout.HORIZONTAL);
        infoRow.setGravity(Gravity.CENTER_VERTICAL);

        tvPosInfo = makeHintText();
        infoRow.addView(tvPosInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnZoom = new Button(this);
        btnZoom.setAllCaps(false);
        btnZoom.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btnZoom.setTypeface(null, Typeface.BOLD);
        btnZoom.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnZoom.setMinimumHeight(0);
        btnZoom.setMinHeight(0);
        btnZoom.setOnClickListener(v -> {
            zoomFretboard = !zoomFretboard;
            updateZoomButton();
            persistSession();
            fretboardView.setState(curBundle, pos, -1, -1, waitMode ? waitResults : null,
                    showFingers, spanishNames, zoomFretboard);
            fretboardView.requestLayout();
        });
        LinearLayout.LayoutParams zLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zLp.leftMargin = dp(8);
        infoRow.addView(btnZoom, zLp);
        leftBlock.addView(infoRow, lpMatchWrap(dp(2), 0, dp(2), dp(4)));

        tvRecordBadge = makeHintText();
        tvRecordBadge.setTextColor(MarshallTheme.COL_GOLD);
        tvRecordBadge.setTypeface(null, Typeface.BOLD);
        leftBlock.addView(tvRecordBadge, lpMatchWrap(dp(4), 0, dp(4), dp(3)));

        pstripFlow = new FlowLayout(this, dp(5), dp(5));
        pstripFlow.setVisibility(View.GONE);
        leftBlock.addView(pstripFlow, lpMatchWrap(0, dp(2), 0, dp(5)));

        // Current note + Skip button (shown in wait mode)
        LinearLayout nowRow = new LinearLayout(this);
        nowRow.setOrientation(LinearLayout.HORIZONTAL);
        nowRow.setGravity(Gravity.CENTER_VERTICAL);

        tvNow = new TextView(this);
        tvNow.setTextColor(MarshallTheme.COL_CREAM);
        tvNow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvNow.setMinHeight(dp(44));
        tvNow.setGravity(Gravity.CENTER_VERTICAL);
        tvNow.setBackground(MarshallTheme.roundedBox(this, Color.argb(190, 22, 20, 18), MarshallTheme.COL_LINE, 10, 1));
        tvNow.setPadding(dp(10), dp(6), dp(10), dp(6));
        nowRow.addView(tvNow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnSkipWait = new Button(this);
        btnSkipWait.setText("Saltar ›");
        btnSkipWait.setAllCaps(false);
        btnSkipWait.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnSkipWait.setTypeface(null, Typeface.BOLD);
        btnSkipWait.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        btnSkipWait.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 9, 1));
        btnSkipWait.setPadding(dp(10), dp(10), dp(10), dp(10));
        btnSkipWait.setVisibility(View.GONE);
        btnSkipWait.setOnClickListener(v -> advanceWaitNote(true));
        LinearLayout.LayoutParams skipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        skipLp.leftMargin = dp(6);
        nowRow.addView(btnSkipWait, skipLp);
        leftBlock.addView(nowRow, lpMatchWrap(0, dp(2), 0, dp(5)));

        // Soft Speed Trainer suggestion bar (+3 BPM optional)
        speedSuggestBar = new LinearLayout(this);
        speedSuggestBar.setOrientation(LinearLayout.HORIZONTAL);
        speedSuggestBar.setGravity(Gravity.CENTER_VERTICAL);
        speedSuggestBar.setBackground(MarshallTheme.roundedBox(this, Color.parseColor("#1B2D20"), MarshallTheme.COL_OK, 9, 1));
        speedSuggestBar.setPadding(dp(10), dp(7), dp(8), dp(7));
        speedSuggestBar.setVisibility(View.GONE);

        tvSpeedSuggest = new TextView(this);
        tvSpeedSuggest.setTextColor(MarshallTheme.COL_CREAM);
        tvSpeedSuggest.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        speedSuggestBar.addView(tvSpeedSuggest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnSpeedAccept = new Button(this);
        btnSpeedAccept.setText("Subir");
        btnSpeedAccept.setAllCaps(false);
        btnSpeedAccept.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnSpeedAccept.setTypeface(null, Typeface.BOLD);
        btnSpeedAccept.setTextColor(MarshallTheme.COL_INK);
        btnSpeedAccept.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_OK, MarshallTheme.COL_OK, 7, 1));
        btnSpeedAccept.setPadding(dp(10), dp(5), dp(10), dp(5));
        btnSpeedAccept.setMinimumHeight(0);
        btnSpeedAccept.setMinHeight(0);
        btnSpeedAccept.setOnClickListener(v -> {
            if (suggestedBpm > 0) {
                setBpm(suggestedBpm);
                consecutiveCleanRounds = 0;
                speedSuggestBar.setVisibility(View.GONE);
                tvMsg.setText("¡Vamos a " + bpm + " BPM! Mantén la mano relajada.");
                persistSession();
            }
        });
        speedSuggestBar.addView(btnSpeedAccept);
        leftBlock.addView(speedSuggestBar, lpMatchWrap(0, dp(2), 0, dp(5)));

        seqFlow = new FlowLayout(this, dp(5), dp(5));
        leftBlock.addView(seqFlow, lpMatchWrap(0, dp(2), 0, dp(5)));

        tvStat = new TextView(this);
        tvStat.setTextColor(MarshallTheme.COL_MUTED);
        tvStat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        leftBlock.addView(tvStat, lpMatchWrap(dp(4), dp(2), dp(4), dp(6)));

        // Daily practice card (2-level habit goal: 2 min saves streak, 5/10/15 completes goal)
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(MarshallTheme.createChassisPanel(this, 12));
        card.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout pt = new LinearLayout(this);
        pt.setOrientation(LinearLayout.HORIZONTAL);
        pt.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvTitleToday = new TextView(this);
        tvTitleToday.setText("PRÁCTICA DE HOY");
        tvTitleToday.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        tvTitleToday.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        tvTitleToday.setLetterSpacing(0.06f);
        tvTitleToday.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pt.addView(tvTitleToday, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvTodayTime = new TextView(this);
        tvTodayTime.setText("0:00 / 10:00");
        tvTodayTime.setTextColor(MarshallTheme.COL_CREAM);
        tvTodayTime.setTypeface(null, Typeface.BOLD);
        tvTodayTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pt.addView(tvTodayTime);
        card.addView(pt, lpMatchWrap(0, 0, 0, dp(6)));

        FrameLayout barBg = new FrameLayout(this);
        barBg.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_LINE, 6, 1));
        barFill = new View(this);
        barFill.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_GOLD, 0, 6, 0));
        barBg.addView(barFill, new FrameLayout.LayoutParams(0, dp(10)));
        card.addView(barBg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));

        tvStreak = new TextView(this);
        tvStreak.setTextColor(MarshallTheme.COL_MUTED);
        tvStreak.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        card.addView(tvStreak, lpMatchWrap(0, dp(6), 0, dp(6)));

        // Selectable daily goal chips (5 / 10 / 15 min)
        LinearLayout goalRow = new LinearLayout(this);
        goalRow.setOrientation(LinearLayout.HORIZONTAL);
        goalRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView gLbl = makeHintText();
        gLbl.setText("Meta: ");
        goalRow.addView(gLbl);
        btnGoal5 = makeGoalChip(5);
        btnGoal10 = makeGoalChip(10);
        btnGoal15 = makeGoalChip(15);
        goalRow.addView(btnGoal5);
        goalRow.addView(btnGoal10);
        goalRow.addView(btnGoal15);
        card.addView(goalRow, lpMatchWrap(0, 0, 0, dp(6)));

        daysFlow = new FlowLayout(this, dp(4), dp(4));
        card.addView(daysFlow, lpMatchWrap(0, 0, 0, 0));

        leftBlock.addView(card, lpMatchWrap(0, dp(2), 0, dp(6)));
    }

    private Button makeGoalChip(int mins) {
        Button b = new Button(this);
        b.setText(mins + " min");
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(8), dp(3), dp(8), dp(3));
        b.setMinimumHeight(0);
        b.setMinHeight(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> {
            tracker.setGoalMinutes(mins);
            persistSession();
            showProgress();
        });
        return b;
    }

    private void buildPanelBlock() {
        panelBlock = new LinearLayout(this);
        panelBlock.setOrientation(LinearLayout.VERTICAL);
        panelBlock.setBackground(MarshallTheme.createChassisPanel(this, 14));
        panelBlock.setPadding(dp(12), dp(12), dp(12), dp(12));
        panelBlock.setLayoutParams(lpMatchWrap(0, dp(6), 0, dp(8)));

        // Signature Brushed Gold Marshall Plexi BPM Faceplate
        LinearLayout plexi = new LinearLayout(this);
        plexi.setOrientation(LinearLayout.VERTICAL);
        plexi.setBackground(MarshallTheme.createPlexiGoldPanel(this, 10));
        plexi.setPadding(dp(10), dp(10), dp(10), dp(8));

        LinearLayout bpmRow = new LinearLayout(this);
        bpmRow.setOrientation(LinearLayout.HORIZONTAL);
        bpmRow.setGravity(Gravity.CENTER);

        Button btnMinus = makeKnobButton("−", () -> setBpm(bpm - 1));
        Button btnPlus = makeKnobButton("+", () -> setBpm(bpm + 1));

        LinearLayout bpmCenter = new LinearLayout(this);
        bpmCenter.setOrientation(LinearLayout.VERTICAL);
        bpmCenter.setGravity(Gravity.CENTER_HORIZONTAL);
        bpmCenter.setPadding(dp(16), 0, dp(16), 0);

        tvBpmVal = new TextView(this);
        tvBpmVal.setText(String.valueOf(bpm));
        tvBpmVal.setTextColor(MarshallTheme.COL_INK);
        tvBpmVal.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        tvBpmVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 38);
        bpmCenter.addView(tvBpmVal);

        TextView tvBpmSmall = new TextView(this);
        tvBpmSmall.setText("TEMPO · BPM");
        tvBpmSmall.setTextColor(Color.parseColor("#3D2E0E"));
        tvBpmSmall.setTypeface(null, Typeface.BOLD);
        tvBpmSmall.setLetterSpacing(0.1f);
        tvBpmSmall.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        bpmCenter.addView(tvBpmSmall);

        pulseDot = new View(this);
        pulseDot.setBackground(MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_DARK, MarshallTheme.COL_INK));
        pulseDot.setAlpha(0.35f);
        LinearLayout.LayoutParams pulseLp = new LinearLayout.LayoutParams(dp(22), dp(22));
        pulseLp.leftMargin = dp(14);

        bpmRow.addView(btnMinus, new LinearLayout.LayoutParams(dp(46), dp(46)));
        bpmRow.addView(bpmCenter);
        bpmRow.addView(btnPlus, new LinearLayout.LayoutParams(dp(46), dp(46)));
        bpmRow.addView(pulseDot, pulseLp);
        plexi.addView(bpmRow, lpMatchWrap(0, 0, 0, dp(4)));

        sbBpm = makeSeekBar(180, bpm - 40, MarshallTheme.COL_INK, Color.parseColor("#6E541A"));
        sbBpm.setOnSeekBarChangeListener(simpleSeek(p -> {
            setBpm(40 + p);
            persistSession();
        }));
        plexi.addView(sbBpm, lpMatchWrap(0, dp(2), 0, 0));

        plexiPlate = plexi;
        panelBlock.addView(plexiPlate, lpMatchWrap(0, 0, 0, dp(10)));

        // Subdivisions + Position slider / Prev-Next
        LinearLayout subPosRow = new LinearLayout(this);
        subPosRow.setOrientation(LinearLayout.HORIZONTAL);
        subPosRow.setGravity(Gravity.BOTTOM);

        spSub = makeSpinner();
        View lSub = wrapLabeled("NOTAS POR PULSO", spSub);
        addWeighted(subPosRow, lSub, 1f, 0, 0, dp(8), 0);

        LinearLayout posBox = new LinearLayout(this);
        posBox.setOrientation(LinearLayout.VERTICAL);
        tvPosVal = new TextView(this);
        tvPosVal.setTextColor(MarshallTheme.COL_GOLD);
        tvPosVal.setTypeface(null, Typeface.BOLD);
        tvPosVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        posBox.addView(tvPosVal);
        sbPos = makeSeekBar(17, pos, MarshallTheme.COL_GOLD_BRIGHT, MarshallTheme.COL_LINE);
        sbPos.setOnSeekBarChangeListener(simpleSeek(p -> {
            pos = p;
            onParamChanged();
        }));
        posBox.addView(sbPos, lpMatchWrap(0, dp(4), 0, 0));
        lPosWrap = posBox;
        addWeighted(subPosRow, lPosWrap, 1f, 0, 0, 0, 0);

        LinearLayout pnBox = new LinearLayout(this);
        pnBox.setOrientation(LinearLayout.HORIZONTAL);
        Button btnPrev = makeSmallNavButton("◀", () -> changeKeepingState(() -> stepPos(-1)));
        Button btnNext = makeSmallNavButton("▶", () -> changeKeepingState(() -> stepPos(1)));
        addWeighted(pnBox, btnPrev, 1f, 0, 0, dp(6), 0);
        addWeighted(pnBox, btnNext, 1f, 0, 0, 0, 0);
        lPnWrap = pnBox;
        addWeighted(subPosRow, lPnWrap, 1f, 0, 0, 0, 0);

        panelBlock.addView(subPosRow, lpMatchWrap(0, 0, 0, dp(10)));
        setSpinnerListener(spSub, idx -> {
            sub = idx + 1;
            persistSession();
        });

        // Main Action Buttons: Metrónomo / Practicar
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        btnMetro = makeActionButton("Metrónomo", false, () -> {
            if (running && !practicing && !waitMode) stopEngine(false);
            else requestStart(false);
        });
        btnPrac = makeActionButton("Practicar", true, () -> {
            if (running && practicing && !waitMode) stopEngine(false);
            else handlePracticeTap();
        });
        addWeighted(actRow, btnMetro, 1f, 0, 0, dp(8), 0);
        addWeighted(actRow, btnPrac, 1f, 0, 0, 0, 0);
        panelBlock.addView(actRow, lpMatchWrap(0, 0, 0, dp(6)));

        // Dedicated "Espera mi nota" button (no metronome pressure)
        btnWait = new Button(this);
        btnWait.setText("Espera mi nota (sin metrónomo)");
        btnWait.setAllCaps(false);
        btnWait.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnWait.setTypeface(null, Typeface.BOLD);
        btnWait.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        btnWait.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 10, 1));
        btnWait.setPadding(dp(8), dp(11), dp(8), dp(11));
        btnWait.setOnClickListener(v -> {
            if (running && waitMode) stopEngine(false);
            else startWaitMode();
        });
        panelBlock.addView(btnWait, lpMatchWrap(0, 0, 0, dp(8)));

        // Always-visible Sound & Headphones Chips
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipGuide = makeChipButton("", guideOn, () -> {
            guideOn = !guideOn;
            updateGuideChipLabel();
            persistSession();
            if (guideOn && running) preloadAudio();
        });
        chipHp = makeChipButton("Audífonos: no", headphones, () -> {
            headphones = !headphones;
            styleChip(chipHp, headphones, "Audífonos");
            persistSession();
        });
        addWeighted(chipRow, chipGuide, 1.15f, 0, 0, dp(8), 0);
        addWeighted(chipRow, chipHp, 0.85f, 0, 0, 0, 0);
        panelBlock.addView(chipRow, lpMatchWrap(0, 0, 0, dp(8)));

        // Backing Track Controls (Progressions mode)
        LinearLayout bBox = new LinearLayout(this);
        bBox.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bRow1 = new LinearLayout(this);
        bRow1.setOrientation(LinearLayout.HORIZONTAL);
        bRow1.setGravity(Gravity.BOTTOM);
        chipBase = makeChipButton("Base: sí", true, () -> {
            backingOn = !backingOn;
            styleChip(chipBase, backingOn, "Base");
            if (backingOn && running) preloadAudio();
        });
        spBackingRhythm = makeSpinner();
        spPbr = makeSpinner();
        addWeighted(bRow1, chipBase, 0.85f, 0, 0, dp(6), 0);
        addWeighted(bRow1, wrapLabeled("RITMO", spBackingRhythm), 1.1f, 0, 0, dp(6), 0);
        addWeighted(bRow1, wrapLabeled("COMPASES", spPbr), 0.9f, 0, 0, 0, 0);
        bBox.addView(bRow1, lpMatchWrap(0, 0, 0, dp(8)));

        LinearLayout bRow2 = new LinearLayout(this);
        bRow2.setOrientation(LinearLayout.HORIZONTAL);
        chipBass = makeChipButton("Bajo: sí", true, () -> {
            bassOn = !bassOn;
            styleChip(chipBass, bassOn, "Bajo");
            if (bassOn && running) preloadAudio();
        });
        chipDrums = makeChipButton("Batería: no", false, () -> {
            drumsOn = !drumsOn;
            styleChip(chipDrums, drumsOn, "Batería");
        });
        addWeighted(bRow2, chipBass, 1f, 0, 0, dp(8), 0);
        addWeighted(bRow2, chipDrums, 1f, 0, 0, 0, 0);
        bBox.addView(bRow2, lpMatchWrap(0, 0, 0, dp(8)));

        setSpinnerListener(spBackingRhythm, idx -> backingRhythm = BR_VALUES[idx]);
        setSpinnerListener(spPbr, idx -> {
            pbr = PBR_VALUES[idx];
            onParamChanged();
        });

        backingBox = bBox;
        panelBlock.addView(backingBox, lpMatchWrap(0, 0, 0, 0));

        // Status messages
        tvHeard = makeHintText();
        tvHeard.setText("Escucho: —");
        tvHeard.setTextColor(MarshallTheme.COL_CREAM);
        tvHeard.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        panelBlock.addView(tvHeard, lpMatchWrap(0, dp(4), 0, dp(2)));

        tvMsg = makeHintText();
        tvMsg.setText("Toca cualquier nota del mástil para escuchar cómo suena.");
        tvMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        panelBlock.addView(tvMsg, lpMatchWrap(0, dp(2), 0, dp(6)));

        // Collapsible Settings (Ajustes del Amplificador)
        tvSettingsHeader = new TextView(this);
        tvSettingsHeader.setText("▸ AJUSTES DEL AMPLI");
        tvSettingsHeader.setTextColor(MarshallTheme.COL_GOLD);
        tvSettingsHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvSettingsHeader.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        tvSettingsHeader.setLetterSpacing(0.06f);
        tvSettingsHeader.setPadding(0, dp(8), 0, dp(8));
        panelBlock.addView(tvSettingsHeader, lpMatchWrap(0, dp(4), 0, 0));

        settingsBody = new LinearLayout(this);
        settingsBody.setOrientation(LinearLayout.VERTICAL);
        settingsBody.setVisibility(View.GONE);
        tvSettingsHeader.setOnClickListener(v -> {
            boolean open = settingsBody.getVisibility() == View.VISIBLE;
            settingsBody.setVisibility(open ? View.GONE : View.VISIBLE);
            tvSettingsHeader.setText(open ? "▸ AJUSTES DEL AMPLI" : "▾ AJUSTES DEL AMPLI");
        });

        spTimbre = makeSpinner();
        settingsBody.addView(wrapLabeled("SONIDO DE LA GUITARRA", spTimbre), lpMatchWrap(0, dp(4), 0, dp(8)));
        setSpinnerListener(spTimbre, idx -> {
            timbre = TM_VALUES[idx];
            persistSession();
            if (running) preloadAudio();
        });

        tvVolGuide = makeHintText();
        tvVolGuide.setText("Volumen escala / guía: 80%");
        settingsBody.addView(tvVolGuide);
        sbVolGuide = makeSeekBar(100, 80, MarshallTheme.COL_GOLD_BRIGHT, MarshallTheme.COL_LINE);
        sbVolGuide.setOnSeekBarChangeListener(simpleSeek(p -> {
            volGuide = p / 100f;
            tvVolGuide.setText("Volumen escala / guía: " + p + "%");
        }));
        settingsBody.addView(sbVolGuide, lpMatchWrap(0, dp(2), 0, dp(8)));

        tvVolBacking = makeHintText();
        tvVolBacking.setText("Volumen base: 70%");
        settingsBody.addView(tvVolBacking);
        sbVolBacking = makeSeekBar(100, 70, MarshallTheme.COL_GOLD_BRIGHT, MarshallTheme.COL_LINE);
        sbVolBacking.setOnSeekBarChangeListener(simpleSeek(p -> {
            volBacking = p / 100f;
            tvVolBacking.setText("Volumen base: " + p + "%");
        }));
        settingsBody.addView(sbVolBacking, lpMatchWrap(0, dp(2), 0, dp(8)));

        tvLatVal = makeHintText();
        tvLatVal.setText("Ajuste de retraso del micrófono: 90 ms");
        settingsBody.addView(tvLatVal);
        sbLat = makeSeekBar(250, 90, MarshallTheme.COL_GOLD_BRIGHT, MarshallTheme.COL_LINE);
        sbLat.setOnSeekBarChangeListener(simpleSeek(p -> {
            latMs = p;
            tvLatVal.setText("Ajuste de retraso del micrófono: " + p + " ms");
        }));
        settingsBody.addView(sbLat, lpMatchWrap(0, dp(2), 0, dp(8)));

        btnClick = makeSettingsToggle("Clic del metrónomo: sí", () -> {
            clickOn = !clickOn;
            btnClick.setText("Clic del metrónomo: " + (clickOn ? "sí" : "no"));
        });
        btnLabels = makeSettingsToggle("Etiquetas en el mástil: " + (showFingers ? "dedos" : "notas"), () -> {
            showFingers = !showFingers;
            btnLabels.setText("Etiquetas en el mástil: " + (showFingers ? "dedos" : "notas"));
            persistSession();
            lastSig = "";
            if (!running) refresh();
        });
        btnNames = makeSettingsToggle("Nombres: " + (spanishNames ? "Do Re Mi" : "C D E"), () -> {
            spanishNames = !spanishNames;
            btnNames.setText("Nombres: " + (spanishNames ? "Do Re Mi" : "C D E"));
            populateSelectors();
            persistSession();
            lastSig = "";
            if (!running) refresh();
        });
        btnReset = makeSettingsToggle("Borrar historial de práctica", () -> {
            if (resetConfirmArmed) {
                uiHandler.removeCallbacks(resetDisarmRunnable);
                resetConfirmArmed = false;
                tracker.resetAll();
                showProgress();
                btnReset.setText("Borrar historial de práctica");
            } else {
                resetConfirmArmed = true;
                btnReset.setText("Toca otra vez para confirmar");
                uiHandler.postDelayed(resetDisarmRunnable, 3000);
            }
        });

        settingsBody.addView(btnClick, lpMatchWrap(0, dp(4), 0, dp(4)));
        settingsBody.addView(btnLabels, lpMatchWrap(0, dp(4), 0, dp(4)));
        settingsBody.addView(btnNames, lpMatchWrap(0, dp(4), 0, dp(4)));
        settingsBody.addView(btnReset, lpMatchWrap(0, dp(4), 0, dp(4)));
        panelBlock.addView(settingsBody, lpMatchWrap(0, 0, 0, 0));
    }

    // ---------- Fretboard Tap (Play Note + Move Position) ----------

    private void onFretboardTap(int stringIdx, int fret) {
        // Play the tapped note immediately so the guitar sounds while exploring!
        int midi = MusicTheory.OPEN[stringIdx] + fret;
        audio.start();
        audio.scheduleNote(midi, audio.getCurrentTimeSec() + 0.01, 0.9, Math.max(0.45f, volGuide * 0.85f), 0f, timbre);

        if (waitMode && running) {
            // In noisy rooms, tapping the target note on screen advances too
            if (curBundle != null && waitIdx < curBundle.seq.size()) {
                MusicTheory.NotePos target = curBundle.seq.get(waitIdx);
                if (target.stringIdx == stringIdx && target.fret == fret) {
                    advanceWaitNote(false);
                }
            }
            return;
        }

        changeKeepingState(() -> {
            if ("esc".equals(mode)) {
                int[] res = octave3Str
                        ? MusicTheory.pickOctaveAt(curIv(), root, stringIdx, fret)
                        : MusicTheory.pickAt(curIv(), root, stringIdx, fret);
                selS = res[0];
                selJ = res[1];
            } else if ("prg".equals(mode)) {
                area = Math.max(1, fret);
            } else {
                pos = Math.max(0, Math.min(MusicTheory.FR - MusicTheory.W + 1, fret - 2));
            }
        });
    }

    // ---------- P0 Smart Conflict Resolver on "Practicar" ----------

    private void handlePracticeTap() {
        if (isLoud() && !headphones) {
            String msg = "Tienes activado el sonido guía/base sin audífonos. Si usas el altavoz, el micrófono escuchará la propia app.";
            new AlertDialog.Builder(this)
                    .setTitle("¿Cómo quieres practicar?")
                    .setMessage(msg)
                    .setPositiveButton("Llevo audífonos (evaluar)", (d, w) -> {
                        headphones = true;
                        styleChip(chipHp, true, "Audífonos");
                        persistSession();
                        requestStart(true);
                    })
                    .setNeutralButton("Altavoz (solo guía)", (d, w) -> startSessionInternal(true, false))
                    .setNegativeButton("Sin guía (evaluar)", (d, w) -> {
                        guideOn = false;
                        if ("prg".equals(mode)) {
                            backingOn = false;
                            styleChip(chipBase, false, "Base");
                        }
                        updateGuideChipLabel();
                        persistSession();
                        requestStart(true);
                    })
                    .show();
            return;
        }
        requestStart(true);
    }

    // ---------- "Espera mi nota" Mode (Zero-Stress Learning) ----------

    private void startWaitMode() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startWaitModeInternal(true);
        } else {
            pendingWaitLaunch = true;
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void startWaitModeInternal(boolean hasMicPermission) {
        stopEngine(true);
        curBundle = buildAll();
        if (curBundle == null || curBundle.seq.size() < 2) return;

        audio.start();
        audio.newSession();
        preloadAudio();

        waitMode = true;
        practicing = true;
        running = true;
        waitIdx = 0;
        waitStableMidi = -1;
        waitStableCount = 0;
        waitAdvancePending = false;
        waitResults.clear();
        speedSuggestBar.setVisibility(View.GONE);

        micOK = hasMicPermission && pitchDetector.start();
        updateActionButtons();
        showCurrentWaitNote();

        tvMsg.setText(micOK
                ? "Toca la nota resaltada a tu ritmo. Si hay ruido, toca la nota en el mástil o pulsa «Saltar»."
                : "Sin micrófono: toca cada nota del mástil o usa «Saltar» para recorrer la figura.");

        lastTrackMs = System.currentTimeMillis();
        uiHandler.post(loopRunnable);
        uiHandler.postDelayed(trackRunnable, 1000);
    }

    private void showCurrentWaitNote() {
        if (curBundle == null || curBundle.seq.isEmpty()) return;
        MusicTheory.NotePos q = curBundle.seq.get(waitIdx);
        int nextK = (waitIdx + 1) % curBundle.seq.size();
        fretboardView.setState(curBundle, pos, waitIdx, nextK, waitResults, showFingers, spanishNames, zoomFretboard);
        drawSeqStrip(waitIdx, waitResults);

        SpannableStringBuilder nowTxt = new SpannableStringBuilder();
        appendStyled(nowTxt, MusicTheory.noteName(q.midi, spanishNames) + "  ", MarshallTheme.COL_GOLD_BRIGHT, 1.95f, true);
        nowTxt.append("cuerda ").append(String.valueOf(6 - q.stringIdx))
                .append(" · traste ").append(String.valueOf(q.fret));
        if (q.finger > 0 && curBundle.pattern != null) {
            nowTxt.append(" · dedo ").append(String.valueOf(q.finger));
        }
        tvNow.setText(nowTxt);
        tvStat.setText("Espera mi nota · paso " + (waitIdx + 1) + " de " + curBundle.seq.size());

        // Optionally play gentle reference note when moving to next step
        if (guideOn) {
            audio.scheduleNote(q.midi, audio.getCurrentTimeSec() + 0.02, 0.55, volGuide * 0.65f, 0f, timbre);
        }
    }

    private void advanceWaitNote(boolean skipped) {
        if (!waitMode || curBundle == null || curBundle.seq.isEmpty()) return;
        waitResults.put(waitIdx, skipped ? "early" : "ok");
        waitIdx++;
        waitStableMidi = -1;
        waitStableCount = 0;
        waitAdvancePending = false;

        if (waitIdx >= curBundle.seq.size()) {
            waitIdx = 0;
            waitResults.clear();
            tvStat.setText("¡Vuelta completa! Repite o pasa a «Practicar» con metrónomo.");
        }
        showCurrentWaitNote();
    }

    private void tickWaitMode() {
        if (waitAdvancePending) {
            if (System.currentTimeMillis() >= waitAdvanceAtMs) {
                advanceWaitNote(false);
            }
            return;
        }
        if (!micOK || curBundle == null || curBundle.seq.isEmpty()) return;

        PitchDetector.PitchResult pr = pitchDetector.getLatestPitch();
        tvHeard.setText("Escucho: " + (pr.valid ? MusicTheory.noteName(pr.midi, spanishNames) : "—"));
        if (!pr.valid) {
            waitStableCount = 0;
            return;
        }

        if (pr.midi == waitStableMidi) {
            waitStableCount++;
        } else {
            waitStableMidi = pr.midi;
            waitStableCount = 1;
        }

        if (waitStableCount >= 2) {
            MusicTheory.NotePos target = curBundle.seq.get(waitIdx);
            boolean match = pr.midi == target.midi || Math.abs(pr.midi - target.midi) == 12;
            if (match) {
                waitResults.put(waitIdx, "ok");
                fretboardView.setState(curBundle, pos, waitIdx, (waitIdx + 1) % curBundle.seq.size(),
                        waitResults, showFingers, spanishNames, zoomFretboard);
                waitAdvancePending = true;
                waitAdvanceAtMs = System.currentTimeMillis() + 180;
            }
        }
    }

    // ---------- Mini Native Tuner Dialog ----------

    private void openTuner() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            showTunerDialog();
        } else {
            pendingTunerLaunch = true;
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void showTunerDialog() {
        if (running) stopEngine(false);
        closeTunerDialog();

        if (!pitchDetector.start()) {
            tvMsg.setText("No pude abrir el micrófono para el afinador.");
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(MarshallTheme.createChassisPanel(this, 12));
        box.setPadding(dp(18), dp(18), dp(18), dp(16));

        TextView hint = new TextView(this);
        hint.setText("Toca una cuerda al aire:  6E · 5A · 4D · 3G · 2B · 1e");
        hint.setTextColor(MarshallTheme.COL_GOLD);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setGravity(Gravity.CENTER);
        box.addView(hint, lpMatchWrap(0, 0, 0, dp(12)));

        tunerNoteTv = new TextView(this);
        tunerNoteTv.setText("—");
        tunerNoteTv.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        tunerNoteTv.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        tunerNoteTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 56);
        tunerNoteTv.setGravity(Gravity.CENTER);
        box.addView(tunerNoteTv);

        tunerFreqTv = new TextView(this);
        tunerFreqTv.setText("Esperando sonido…");
        tunerFreqTv.setTextColor(MarshallTheme.COL_MUTED);
        tunerFreqTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tunerFreqTv.setGravity(Gravity.CENTER);
        box.addView(tunerFreqTv, lpMatchWrap(0, 0, 0, dp(12)));

        // Visual cents bar (-50 .. 0 .. +50)
        FrameLayout track = new FrameLayout(this);
        track.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD_DARK, 8, 1));
        View centerLine = new View(this);
        centerLine.setBackgroundColor(MarshallTheme.COL_OK);
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(dp(3), dp(22));
        cLp.gravity = Gravity.CENTER;
        track.addView(centerLine, cLp);

        tunerIndicator = new View(this);
        tunerIndicator.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_GOLD_BRIGHT, MarshallTheme.COL_INK, 7, 1));
        FrameLayout.LayoutParams iLp = new FrameLayout.LayoutParams(dp(14), dp(14));
        iLp.gravity = Gravity.CENTER;
        track.addView(tunerIndicator, iLp);
        box.addView(track, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24)));

        tunerStatusTv = new TextView(this);
        tunerStatusTv.setText(" ");
        tunerStatusTv.setTextColor(MarshallTheme.COL_CREAM);
        tunerStatusTv.setTypeface(null, Typeface.BOLD);
        tunerStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tunerStatusTv.setGravity(Gravity.CENTER);
        box.addView(tunerStatusTv, lpMatchWrap(0, dp(10), 0, dp(4)));

        // Playable reference string buttons
        LinearLayout refRow = new LinearLayout(this);
        refRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] refLabels = {"E", "A", "D", "G", "B", "e"};
        for (int i = 0; i < 6; i++) {
            final int strMidi = MusicTheory.OPEN[i];
            Button sb = new Button(this);
            sb.setText(refLabels[i]);
            sb.setAllCaps(false);
            sb.setTextColor(MarshallTheme.COL_CREAM);
            sb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            sb.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_LINE, 7, 1));
            sb.setPadding(0, dp(6), 0, dp(6));
            sb.setMinimumHeight(0);
            sb.setMinHeight(0);
            sb.setOnClickListener(v -> {
                audio.start();
                audio.scheduleNote(strMidi, audio.getCurrentTimeSec() + 0.01, 1.4, 0.7f, 0f, timbre);
            });
            addWeighted(refRow, sb, 1f, dp(2), 0, dp(2), 0);
        }
        box.addView(refRow, lpMatchWrap(0, dp(8), 0, 0));

        tunerDialog = new AlertDialog.Builder(this)
                .setTitle("Afinador de guitarra")
                .setView(box)
                .setPositiveButton("Listo", (d, w) -> closeTunerDialog())
                .setOnCancelListener(d -> closeTunerDialog())
                .create();
        tunerDialog.show();

        tunerActive = true;
        uiHandler.post(tunerRunnable);
    }

    private void updateTunerUi() {
        if (!tunerActive || tunerNoteTv == null || tunerFreqTv == null || tunerStatusTv == null || tunerIndicator == null) {
            return;
        }
        PitchDetector.PitchResult pr = pitchDetector.getLatestPitch();
        if (!pr.valid) {
            tunerFreqTv.setText("Esperando sonido…");
            tunerStatusTv.setText(" ");
            return;
        }
        tunerNoteTv.setText(MusicTheory.noteName(pr.midi, spanishNames));
        tunerFreqTv.setText(String.format(Locale.US, "%.1f Hz (%+.0f cents)", pr.freq, pr.cents));

        float clamped = Math.max(-50f, Math.min(50f, pr.cents));
        View parent = (View) tunerIndicator.getParent();
        float maxShift = Math.max(0f, (parent.getWidth() - tunerIndicator.getWidth()) * 0.45f);
        tunerIndicator.setTranslationX((clamped / 50f) * maxShift);

        if (Math.abs(pr.cents) <= 6f) {
            tunerStatusTv.setText("AFINADO ✓");
            tunerStatusTv.setTextColor(MarshallTheme.COL_OK);
            tunerIndicator.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_OK, MarshallTheme.COL_INK, 7, 1));
        } else if (pr.cents < 0f) {
            tunerStatusTv.setText("↑ Sube un poco (grave)");
            tunerStatusTv.setTextColor(MarshallTheme.COL_WARN);
            tunerIndicator.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_WARN, MarshallTheme.COL_INK, 7, 1));
        } else {
            tunerStatusTv.setText("↓ Baja un poco (aguda)");
            tunerStatusTv.setTextColor(MarshallTheme.COL_ERR);
            tunerIndicator.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_ERR, MarshallTheme.COL_INK, 7, 1));
        }
    }

    private void closeTunerDialog() {
        tunerActive = false;
        uiHandler.removeCallbacks(tunerRunnable);
        if (tunerDialog != null) {
            try {
                tunerDialog.dismiss();
            } catch (Exception ignored) {
            }
            tunerDialog = null;
        }
        if (!running) {
            pitchDetector.stop();
        }
    }

    // ---------- Widget Builders ----------

    private LinearLayout.LayoutParams lpMatchWrap(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(l, t, r, b);
        return lp;
    }

    private void addWeighted(LinearLayout parent, View child, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.setMargins(l, t, r, b);
        parent.addView(child, lp);
    }

    private View wrapLabeled(String title, View control) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lbl = new TextView(this);
        lbl.setText(title);
        lbl.setTextColor(MarshallTheme.COL_GOLD);
        lbl.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        lbl.setLetterSpacing(0.05f);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        box.addView(lbl, lpMatchWrap(dp(2), 0, 0, dp(3)));
        box.addView(control, lpMatchWrap(0, 0, 0, 0));
        return box;
    }

    private TextView makeHintText() {
        TextView tv = new TextView(this);
        tv.setTextColor(MarshallTheme.COL_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        return tv;
    }

    private Button makeTabButton(String text, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(4), dp(10), dp(4), dp(10));
        b.setMinimumHeight(0);
        b.setMinHeight(0);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void styleTab(Button b, boolean active) {
        if (active) {
            b.setBackground(MarshallTheme.createActiveTabButton(this, 8));
            b.setTextColor(MarshallTheme.COL_INK);
        } else {
            b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD_DARK, 8, 1));
            b.setTextColor(MarshallTheme.COL_CREAM);
        }
    }

    private Button makeKnobButton(String text, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        b.setBackground(MarshallTheme.createKnobButton(this));
        b.setPadding(0, 0, 0, 0);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private Button makeSmallNavButton(String text, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD_DARK, 8, 1));
        b.setMinHeight(dp(42));
        b.setMinimumHeight(dp(42));
        b.setPadding(0, 0, 0, 0);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private Button makeActionButton(String text, boolean primary, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(8), dp(13), dp(8), dp(13));
        if (primary) {
            b.setBackground(MarshallTheme.createGoldPrimaryButton(this, 10));
            b.setTextColor(MarshallTheme.COL_INK);
        } else {
            b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 10, 1));
            b.setTextColor(MarshallTheme.COL_CREAM);
        }
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private Button makeChipButton(String text, boolean on, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(6), dp(9), dp(6), dp(9));
        b.setMinimumHeight(0);
        b.setMinHeight(0);
        applyChipVisual(b, on);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void applyChipVisual(Button b, boolean on) {
        if (on) {
            b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_OK, MarshallTheme.COL_OK, 8, 1));
            b.setTextColor(MarshallTheme.COL_INK);
        } else {
            b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_LINE, 8, 1));
            b.setTextColor(MarshallTheme.COL_MUTED);
        }
    }

    private void styleChip(Button b, boolean on, String label) {
        b.setText(label + ": " + (on ? "sí" : "no"));
        applyChipVisual(b, on);
    }

    private void updateGuideChipLabel() {
        boolean isArpMode = "arp".equals(mode) || ("prg".equals(mode) && "arp".equals(pracType));
        String label = isArpMode ? "Sonar arpegio" : "Sonar escala";
        styleChip(chipGuide, guideOn, label);
    }

    private void updateZoomButton() {
        btnZoom.setText(zoomFretboard ? "Zoom: sí" : "Zoom: no");
        btnZoom.setBackground(MarshallTheme.roundedBox(this,
                zoomFretboard ? MarshallTheme.COL_GOLD : MarshallTheme.COL_CHASSIS_DEEP,
                MarshallTheme.COL_GOLD, 7, 1));
        btnZoom.setTextColor(zoomFretboard ? MarshallTheme.COL_INK : MarshallTheme.COL_GOLD_BRIGHT);
    }

    private Button makeSettingsToggle(String text, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(MarshallTheme.COL_CREAM);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_LINE, 8, 1));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setMinimumHeight(0);
        b.setMinHeight(0);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private Spinner makeSpinner() {
        Spinner s = new Spinner(this);
        s.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD_DARK, 8, 1));
        s.setPopupBackgroundDrawable(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS, MarshallTheme.COL_GOLD, 8, 1));
        s.setPadding(dp(8), dp(6), dp(8), dp(6));
        return s;
    }

    private void setSpinnerItems(Spinner sp, String[] items, int selectedIdx) {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(MarshallTheme.COL_CREAM);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                tv.setSingleLine(true);
                tv.setPadding(dp(4), dp(4), dp(4), dp(4));
                return tv;
            }

            @Override
            public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
                tv.setTextColor(MarshallTheme.COL_CREAM);
                tv.setBackgroundColor(MarshallTheme.COL_CHASSIS);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                tv.setPadding(dp(12), dp(10), dp(12), dp(10));
                return tv;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        updatingUi = true;
        sp.setAdapter(adapter);
        if (selectedIdx >= 0 && selectedIdx < items.length) {
            sp.setSelection(selectedIdx, false);
        }
        updatingUi = false;
    }

    private void syncSpinner(Spinner sp, int idx) {
        updatingUi = true;
        if (idx >= 0 && sp.getAdapter() != null && idx < sp.getAdapter().getCount()) {
            sp.setSelection(idx, false);
        }
        updatingUi = false;
    }

    private static boolean containsInt(int[] arr, int v) {
        for (int x : arr) if (x == v) return true;
        return false;
    }

    private static int indexOfInt(int[] arr, int v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return 0;
    }

    private interface IntConsumer {
        void accept(int val);
    }

    private void setSpinnerListener(Spinner sp, IntConsumer onPick) {
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!updatingUi) onPick.accept(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private SeekBar makeSeekBar(int max, int progress, int thumbColor, int trackColor) {
        SeekBar sb = new SeekBar(this);
        sb.setMax(max);
        sb.setProgress(progress);
        sb.setThumbTintList(ColorStateList.valueOf(thumbColor));
        sb.setProgressTintList(ColorStateList.valueOf(thumbColor));
        sb.setProgressBackgroundTintList(ColorStateList.valueOf(trackColor));
        return sb;
    }

    private SeekBar.OnSeekBarChangeListener simpleSeek(IntConsumer onChange) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && !updatingUi) onChange.accept(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        };
    }

    // ---------- Selector Population & Music State ----------

    private void populateSelectors() {
        setSpinnerItems(spRoot, spanishNames ? MusicTheory.ES : MusicTheory.ABC, root);

        if (beginnerMode) {
            activeScaleIds = BEGINNER_SCALES;
            activeProgIds = BEGINNER_PROGS;
        } else {
            activeScaleIds = new int[MusicTheory.SCALES.length];
            for (int i = 0; i < activeScaleIds.length; i++) activeScaleIds[i] = i;
            activeProgIds = new int[MusicTheory.PROGRESSIONS.length];
            for (int i = 0; i < activeProgIds.length; i++) activeProgIds[i] = i;
        }

        String[] scaleNames = new String[activeScaleIds.length];
        for (int i = 0; i < activeScaleIds.length; i++) {
            scaleNames[i] = MusicTheory.SCALES[activeScaleIds[i]].name;
        }
        int scPos = indexOfInt(activeScaleIds, scaleIdx);
        setSpinnerItems(spScale, scaleNames, scPos);
        setSpinnerItems(spScale2, scaleNames, scPos);

        String[] progNames = new String[activeProgIds.length];
        for (int i = 0; i < activeProgIds.length; i++) {
            progNames[i] = MusicTheory.PROGRESSIONS[activeProgIds[i]].name;
        }
        setSpinnerItems(spProg, progNames, indexOfInt(activeProgIds, progIdx));

        String[] chordNames = new String[MusicTheory.CHORDS.length];
        for (int i = 0; i < MusicTheory.CHORDS.length; i++) {
            chordNames[i] = MusicTheory.CHORDS[i].name;
        }
        setSpinnerItems(spChord, chordNames, chordIdx);

        String[] styleNames = new String[MusicTheory.STYLES.length];
        for (int i = 0; i < MusicTheory.STYLES.length; i++) {
            styleNames[i] = MusicTheory.STYLES[i].name;
        }
        setSpinnerItems(spStyle, styleNames, styleIdx);

        setSpinnerItems(spSpan, new String[]{"6 cuerdas (completo)", "Octava a octava (3 cuerdas)"}, octave3Str ? 1 : 0);

        int prIdx = 0;
        for (int i = 0; i < PR_VALUES.length; i++) {
            if (PR_VALUES[i].equals(pracType)) {
                prIdx = i;
                break;
            }
        }
        setSpinnerItems(spPrType, new String[]{
                "Escala del tono",
                "Modos: misma figura",
                "Modos: varias posiciones (tónica)",
                "Arpegios del acorde"
        }, prIdx);

        setSpinnerItems(spSub, new String[]{"1 (negras)", "2 (corcheas)", "3 (tresillos)", "4 (semicorcheas)"}, sub - 1);
        setSpinnerItems(spBackingRhythm, new String[]{"Rasgueo", "Sostenido", "Arpegiado"},
                "sus".equals(backingRhythm) ? 1 : ("arp".equals(backingRhythm) ? 2 : 0));
        setSpinnerItems(spPbr, new String[]{"1", "2", "4"}, pbr == 2 ? 1 : (pbr == 4 ? 2 : 0));
        setSpinnerItems(spTimbre, new String[]{"Acústica de acero", "Eléctrica limpia", "Eléctrica saturada"},
                "el".equals(timbre) ? 1 : ("sat".equals(timbre) ? 2 : 0));

        updateLevelButton();
        updateZoomButton();
    }

    private void syncScaleSpinners() {
        int scPos = indexOfInt(activeScaleIds, scaleIdx);
        syncSpinner(spScale, scPos);
        syncSpinner(spScale2, scPos);
    }

    private void updateLevelButton() {
        btnLevel.setText(beginnerMode ? "Nivel: Fácil" : "Nivel: Pro");
        btnLevel.setBackground(MarshallTheme.roundedBox(this,
                beginnerMode ? Color.parseColor("#1D3022") : MarshallTheme.COL_CHASSIS_DEEP,
                beginnerMode ? MarshallTheme.COL_OK : MarshallTheme.COL_GOLD, 9, 1));
        btnLevel.setTextColor(beginnerMode ? MarshallTheme.COL_OK : MarshallTheme.COL_GOLD_BRIGHT);
    }

    private int[] curIv() {
        return "arp".equals(mode) ? MusicTheory.CHORDS[chordIdx].intervals : MusicTheory.SCALES[scaleIdx].intervals;
    }

    private void defSel() {
        int[] sel = octave3Str
                ? MusicTheory.defOctaveSel(curIv(), root)
                : MusicTheory.defSel(curIv(), root);
        selS = sel[0];
        selJ = sel[1];
    }

    private void defPos() {
        int low = ("arp".equals(mode) && MusicTheory.STYLES[styleIdx].lowStr >= 0)
                ? MusicTheory.STYLES[styleIdx].lowStr : 0;
        pos = MusicTheory.defPos(root, low);
    }

    private void stepPos(int d) {
        if ("prg".equals(mode)) {
            area = Math.max(1, Math.min(MusicTheory.FR - 2, area + 3 * d));
            return;
        }
        List<MusicTheory.Pattern> all = octave3Str
                ? MusicTheory.allOctavePats(curIv(), root)
                : MusicTheory.allPats(curIv(), root);
        int idx = -1;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).s == selS && all.get(i).j == selJ) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) {
            int next = Math.max(0, Math.min(all.size() - 1, idx + d));
            selS = all.get(next).s;
            selJ = all.get(next).j;
        }
    }

    private MusicTheory.Bundle buildAll() {
        if ("prg".equals(mode)) {
            pos = Math.max(0, Math.min(MusicTheory.FR - MusicTheory.W + 1, area - 2));
            curProg = MusicTheory.buildProgression(
                    progIdx, root, scaleIdx, pracType, styleIdx, area, octave3Str, spanishNames);
            return curProg.bundles.get(0);
        }
        int[] iv = curIv();
        if ("esc".equals(mode)) {
            return MusicTheory.buildScaleBundle(iv, root, selS, selJ, octave3Str);
        }
        MusicTheory.StyleDef sty = MusicTheory.STYLES[styleIdx];
        return sty.lowStr >= 0
                ? MusicTheory.buildSweep(iv, sty, root, pos)
                : MusicTheory.winSeq(iv, root, pos);
    }

    private void setScaleIdx(int idx) {
        scaleIdx = idx;
        syncScaleSpinners();
        defSel();
        onParamChanged();
    }

    private void applyStyleDefaultSub() {
        sub = MusicTheory.STYLES[styleIdx].defaultSub;
        syncSpinner(spSub, sub - 1);
    }

    private void setMode(String m) {
        mode = m;
        if ("arp".equals(m)) {
            applyStyleDefaultSub();
            defPos();
        } else if ("esc".equals(m)) {
            defSel();
        }
        updateModeUi();
        onParamChanged();
    }

    private void setBpm(int v) {
        bpm = Math.max(40, Math.min(220, v));
        updatingUi = true;
        sbBpm.setProgress(bpm - 40);
        updatingUi = false;
        tvBpmVal.setText(String.valueOf(bpm));
        if (running && !practicing && !waitMode && !"prg".equals(mode)) {
            tvNow.setText("Metrónomo a " + bpm + " BPM");
        }
    }

    private void updateModeUi() {
        boolean isEsc = "esc".equals(mode);
        boolean isArp = "arp".equals(mode);
        boolean isPrg = "prg".equals(mode);
        boolean isPrgArp = isPrg && "arp".equals(pracType);

        styleTab(tabEsc, isEsc);
        styleTab(tabArp, isArp);
        styleTab(tabPrg, isPrg);

        lScale.setVisibility(isEsc ? View.VISIBLE : View.GONE);
        lChord.setVisibility(isArp ? View.VISIBLE : View.GONE);
        lProg.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        rowPrType.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        lScale2.setVisibility(isPrgArp ? View.GONE : View.VISIBLE);
        rowSpan.setVisibility((isEsc || (isPrg && !isPrgArp)) ? View.VISIBLE : View.GONE);
        rowStyle.setVisibility((isArp || isPrgArp) ? View.VISIBLE : View.GONE);
        tvHint.setVisibility((isArp || isPrgArp) ? View.VISIBLE : View.GONE);
        lPosWrap.setVisibility(isArp ? View.VISIBLE : View.GONE);
        lPnWrap.setVisibility(isArp ? View.GONE : View.VISIBLE);
        backingBox.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        pstripFlow.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        plexiPlate.setVisibility(beginnerMode && waitMode ? View.GONE : View.VISIBLE);

        if (isArp || isPrgArp) {
            tvHint.setText(MusicTheory.STYLES[styleIdx].desc + " Toca el mástil para mover la zona.");
        }
        updateGuideChipLabel();
        updateActionButtons();
        updateLevelButton();
    }

    private void updateActionButtons() {
        btnMetro.setText(running && !practicing && !waitMode ? "Detener" : ("prg".equals(mode) ? "Solo base" : "Metrónomo"));
        btnPrac.setText(running && practicing && !waitMode ? "Detener" : "Practicar");
        btnWait.setText(running && waitMode ? "Detener «Espera mi nota»" : "Espera mi nota (sin metrónomo)");
        btnSkipWait.setVisibility(running && waitMode ? View.VISIBLE : View.GONE);
        btnQuickStart.setText(running ? "■ Detener práctica" : "▶ Retomar (2 min)");
        powerJewel.setBackground(MarshallTheme.createJewelLamp(
                this,
                running ? MarshallTheme.COL_JEWEL_RED : MarshallTheme.COL_JEWEL_DARK,
                MarshallTheme.COL_GOLD
        ));
    }

    private void onParamChanged() {
        if (running) stopEngine(true);
        speedSuggestBar.setVisibility(View.GONE);
        consecutiveCleanRounds = 0;
        lastEvaluatedRound = -1;
        updateActionButtons();
        refresh();
        persistSession();
    }

    private void changeKeepingState(Runnable fn) {
        int was = running ? (waitMode ? 3 : (practicing ? 2 : 1)) : 0;
        if (running) stopEngine(true);
        fn.run();
        updateActionButtons();
        refresh();
        persistSession();
        if (was == 3) startWaitMode();
        else if (was == 2) requestStart(true);
        else if (was == 1) requestStart(false);
    }

    private void refresh() {
        curBundle = buildAll();
        updatingUi = true;
        sbPos.setProgress(Math.max(0, Math.min(17, pos)));
        updatingUi = false;
        tvPosVal.setText("TRASTE INICIAL: " + pos + "–" + (pos + MusicTheory.W - 1));

        tvPosInfo.setVisibility("arp".equals(mode) ? View.GONE : View.VISIBLE);
        if ("esc".equals(mode) && curBundle.pattern != null) {
            MusicTheory.Pattern p = curBundle.pattern;
            if (p.octave3Str) {
                tvPosInfo.setText("Octava " + (6 - p.minStr) + "ª–" + (6 - p.maxStr) + "ª · trastes " + p.minF + "–" + p.maxF);
            } else {
                int[] iv = curIv();
                tvPosInfo.setText("Desde " + MusicTheory.noteName(root + iv[p.s], spanishNames)
                        + " (grado " + (p.s + 1) + ") · trastes " + p.minF + "–" + p.maxF);
            }
        } else if ("prg".equals(mode)) {
            if ("modo_fijo".equals(pracType)) {
                tvPosInfo.setText("Misma figura (~traste " + area + ") · cambia tónica por acorde");
            } else if ("modo_pos".equals(pracType)) {
                tvPosInfo.setText("Varias posiciones · énfasis en tónica del acorde");
            } else {
                tvPosInfo.setText("Zona ~traste " + area + " · toca el mástil para mover");
            }
            lastCi = -2;
            drawProgStrip(-1);
        }

        int best = tracker.getBestBpm(currentRecordKey());
        if (best > 0) {
            tvRecordBadge.setVisibility(View.VISIBLE);
            tvRecordBadge.setText("★ Récord limpio: " + best + " BPM");
        } else {
            tvRecordBadge.setVisibility(View.GONE);
        }

        fretboardView.setState(curBundle, pos, -1, -1, null, showFingers, spanishNames, zoomFretboard);
        drawSeqStrip(-1, null);

        if ("prg".equals(mode)) {
            tvNow.setText("Progresión de " + curProg.names.size()
                    + " acordes. Toca un acorde arriba para ver su figura.");
        } else if (curBundle.seq.size() < 2) {
            tvNow.setText("Muy pocas notas aquí. Toca otra zona del mástil.");
        } else {
            tvNow.setText(curBundle.seq.size() + " notas · pulsa «Espera mi nota» o «Practicar».");
        }
        tvStat.setText("");
    }

    private void drawProgStrip(int activeCi) {
        pstripFlow.removeAllViews();
        for (int i = 0; i < curProg.names.size(); i++) {
            final int chordIndex = i;
            boolean cur = i == activeCi;
            TextView pill = new TextView(this);
            pill.setText(curProg.names.get(i) + (pbr > 1 ? " ×" + pbr : ""));
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            pill.setPadding(dp(10), dp(5), dp(10), dp(5));
            pill.setBackground(MarshallTheme.roundedBox(this,
                    cur ? MarshallTheme.COL_GOLD_BRIGHT : MarshallTheme.COL_CHASSIS,
                    cur ? MarshallTheme.COL_GOLD_BRIGHT : MarshallTheme.COL_GOLD_DARK, 7, 1));
            pill.setTextColor(cur ? MarshallTheme.COL_INK : MarshallTheme.COL_CREAM);
            pill.setTypeface(null, cur ? Typeface.BOLD : Typeface.NORMAL);
            pill.setOnClickListener(v -> {
                if (!running && chordIndex < curProg.bundles.size()) {
                    curBundle = curProg.bundles.get(chordIndex);
                    fretboardView.setState(curBundle, pos, -1, -1, null, showFingers, spanishNames, zoomFretboard);
                    drawSeqStrip(-1, null);
                    drawProgStrip(chordIndex);
                    String lbl = curProg.names.get(chordIndex);
                    if (curBundle.modeLabel != null && !"arp".equals(pracType)) {
                        lbl += " · " + curBundle.modeLabel;
                    }
                    tvNow.setText("Vista previa: " + lbl + " (" + curBundle.seq.size() + " notas)");
                }
            });
            pstripFlow.addView(pill);
        }
    }

    private void drawSeqStrip(int activeK, @Nullable Map<Integer, String> rm) {
        seqFlow.removeAllViews();
        if (curBundle == null) return;
        for (int k = 0; k < curBundle.seq.size(); k++) {
            MusicTheory.NotePos q = curBundle.seq.get(k);
            boolean isCur = k == activeK;
            String res = rm != null ? rm.get(k) : null;

            int bg = isCur ? MarshallTheme.COL_GOLD_BRIGHT : MarshallTheme.COL_CHASSIS;
            int stroke = MarshallTheme.COL_LINE;
            int textCol = isCur ? MarshallTheme.COL_INK : MarshallTheme.COL_MUTED;
            if (!isCur && res != null) {
                switch (res) {
                    case "ok": stroke = MarshallTheme.COL_OK; textCol = MarshallTheme.COL_OK; break;
                    case "early":
                    case "late": stroke = MarshallTheme.COL_WARN; textCol = MarshallTheme.COL_WARN; break;
                    case "miss": stroke = MarshallTheme.COL_ERR; textCol = MarshallTheme.COL_ERR; break;
                }
            } else if (isCur) {
                stroke = MarshallTheme.COL_GOLD_BRIGHT;
            }

            TextView pill = new TextView(this);
            pill.setText(MusicTheory.pickArrow(q.pick) + MusicTheory.noteName(q.midi, spanishNames));
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            pill.setPadding(dp(8), dp(3), dp(8), dp(3));
            pill.setBackground(MarshallTheme.roundedBox(this, bg, stroke, 7, 1));
            pill.setTextColor(textCol);
            pill.setTypeface(null, isCur ? Typeface.BOLD : Typeface.NORMAL);
            seqFlow.addView(pill);
        }
    }

    // ---------- Practice Control, Audio Scheduling & Evaluation ----------

    private void requestStart(boolean prac) {
        if (prac) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                startSessionInternal(true, true);
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
            }
        } else {
            startSessionInternal(false, false);
        }
    }

    private void startSessionInternal(boolean prac, boolean hasMicPermission) {
        stopEngine(true);
        audio.start();

        waitMode = false;
        practicing = prac;
        running = true;
        lastEvaluatedRound = -1;
        consecutiveCleanRounds = 0;
        speedSuggestBar.setVisibility(View.GONE);
        updateActionButtons();

        curBundle = buildAll();
        if (prac) {
            if (curBundle.seq.size() < 2) {
                running = false;
                practicing = false;
                updateActionButtons();
                return;
            }
            micOK = hasMicPermission && pitchDetector.start();
            tvMsg.setText(micOK
                    ? "Evaluando en vivo con micrófono."
                    : "Modo guiado (altavoz): sigue el pulso y escucha la guía.");
        } else {
            pitchDetector.stop();
            micOK = false;
        }

        steps.clear();
        beatLog.clear();
        stepG = 0;
        beatsSeen = 0;
        lastSig = "";
        lastP = -1;
        lastBlk = -1;
        lastK = 0;
        lastQ = null;
        lastUp = true;
        lastCi = -2;

        audio.newSession();
        preloadAudio();

        double t0 = audio.getCurrentTimeSec() + 0.15;
        nbT = t0;
        nb = 0;
        nsT = t0 + 4.0 * 60.0 / bpm;

        if (!prac && !"prg".equals(mode)) {
            tvNow.setText("Metrónomo a " + bpm + " BPM");
        }

        lastTrackMs = System.currentTimeMillis();
        uiHandler.post(loopRunnable);
        uiHandler.postDelayed(trackRunnable, 1000);
    }

    private void stopEngine(boolean quiet) {
        uiHandler.removeCallbacks(loopRunnable);
        uiHandler.removeCallbacks(trackRunnable);
        if (running) {
            long now = System.currentTimeMillis();
            float dt = Math.min(2f, (now - lastTrackMs) / 1000f);
            tracker.addSeconds(dt);
        }
        audio.endSession();
        running = false;
        practicing = false;
        waitMode = false;
        beatLog.clear();
        if (!quiet) {
            pitchDetector.stop();
            micOK = false;
            updateActionButtons();
            refresh();
            showProgress();
        }
    }

    private void preloadAudio() {
        Set<Integer> need = new HashSet<>();
        Set<Integer> bsNeed = new HashSet<>();
        List<MusicTheory.Bundle> arr = "prg".equals(mode)
                ? curProg.bundles
                : Collections.singletonList(curBundle);
        if (guideOn) {
            for (MusicTheory.Bundle b : arr) {
                for (MusicTheory.NotePos q : b.seq) need.add(q.midi);
            }
        }
        if ("prg".equals(mode) && backingOn) {
            for (int[] v : curProg.voicings) {
                for (int m : v) need.add(m);
            }
            if (bassOn) {
                for (int r : curProg.roots) {
                    int b = 28 + MusicTheory.mod12(r - 28);
                    bsNeed.add(b);
                    bsNeed.add(b + 7);
                }
            }
        }
        for (int m : need) audio.preloadNote(m, timbre);
        for (int m : bsNeed) audio.preloadNote(m, "bs");
    }

    private void scheduleBacking(int ci, int beat, double t, double bd) {
        int[] v = curProg.voicings.get(ci);
        if (v == null || v.length == 0) return;
        float vb = volBacking;

        if ("sus".equals(backingRhythm)) {
            if (beat == 0) audio.scheduleStrum(v, t, bd * 3.8, 0.5f * vb, timbre);
        } else if ("str".equals(backingRhythm)) {
            float gain = (beat == 0 ? 0.55f : (beat == 2 ? 0.45f : 0.33f)) * vb;
            audio.scheduleStrum(v, t, bd * 0.85, gain, timbre);
        } else {
            for (int h = 0; h < 2; h++) {
                int m = v[ARP_PATTERN[beat * 2 + h] % v.length];
                audio.scheduleNote(m, t + h * bd / 2.0, bd * 1.4, 0.5f * vb, 0f, timbre);
            }
        }

        if (bassOn && (beat == 0 || beat == 2)) {
            int cr = curProg.roots.get(ci);
            int bassMidi = 28 + MusicTheory.mod12(cr - 28) + (beat == 2 ? 7 : 0);
            audio.scheduleNote(bassMidi, t, bd * 1.8, 0.8f * vb, 0f, "bs");
        }

        if (drumsOn) {
            if (beat % 2 == 0) audio.scheduleKick(t, 0.9f * vb);
            else audio.scheduleSnare(t, 0.6f * vb);
            audio.scheduleHat(t, 0.18f * vb);
            audio.scheduleHat(t + bd / 2.0, 0.12f * vb);
        }
    }

    private void prgBeat(int bi, double t, double bd) {
        int bar = bi / 4;
        int beat = bi % 4;
        int blk = bar / pbr;
        int ci = blk % curProg.bundles.size();
        int cyc = blk / curProg.bundles.size();

        if (backingOn) scheduleBacking(ci, beat, t, bd);
        if (!practicing) return;

        MusicTheory.Bundle b = curProg.bundles.get(ci);
        int n = b.seq.size();
        if (n < 2) return;

        for (int j = 0; j < sub; j++) {
            int k;
            if (blk != lastBlk) {
                k = "modo_pos".equals(pracType) ? 0 : MusicTheory.startIdx(b, lastQ, lastUp);
                lastBlk = blk;
            } else {
                k = (lastK + 1) % n;
            }
            MusicTheory.NotePos q = b.seq.get(k);
            double ts = t + j * bd / sub;
            double d = bd / sub;
            steps.add(new StepEvent(ts, d, stepG, k, q.midi, q, b, bar, cyc, ci));
            stepG++;
            if (guideOn) {
                audio.scheduleNote(q.midi, ts, Math.max(0.25, d * 1.3), volGuide * 0.9f, 0f, timbre);
            }
            lastK = k;
            lastQ = q;
            lastUp = k < b.upLen;
        }
        if (steps.size() > 300) {
            steps.subList(0, steps.size() - 300).clear();
        }
    }

    private void tick() {
        double now = audio.getCurrentTimeSec();
        while (nbT < now + 0.18) {
            double bd = 60.0 / bpm;
            boolean acc = (nb % 4 == 0);
            int ci = -1, bar = 0, beat = 0;
            if (clickOn) audio.scheduleClick(nbT, acc);

            if ("prg".equals(mode) && nb >= 4) {
                int bi = nb - 4;
                bar = bi / 4;
                beat = bi % 4;
                ci = (bar / pbr) % curProg.bundles.size();
                prgBeat(bi, nbT, bd);
            }
            beatLog.addLast(new BeatEvent(nbT, acc, ci, bar, beat));
            nb++;
            nbT += bd;
        }

        if (practicing && !"prg".equals(mode) && curBundle.seq.size() > 1) {
            while (nsT < now + 0.18) {
                double d = 60.0 / bpm / sub;
                int n = curBundle.seq.size();
                int k = stepG % n;
                MusicTheory.NotePos q = curBundle.seq.get(k);
                int rd = stepG / n;
                steps.add(new StepEvent(nsT, d, stepG, k, q.midi, q, curBundle, rd, rd, -1));
                if (guideOn) {
                    audio.scheduleNote(q.midi, nsT, Math.max(0.25, d * 1.3), volGuide * 0.9f, 0f, timbre);
                }
                stepG++;
                nsT += d;
                if (steps.size() > 300) steps.remove(0);
            }
        }
    }

    private boolean isLoud() {
        return guideOn || ("prg".equals(mode) && backingOn);
    }

    private boolean canEvaluate() {
        return micOK && (!isLoud() || headphones);
    }

    private void judge() {
        if (!practicing || !micOK) return;
        if (!canEvaluate()) {
            tvHeard.setText("Altavoz activo: toca con guía (o activa «Audífonos» para evaluar).");
            return;
        }
        double td = audio.getCurrentTimeSec() - latMs / 1000.0;
        int m = -1;
        int p = pitchDetector.getLatestMidi();
        if (p > 0 && p == lastP) m = p;
        lastP = p;
        tvHeard.setText("Escucho: " + (p > 0 ? MusicTheory.noteName(p, spanishNames) : "—"));

        for (StepEvent s : steps) {
            if (s.res != null) continue;
            double tol = Math.max(0.09, 0.3 * s.d);
            if (m > 0 && s.hit == null && td >= s.t - 0.4 * s.d && td <= s.t + 0.6 * s.d
                    && (m == s.midi || Math.abs(m - s.midi) == 12)) {
                s.hit = td - s.t;
            }
            if (td > s.t + 0.6 * s.d) {
                if (s.hit == null) s.res = "miss";
                else if (Math.abs(s.hit) <= tol) s.res = "ok";
                else s.res = s.hit < 0 ? "early" : "late";
            }
        }
    }

    private int[] summarizeRound(int rd) {
        int a = 0, b = 0, c = 0;
        for (StepEvent s : steps) {
            if (s.rd == rd && s.res != null) {
                if ("ok".equals(s.res)) a++;
                else if ("miss".equals(s.res)) c++;
                else b++;
            }
        }
        return new int[]{a, b, c};
    }

    private int roundLen() {
        return "prg".equals(mode) ? pbr * 4 * sub * curProg.bundles.size() : curBundle.seq.size();
    }

    private void checkRoundCompletion(int currentRd) {
        int finishedRd = currentRd - 1;
        if (finishedRd < 0 || finishedRd <= lastEvaluatedRound || !canEvaluate()) return;
        lastEvaluatedRound = finishedRd;

        int n = Math.max(1, roundLen());
        int[] r = summarizeRound(finishedRd);
        int pct = Math.round(100f * r[0] / n);

        if (pct >= 85) {
            consecutiveCleanRounds++;
            boolean newRecord = tracker.recordBestBpm(currentRecordKey(), bpm);
            if (newRecord) {
                tvRecordBadge.setVisibility(View.VISIBLE);
                tvRecordBadge.setText("★ ¡Nuevo récord limpio: " + bpm + " BPM!");
            }
            if (consecutiveCleanRounds >= 2 && bpm < 220) {
                suggestedBpm = Math.min(220, bpm + 3);
                tvSpeedSuggest.setText("¡2 rondas limpias (" + pct + "%)! ¿Subimos a " + suggestedBpm + " BPM?");
                btnSpeedAccept.setText("+" + (suggestedBpm - bpm) + " BPM");
                speedSuggestBar.setVisibility(View.VISIBLE);
            }
        } else {
            consecutiveCleanRounds = 0;
            speedSuggestBar.setVisibility(View.GONE);
        }
    }

    private String buildStatText(int rd) {
        if (!micOK) return "Modo guiado: sigue el pulso y memoriza la figura.";
        if (!canEvaluate()) return "Evaluación en pausa mientras suena el altavoz.";
        int n = Math.max(1, roundLen());
        int[] r = summarizeRound(rd);
        StringBuilder sb = new StringBuilder();
        sb.append("Ronda ").append(rd + 1).append(": ✓ ").append(r[0])
                .append(" a tiempo · ◐ ").append(r[1])
                .append(" fuera · ✗ ").append(r[2])
                .append(" (de ").append(n).append(")");
        if (rd > 0) {
            int[] prev = summarizeRound(rd - 1);
            sb.append("\nRonda ").append(rd).append(": ").append(Math.round(100f * prev[0] / n)).append("% a tiempo");
        }
        return sb.toString();
    }

    private void animateBeatPulse(boolean accent) {
        pulseDot.setBackground(MarshallTheme.createJewelLamp(
                this,
                accent ? MarshallTheme.COL_JEWEL_RED : MarshallTheme.COL_GOLD_BRIGHT,
                MarshallTheme.COL_INK
        ));
        pulseDot.animate().cancel();
        pulseDot.setAlpha(1f);
        pulseDot.setScaleX(1.45f);
        pulseDot.setScaleY(1.45f);
        pulseDot.animate()
                .alpha(0.30f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(220)
                .start();
    }

    private void frame() {
        double t = audio.getCurrentTimeSec();
        while (!beatLog.isEmpty() && beatLog.peekFirst().t <= t) {
            BeatEvent b = beatLog.pollFirst();
            beatsSeen++;
            animateBeatPulse(b.accent);
            if (b.ci >= 0) {
                if (b.ci != lastCi) {
                    lastCi = b.ci;
                    drawProgStrip(b.ci);
                }
                if (!practicing) {
                    SpannableStringBuilder ssb = new SpannableStringBuilder();
                    appendStyled(ssb, curProg.names.get(b.ci) + "  ", MarshallTheme.COL_GOLD_BRIGHT, 1.45f, true);
                    ssb.append("compás ").append(String.valueOf(b.bar % (pbr * curProg.bundles.size()) + 1))
                            .append(" · tiempo ").append(String.valueOf(b.beat + 1));
                    tvNow.setText(ssb);
                }
            }
        }

        if (!practicing) return;

        StepEvent cur = null;
        for (int i = steps.size() - 1; i >= 0; i--) {
            if (steps.get(i).t <= t) {
                cur = steps.get(i);
                break;
            }
        }
        if (cur == null) {
            if (beatsSeen > 0 && beatsSeen <= 4) {
                SpannableStringBuilder ssb = new SpannableStringBuilder("Prepárate… ");
                appendStyled(ssb, String.valueOf(5 - beatsSeen), MarshallTheme.COL_GOLD_BRIGHT, 1.9f, true);
                tvNow.setText(ssb);
            }
            return;
        }

        checkRoundCompletion(cur.rd);

        curBundle = cur.bundle;
        Map<Integer, String> rm = new HashMap<>();
        StringBuilder sig = new StringBuilder().append(cur.g).append('|');
        for (StepEvent s : steps) {
            if (s.grp == cur.grp && s.res != null) {
                rm.put(s.k, s.res);
                sig.append(s.k).append(':').append(s.res).append(',');
            }
        }
        String sigStr = sig.toString();
        if (sigStr.equals(lastSig)) return;
        lastSig = sigStr;

        MusicTheory.NotePos q = cur.note;
        int nextK = (cur.k + 1) % curBundle.seq.size();
        fretboardView.setState(curBundle, pos, cur.k, nextK, rm, showFingers, spanishNames, zoomFretboard);
        drawSeqStrip(cur.k, rm);

        SpannableStringBuilder nowTxt = new SpannableStringBuilder();
        if ("prg".equals(mode) && cur.ci >= 0 && cur.ci < curProg.names.size()) {
            String chordHeader = curProg.names.get(cur.ci);
            if (("modo_fijo".equals(pracType) || "modo_pos".equals(pracType)) && curBundle.modeLabel != null) {
                chordHeader += " (" + curBundle.modeLabel + ")";
            }
            appendStyled(nowTxt, chordHeader + "  ", MarshallTheme.COL_GOLD, 1.25f, true);
        }
        appendStyled(nowTxt, MusicTheory.noteName(q.midi, spanishNames) + "  ", MarshallTheme.COL_GOLD_BRIGHT, 1.95f, true);
        nowTxt.append("cuerda ").append(String.valueOf(6 - q.stringIdx))
                .append(" · traste ").append(String.valueOf(q.fret));
        if (q.finger > 0 && curBundle.pattern != null) {
            nowTxt.append(" · dedo ").append(String.valueOf(q.finger));
        }
        if (q.pick != null) {
            nowTxt.append(" · ").append(MusicTheory.pickLabel(q.pick));
        }
        tvNow.setText(nowTxt);
        tvStat.setText(buildStatText(cur.rd));
    }

    private static void appendStyled(SpannableStringBuilder sb, String text, int color, float sizeRel, boolean bold) {
        int start = sb.length();
        sb.append(text);
        int end = sb.length();
        sb.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(sizeRel), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) {
            sb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    // ---------- 2-Level Daily Progress UI ----------

    private void showProgress() {
        float today = tracker.getTodaySeconds();
        float goal = tracker.getGoalSec();
        int goalMins = Math.round(goal / 60f);
        boolean fullDone = today >= goal;
        boolean saved = today >= PracticeTracker.MIN_GOAL_SEC;

        tvTodayTime.setText(PracticeTracker.formatMMSS(today) + " / " + goalMins + ":00");

        View parent = (View) barFill.getParent();
        parent.post(() -> {
            int fullW = parent.getWidth();
            float frac = Math.min(1f, today / goal);
            ViewGroup.LayoutParams lp = barFill.getLayoutParams();
            lp.width = Math.round(fullW * frac);
            barFill.setLayoutParams(lp);
            int barCol = fullDone ? MarshallTheme.COL_OK : (saved ? MarshallTheme.COL_GOLD_BRIGHT : MarshallTheme.COL_GOLD_DARK);
            barFill.setBackground(MarshallTheme.roundedBox(this, barCol, 0, 6, 0));
        });

        int streak = tracker.getStreakDays();
        String streakPart = " · racha " + streak + (streak == 1 ? " día" : " días");
        String status;
        if (fullDone) {
            status = "Meta de hoy cumplida ✓";
        } else if (saved) {
            status = "Racha salvada ✓ · faltan " + PracticeTracker.formatMMSS(goal - today);
        } else {
            status = "Toca " + PracticeTracker.formatMMSS(PracticeTracker.MIN_GOAL_SEC - today) + " para salvar tu racha";
        }
        tvStreak.setText(status + streakPart);

        styleGoalChip(btnGoal5, goalMins == 5);
        styleGoalChip(btnGoal10, goalMins == 10);
        styleGoalChip(btnGoal15, goalMins == 15);

        daysFlow.removeAllViews();
        for (PracticeTracker.DayInfo d : tracker.getLast14Days()) {
            TextView badge = new TextView(this);
            badge.setText(String.valueOf(d.dayOfMonth));
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            badge.setGravity(Gravity.CENTER);
            badge.setWidth(dp(23));
            badge.setHeight(dp(23));
            if (d.completed) {
                badge.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_OK, MarshallTheme.COL_OK, 5, 1));
                badge.setTextColor(MarshallTheme.COL_INK);
                badge.setTypeface(null, Typeface.BOLD);
            } else if (d.saved) {
                badge.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_GOLD, MarshallTheme.COL_GOLD_BRIGHT, 5, 1));
                badge.setTextColor(MarshallTheme.COL_INK);
                badge.setTypeface(null, Typeface.BOLD);
            } else {
                badge.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_LINE, 5, 1));
                badge.setTextColor(MarshallTheme.COL_MUTED);
            }
            daysFlow.addView(badge);
        }
    }

    private void styleGoalChip(Button b, boolean selected) {
        b.setBackground(MarshallTheme.roundedBox(this,
                selected ? MarshallTheme.COL_GOLD : MarshallTheme.COL_CHASSIS_DEEP,
                selected ? MarshallTheme.COL_GOLD_BRIGHT : MarshallTheme.COL_LINE, 6, 1));
        b.setTextColor(selected ? MarshallTheme.COL_INK : MarshallTheme.COL_MUTED);
    }
}
