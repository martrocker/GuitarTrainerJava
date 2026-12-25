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
 * styled after a vintage Marshall JCM / Plexi amplifier:
 * - Clean, distraction-free UI with secondary tools tucked inside a collapsible "Menú"
 * - Initial level selection (Principiante / Intermedio / Avanzado) tailoring exercises
 * - Diatonic mode-climbing exercise (repeat N times per degree, default 5)
 * - Harmonically filtered scale list per progression + live avoid-note marking
 * - Contextual Help explaining when to use each scale, chord, or progression
 */
public class MainActivity extends AppCompatActivity {

    private static final int[] ARP_PATTERN = {0, 2, 3, 2, 1, 2, 3, 2};
    private static final String[] PR_VALUES = {"tono", "modo_fijo", "modo_pos", "arp"};
    private static final String[] BR_VALUES = {"str", "sus", "arp"};
    private static final int[] PBR_VALUES = {1, 2, 4};
    private static final String[] TM_VALUES = {"ac", "el", "sat"};
    private static final int[] DIATONIC_REP_OPTIONS = {2, 3, 5, 8};

    // App state
    private MusicTheory.Level userLevel = MusicTheory.Level.BEGINNER;
    private boolean hasChosenLevel = false;
    private String mode = "esc"; // "esc", "arp", "prg"
    private boolean octave3Str = true;
    private boolean zoomFretboard = true;
    private boolean modernTheme = true; // Default: Estudio Moderno (ultra-lightweight & smooth)
    private boolean kidsMode = false;
    @Nullable private KidsModeView kidsModeView;
    private boolean diatonicModeExercise = false;
    private int diatonicReps = 5;
    private int diatonicDegreeIdx = 0;
    private int diatonicRepCount = 0;

    private int chordIdx = 0;
    private int styleIdx = 0;
    private int root = 9; // A
    private int scaleIdx = 17; // Pentatónica menor
    private int pos = 4;
    private int selS = 0;
    private int selJ = 0;
    private int bpm = 60;
    private int sub = 1;
    private int latMs = 90;
    private boolean showFingers = false;
    private boolean spanishNames = false;
    private boolean running = false;
    private boolean practicing = false;
    private boolean waitMode = false;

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
    private List<MusicTheory.Bundle> diatonicModesList = new ArrayList<>();

    // Level- and harmony-filtered ID arrays
    private int[] activeScaleIds = new int[]{17};
    private int[] activeProgScaleIds = new int[]{0};
    private int[] activeChordIds = new int[]{0};
    private int[] activeStyleIds = new int[]{0};
    private int[] activeProgIds = new int[]{0};

    // Audio, pitch, tracker
    private AudioEngine audio;
    private PitchDetector pitchDetector;
    private PracticeTracker tracker;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    // Dialog states
    @Nullable private android.app.Dialog tunerDialog;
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
    private double lastBlockStartSec = -1.0;
    private String lastSig = "";
    private boolean micOK = false;
    private long lastTrackMs = 0;
    private boolean updatingUi = false;
    private int diatonicNotesInMode = 0;

    // Layout containers
    private LinearLayout rootFrame;
    private LinearLayout contentHost;
    private LinearLayout stickyFooter;
    private LinearLayout selBlock;
    private LinearLayout leftBlock;
    private LinearLayout panelBlock;

    // Header
    private LinearLayout headerBar;
    private TextView titleView;
    private TextView levelPillTv;
    private Button btnMenu;
    private View powerJewel;

    // Fretboard cabinet wrapper
    private FrameLayout bwContainer;

    // Selector views
    private Button tabEsc, tabArp, tabPrg;
    private final Button[] rootChips = new Button[12];
    private Button btnSpan6, btnSpan3;
    private Button btnLabelToggle;
    private final Button[] repChips = new Button[4];
    private TextView repLblTv;
    private final List<TextView> allFieldLabels = new ArrayList<>();
    private final List<Spinner> allSpinners = new ArrayList<>();
    private Spinner spScale, spChord, spProg, spPrType, spScale2, spStyle;
    private Spinner spEscMode;
    private View lScale, lChord, lProg, rowPrType, lScale2, rowStyle, rowSpan, rowDiatonic;
    private TextView tvHint;

    // Fretboard + banners
    private FretboardView fretboardView;
    private TextView tvScaleBanner;
    private FrameLayout changeBarTrack;
    private View changeBarFill;
    private android.graphics.drawable.Drawable changeBarNormalDrawable;
    private android.graphics.drawable.Drawable changeBarWarnDrawable;
    private boolean changeBarWarnActive = false;
    private TextView tvAvoidBanner;
    private TextView tvNextHint;
    private TextView tvMilestoneToast;
    private TextView tvPosInfo;
    private FlowLayout pstripFlow;
    private TextView tvNow;
    private LinearLayout seqWindowRow;
    private final TextView[] seqSlots = new TextView[5];
    private boolean streakSavedToastShown = false;
    private int lastDiatonicToastIdx = -1;
    private TextView tvStat;
    private LinearLayout speedSuggestBar;
    private TextView tvSpeedSuggest;
    private Button btnSpeedAccept;
    private Button btnSkipWait;

    // Control panel views
    private View plexiPlate;
    private TextView tvBpmVal;
    private TextView tvBpmSmall;
    private Button btnBpmMinus, btnBpmPlus;
    private View pulseDot;
    private SeekBar sbBpm;
    private Spinner spSub;
    private View lPosWrap;
    private LinearLayout quickToolsRow;
    private Button btnPrevPos, btnNextPos;
    private TextView moreToggleTv;
    private TextView tvPosVal;
    private SeekBar sbPos;
    private Button btnMetro, btnPrac, btnWait;
    private Button chipGuide, chipHp;
    private View backingBox;
    private Button chipBase, chipBass, chipDrums;
    private Spinner spBackingRhythm, spPbr;
    private TextView tvHeard, tvMsg;

    private final ActivityResultLauncher<String> micPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (pendingTunerLaunch) {
                    pendingTunerLaunch = false;
                    if (granted) showTunerDialog();
                    else tvMsg.setText("Permiso de micrófono denegado.");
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
            uiHandler.postDelayed(this, 33); // ~30 Hz (audio still scheduled 180ms ahead)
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
            if (!streakSavedToastShown && tracker.getTodaySeconds() >= PracticeTracker.MIN_GOAL_SEC) {
                streakSavedToastShown = true;
                showMilestoneToast("¡Racha de hoy salvada! ✓ (" + tracker.getStreakDays() + " días)");
            }
            uiHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(MarshallTheme.COL_SYSTEM_BAR),
                SystemBarStyle.dark(MarshallTheme.COL_SYSTEM_BAR)
        );
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(MarshallTheme.COL_SYSTEM_BAR);
        getWindow().setNavigationBarColor(MarshallTheme.COL_SYSTEM_BAR);

        audio = new AudioEngine();
        pitchDetector = new PitchDetector();
        tracker = new PracticeTracker(this);

        PracticeTracker.SavedSession saved = tracker.loadSession();
        hasChosenLevel = saved.hasChosenLevel;
        userLevel = MusicTheory.Level.fromId(saved.userLevel);
        mode = saved.mode;
        octave3Str = saved.octave3Str;
        zoomFretboard = saved.zoomFretboard;
        modernTheme = !"marshall".equals(saved.theme);
        diatonicModeExercise = saved.diatonicModeExercise;
        diatonicReps = saved.diatonicReps;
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
        kidsMode = saved.kidsMode;
        timbre = saved.timbre;

        if (kidsMode) {
            enterKidsMode();
        } else if (!hasChosenLevel) {
            showLevelOnboardingScreen();
        } else {
            initMainScreen(!tracker.hasSavedSession());
        }
    }

    private void enterKidsMode() {
        stopEngine(true);
        closeTunerDialog();
        kidsMode = true;
        persistSession();

        // Light system bar / status bar matching white minimalist Kids Mode
        int lightBg = Color.parseColor("#F8FAFC");
        EdgeToEdge.enable(
                this,
                SystemBarStyle.light(lightBg, lightBg),
                SystemBarStyle.light(lightBg, lightBg)
        );
        getWindow().setStatusBarColor(lightBg);
        getWindow().setNavigationBarColor(lightBg);

        LinearLayout kidsShell = new LinearLayout(this);
        kidsShell.setOrientation(LinearLayout.VERTICAL);
        kidsShell.setBackgroundColor(lightBg);
        kidsModeView = new KidsModeView(this, audio, this::exitKidsMode);
        kidsShell.addView(kidsModeView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(kidsShell);

        ViewCompat.setOnApplyWindowInsetsListener(kidsShell, (v, insets) -> {
            Insets sys = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private void exitKidsMode() {
        if (kidsModeView != null) {
            kidsModeView.stopPlayback();
            kidsModeView = null;
        }
        kidsMode = false;
        persistSession();

        EdgeToEdge.enable(
                this,
                SystemBarStyle.dark(MarshallTheme.COL_SYSTEM_BAR),
                SystemBarStyle.dark(MarshallTheme.COL_SYSTEM_BAR)
        );
        getWindow().setStatusBarColor(MarshallTheme.COL_SYSTEM_BAR);
        getWindow().setNavigationBarColor(MarshallTheme.COL_SYSTEM_BAR);

        if (!hasChosenLevel) {
            showLevelOnboardingScreen();
        } else {
            initMainScreen(!tracker.hasSavedSession());
        }
    }

    private void showLevelOnboardingScreen() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setGravity(Gravity.CENTER_VERTICAL);
        screen.setBackgroundColor(modernTheme ? MarshallTheme.MOD_BG : MarshallTheme.COL_SYSTEM_BAR);
        screen.setPadding(dp(20), dp(24), dp(20), dp(24));

        ViewCompat.setOnApplyWindowInsetsListener(screen, (v, insets) -> {
            Insets sys = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(sys.left + dp(20), sys.top + dp(24), sys.right + dp(20), sys.bottom + dp(24));
            return WindowInsetsCompat.CONSUMED;
        });

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setBackground(modernTheme
                ? MarshallTheme.createModernCard(this, 16)
                : MarshallTheme.createNameplateHeader(this));
        header.setPadding(dp(16), dp(18), dp(16), dp(18));

        android.widget.ImageView emblem = new android.widget.ImageView(this);
        int embId = getResources().getIdentifier("hero_emblem", "drawable", getPackageName());
        if (embId != 0) emblem.setImageResource(embId);
        else emblem.setImageResource(R.drawable.ic_launcher_foreground);
        emblem.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        header.addView(emblem, new LinearLayout.LayoutParams(dp(56), dp(56)));

        TextView logo = new TextView(this);
        logo.setText("GUITAR TRAINER");
        logo.setTextColor(modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM);
        logo.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        logo.setLetterSpacing(0.05f);
        logo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        header.addView(logo, lpMatchWrap(0, dp(6), 0, 0));

        TextView subTitle = new TextView(this);
        subTitle.setText("Elige tu nivel para personalizar los ejercicios");
        subTitle.setTextColor(modernTheme ? MarshallTheme.MOD_ACCENT_BRIGHT : MarshallTheme.COL_GOLD_BRIGHT);
        subTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        subTitle.setGravity(Gravity.CENTER);
        header.addView(subTitle, lpMatchWrap(0, dp(6), 0, 0));

        screen.addView(header, lpMatchWrap(0, 0, 0, dp(18)));

        for (MusicTheory.Level lvl : MusicTheory.Level.values()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(modernTheme
                    ? MarshallTheme.createModernCard(this, 14)
                    : MarshallTheme.createChassisPanel(this, 12));
            card.setPadding(dp(16), dp(15), dp(16), dp(15));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> {
                applyLevelDefaults(lvl, true);
                hasChosenLevel = true;
                persistSession();
                initMainScreen(true);
            });

            TextView t = new TextView(this);
            t.setText(lvl.title.toUpperCase(Locale.ROOT));
            t.setTextColor(modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT);
            t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            t.setLetterSpacing(0.05f);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            card.addView(t);

            TextView d = new TextView(this);
            d.setText(lvl.desc);
            d.setTextColor(modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_CREAM);
            d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            card.addView(d, lpMatchWrap(0, dp(4), 0, 0));

            screen.addView(card, lpMatchWrap(0, 0, 0, dp(10)));
        }

        // White minimalist card entry for Kids Mode right on start screen
        LinearLayout kidsCard = new LinearLayout(this);
        kidsCard.setOrientation(LinearLayout.VERTICAL);
        kidsCard.setBackground(MarshallTheme.roundedBox(this, Color.WHITE, Color.parseColor("#38BDF8"), 14, 2));
        kidsCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        kidsCard.setClickable(true);
        kidsCard.setFocusable(true);
        kidsCard.setOnClickListener(v -> enterKidsMode());

        TextView kt = new TextView(this);
        kt.setText("MODO NIÑOS");
        kt.setTextColor(Color.parseColor("#0284C7"));
        kt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        kt.setLetterSpacing(0.05f);
        kt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        kidsCard.addView(kt);

        TextView kd = new TextView(this);
        kd.setText("Diseño blanco y sencillo con acordes, rasgueo y canciones fáciles.");
        kd.setTextColor(Color.parseColor("#475569"));
        kd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        kidsCard.addView(kd, lpMatchWrap(0, dp(3), 0, 0));

        screen.addView(kidsCard, lpMatchWrap(0, dp(4), 0, 0));

        setContentView(screen);
    }

    private void applyLevelDefaults(MusicTheory.Level lvl, boolean resetPracticeChoice) {
        userLevel = lvl;
        if (resetPracticeChoice) {
            if (lvl == MusicTheory.Level.BEGINNER) {
                bpm = 60;
                octave3Str = true;
                diatonicModeExercise = false;
                scaleIdx = 17; // Pentatónica menor
                progIdx = 1; // Pop I-V-vi-IV
                chordIdx = 0; // Mayor
                styleIdx = 0; // Sweep 3 cuerdas
                pracType = "tono";
            } else if (lvl == MusicTheory.Level.INTERMEDIATE) {
                bpm = 75;
                octave3Str = false;
                scaleIdx = 0; // Mayor (Jónica)
                progIdx = 1;
                chordIdx = 2; // Dom 7
                styleIdx = 2; // Sweep 5 cuerdas
            } else {
                bpm = 90;
                octave3Str = false;
                scaleIdx = 0;
                progIdx = 8; // ii-V-I
                chordIdx = 3; // Maj7
                styleIdx = 3; // Neoclásico + giro
            }
        }
        sanitizeIndicesForLevel();
    }

    private void sanitizeIndicesForLevel() {
        int[] scs = MusicTheory.scalesForLevel(userLevel);
        if (!containsInt(scs, scaleIdx)) scaleIdx = scs[0];
        int[] chs = MusicTheory.chordsForLevel(userLevel);
        if (!containsInt(chs, chordIdx)) chordIdx = chs[0];
        int[] sts = MusicTheory.stylesForLevel(userLevel);
        if (!containsInt(sts, styleIdx)) styleIdx = sts[0];
        int[] prs = MusicTheory.progsForLevel(userLevel);
        if (!containsInt(prs, progIdx)) progIdx = prs[0];
    }

    private void initMainScreen(boolean resetPos) {
        buildUi();
        // Solid obsidian/charcoal outer frame so phone notch, status bar & nav bar stay pure dark
        LinearLayout systemShell = new LinearLayout(this);
        systemShell.setOrientation(LinearLayout.VERTICAL);
        systemShell.setBackgroundColor(MarshallTheme.COL_SYSTEM_BAR);
        systemShell.addView(rootFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(systemShell);
        applyActiveTheme();

        ViewCompat.setOnApplyWindowInsetsListener(systemShell, (v, insets) -> {
            Insets sys = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        sanitizeIndicesForLevel();
        populateSelectors();
        if (resetPos) {
            defSel();
            defPos();
        }
        updateModeUi();
        setBpm(bpm);
        refresh();
        updateActionButtons();
        applyOrientationLayout(getResources().getConfiguration());
    }

    private void persistSession() {
        PracticeTracker.SavedSession s = new PracticeTracker.SavedSession();
        s.hasChosenLevel = hasChosenLevel;
        s.userLevel = userLevel.id;
        s.mode = mode;
        s.octave3Str = octave3Str;
        s.zoomFretboard = zoomFretboard;
        s.theme = modernTheme ? "modern" : "marshall";
        s.diatonicModeExercise = diatonicModeExercise;
        s.diatonicReps = diatonicReps;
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
        s.kidsMode = kidsMode;
        s.timbre = timbre;
        s.goalMinutes = Math.round(tracker.getGoalSec() / 60f);
        tracker.saveSession(s);
    }

    private String currentRecordKey() {
        if ("arp".equals(mode)) return "arp_" + root + "_" + chordIdx + "_" + styleIdx;
        if ("prg".equals(mode)) return "prg_" + root + "_" + progIdx + "_" + pracType;
        if (diatonicModeExercise) return "diat_" + root + "_" + scaleIdx + "_" + (octave3Str ? "3s" : "6s");
        return "esc_" + root + "_" + scaleIdx + "_" + (octave3Str ? "3s" : "6s");
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (kidsModeView != null) {
            kidsModeView.refreshOrientation();
        } else if (rootFrame != null && contentHost != null) {
            applyOrientationLayout(newConfig);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        persistSession();
        if (kidsModeView != null) {
            kidsModeView.stopPlayback();
        }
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
        if (kidsModeView != null) {
            kidsModeView.stopPlayback();
        }
        if (!running) {
            pitchDetector.stop();
            micOK = false;
            audio.stop();
        }
    }

    @Override
    protected void onDestroy() {
        closeTunerDialog();
        if (kidsModeView != null) {
            kidsModeView.stopPlayback();
            kidsModeView = null;
        }
        stopEngine(true);
        pitchDetector.stop();
        audio.shutdown();
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ---------- Clean Main UI (Marshall Amp Aesthetic) ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildUi() {
        allFieldLabels.clear();
        allSpinners.clear();
        rootFrame = new LinearLayout(this);
        rootFrame.setOrientation(LinearLayout.VERTICAL);
        rootFrame.setBackground(MarshallTheme.createTolexBackground(this));

        // Clean single-row Header matching approved mockups: Title + inline Level pill + Menú + PWR
        headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setPadding(dp(12), dp(8), dp(10), dp(8));

        titleView = new TextView(this);
        titleView.setText("GUITAR TRAINER");
        titleView.setTextColor(MarshallTheme.MOD_TEXT);
        titleView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        titleView.setLetterSpacing(0.04f);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        headerBar.addView(titleView);

        levelPillTv = new TextView(this);
        levelPillTv.setText(userLevel.title);
        levelPillTv.setTextColor(MarshallTheme.MOD_INK);
        levelPillTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        levelPillTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        levelPillTv.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_MINT, 0, 12, 0));
        levelPillTv.setPadding(dp(9), dp(3), dp(9), dp(3));
        LinearLayout.LayoutParams lvlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lvlLp.leftMargin = dp(8);
        headerBar.addView(levelPillTv, lvlLp);

        View spacer = new View(this);
        headerBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        btnMenu = new Button(this);
        btnMenu.setText("Menú");
        btnMenu.setAllCaps(false);
        btnMenu.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnMenu.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnMenu.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        btnMenu.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 8, 1));
        btnMenu.setCompoundDrawablePadding(dp(6));
        setTintedStartIcon(btnMenu, R.drawable.ic_menu, MarshallTheme.MOD_TEXT, 18);
        btnMenu.setPadding(dp(11), dp(7), dp(12), dp(7));
        btnMenu.setMinHeight(dp(40));
        btnMenu.setMinimumHeight(dp(40));
        btnMenu.setOnClickListener(v -> openMainMenu());
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mLp.rightMargin = dp(8);
        headerBar.addView(btnMenu, mLp);

        powerJewel = new View(this);
        powerJewel.setBackground(MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_DARK, MarshallTheme.COL_GOLD));
        headerBar.addView(powerJewel, new LinearLayout.LayoutParams(dp(13), dp(13)));

        rootFrame.addView(headerBar, lpMatchWrap(dp(10), dp(8), dp(10), dp(6)));

        contentHost = new LinearLayout(this);
        contentHost.setOrientation(LinearLayout.VERTICAL);
        rootFrame.addView(contentHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildSelBlock();
        buildLeftBlock();
        buildPanelBlock();
        buildStickyFooter();
    }

    /**
     * Single-row ultra-compact transport bar:
     * [metronome icon]  [play/stop Play]  [Espera]
     * Docks cleanly at bottom in portrait; moves to right column in landscape so fretboard stays 100% clear.
     */
    private void buildStickyFooter() {
        stickyFooter = new LinearLayout(this);
        stickyFooter.setOrientation(LinearLayout.HORIZONTAL);
        stickyFooter.setGravity(Gravity.CENTER_VERTICAL);
        stickyFooter.setPadding(dp(10), dp(7), dp(10), dp(7));

        // Metronome icon-only compact button (saves horizontal & vertical space)
        btnMetro = new Button(this);
        btnMetro.setText("");
        btnMetro.setContentDescription("Metrónomo");
        btnMetro.setAllCaps(false);
        btnMetro.setMinWidth(dp(50));
        btnMetro.setMinimumWidth(dp(50));
        btnMetro.setMinHeight(dp(46));
        btnMetro.setMinimumHeight(dp(46));
        btnMetro.setPadding(dp(14), 0, dp(14), 0);
        btnMetro.setOnClickListener(v -> {
            if (running && !practicing && !waitMode) stopEngine(false);
            else requestStart(false);
        });
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(50), dp(46));
        mLp.rightMargin = dp(8);
        stickyFooter.addView(btnMetro, mLp);

        // Main compact Play / Stop button
        btnPrac = makeActionButton("Play", true, () -> {
            if (running && practicing && !waitMode) stopEngine(false);
            else if (running && !practicing && !waitMode) stopEngine(false);
            else handlePracticeTap();
        });
        btnPrac.setMinHeight(dp(46));
        btnPrac.setPadding(dp(12), dp(8), dp(12), dp(8));
        btnPrac.setCompoundDrawablePadding(dp(6));
        addWeighted(stickyFooter, btnPrac, 1.35f, 0, 0, dp(8), 0);

        // Compact "Espera" button (no-metronome note-by-note mode)
        btnWait = new Button(this);
        btnWait.setText("Espera");
        btnWait.setAllCaps(false);
        btnWait.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnWait.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        btnWait.setMinHeight(dp(46));
        btnWait.setPadding(dp(10), dp(8), dp(10), dp(8));
        btnWait.setOnClickListener(v -> {
            if (running && waitMode) stopEngine(false);
            else startWaitMode();
        });
        addWeighted(stickyFooter, btnWait, 0.9f, 0, 0, 0, 0);
    }

    private void applyOrientationLayout(Configuration cfg) {
        boolean landscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE;
        contentHost.removeAllViews();
        detach(selBlock);
        detach(leftBlock);
        detach(panelBlock);
        detach(stickyFooter);

        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, landscape ? 14 : 16);

        if (landscape) {
            LinearLayout cols = new LinearLayout(this);
            cols.setOrientation(LinearLayout.HORIZONTAL);
            cols.setPadding(dp(10), 0, dp(10), dp(6));

            // Left column: 100% pure unobstructed fretboard + scale banner
            ScrollView leftScroll = new ScrollView(this);
            leftScroll.setFillViewport(true);
            leftScroll.addView(leftBlock);
            LinearLayout.LayoutParams lpLeft = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.45f);
            lpLeft.rightMargin = dp(10);
            cols.addView(leftScroll, lpLeft);

            // Right column: controls + compact transport bar (never covers fretboard!)
            LinearLayout rightWrap = new LinearLayout(this);
            rightWrap.setOrientation(LinearLayout.VERTICAL);

            ScrollView rightScroll = new ScrollView(this);
            rightScroll.setFillViewport(true);
            LinearLayout rightCol = new LinearLayout(this);
            rightCol.setOrientation(LinearLayout.VERTICAL);
            rightCol.addView(selBlock);
            rightCol.addView(panelBlock);
            rightScroll.addView(rightCol);
            rightWrap.addView(rightScroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            rightWrap.addView(stickyFooter, lpMatchWrap(0, dp(4), 0, 0));

            cols.addView(rightWrap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));
            contentHost.addView(cols, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(10), 0, dp(10), dp(14));
            col.addView(selBlock);
            col.addView(leftBlock);
            col.addView(panelBlock);
            scroll.addView(col);
            contentHost.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            contentHost.addView(stickyFooter, lpMatchWrap(0, 0, 0, 0));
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
        selBlock.setPadding(dp(10), dp(9), dp(10), dp(8));
        selBlock.setLayoutParams(lpMatchWrap(0, 0, 0, dp(6)));

        // Tabs (large touch targets)
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabEsc = makeTabButton("Escalas", () -> setMode("esc"));
        tabArp = makeTabButton("Arpegios", () -> setMode("arp"));
        tabPrg = makeTabButton("Progresiones", () -> setMode("prg"));
        addWeighted(tabs, tabEsc, 1f, 0, 0, dp(6), 0);
        addWeighted(tabs, tabArp, 1f, 0, 0, dp(6), 0);
        addWeighted(tabs, tabPrg, 1f, 0, 0, 0, 0);
        selBlock.addView(tabs, lpMatchWrap(0, 0, 0, dp(8)));

        // #2 1-tap horizontal Root Note chips (C..B / Do..Si)
        android.widget.HorizontalScrollView rootScroll = new android.widget.HorizontalScrollView(this);
        rootScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout rootRow = new LinearLayout(this);
        rootRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 12; i++) {
            final int noteIdx = i;
            Button chip = new Button(this);
            chip.setAllCaps(false);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            chip.setMinWidth(dp(40));
            chip.setMinimumWidth(dp(40));
            chip.setMinHeight(dp(38));
            chip.setMinimumHeight(dp(38));
            chip.setPadding(dp(10), dp(6), dp(10), dp(6));
            chip.setOnClickListener(v -> {
                root = noteIdx;
                styleRootChips();
                defSel();
                defPos();
                onParamChanged();
            });
            rootChips[i] = chip;
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(5);
            rootRow.addView(chip, clp);
        }
        rootScroll.addView(rootRow);
        selBlock.addView(rootScroll, lpMatchWrap(0, 0, 0, dp(7)));

        // Row 1: Scale / Chord / Prog dropdown (long lists stay as Spinners)
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        spScale = makeSpinner();
        spChord = makeSpinner();
        spProg = makeSpinner();

        lScale = wrapLabeled("ESCALA", spScale);
        lChord = wrapLabeled("ACORDE", spChord);
        lProg = wrapLabeled("PROGRESIÓN", spProg);

        addWeighted(row1, lScale, 1f, 0, 0, 0, 0);
        addWeighted(row1, lChord, 1f, 0, 0, 0, 0);
        addWeighted(row1, lProg, 1f, 0, 0, 0, 0);
        selBlock.addView(row1, lpMatchWrap(0, 0, 0, dp(6)));

        // Row 2: Scale Exercise + #2 1-tap Reps pills (2× 3× 5× 8×)
        LinearLayout rDiat = new LinearLayout(this);
        rDiat.setOrientation(LinearLayout.HORIZONTAL);
        rDiat.setGravity(Gravity.BOTTOM);
        spEscMode = makeSpinner();
        addWeighted(rDiat, wrapLabeled("EJERCICIO", spEscMode), 1.15f, 0, 0, dp(8), 0);

        LinearLayout repBox = new LinearLayout(this);
        repBox.setOrientation(LinearLayout.VERTICAL);
        repLblTv = new TextView(this);
        repLblTv.setText("VUELTAS");
        repLblTv.setTextColor(modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_GOLD);
        repLblTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        repLblTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        repBox.addView(repLblTv, lpMatchWrap(dp(2), 0, 0, dp(3)));
        LinearLayout repRow = new LinearLayout(this);
        repRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < DIATONIC_REP_OPTIONS.length; i++) {
            final int repsVal = DIATONIC_REP_OPTIONS[i];
            Button rb = new Button(this);
            rb.setText(repsVal + "×");
            rb.setAllCaps(false);
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            rb.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            rb.setMinWidth(0);
            rb.setMinimumWidth(0);
            rb.setMinHeight(dp(42));
            rb.setMinimumHeight(dp(42));
            rb.setPadding(dp(4), dp(6), dp(4), dp(6));
            rb.setOnClickListener(v -> {
                diatonicReps = repsVal;
                styleRepChips();
                persistSession();
            });
            repChips[i] = rb;
            addWeighted(repRow, rb, 1f, 0, 0, i < 3 ? dp(4) : 0, 0);
        }
        repBox.addView(repRow, lpMatchWrap(0, 0, 0, 0));
        addWeighted(rDiat, repBox, 1f, 0, 0, 0, 0);
        rowDiatonic = rDiat;
        selBlock.addView(rowDiatonic, lpMatchWrap(0, 0, 0, dp(6)));

        // Row 3: Progression practice mode + harmonically compatible Scale2
        LinearLayout rPr = new LinearLayout(this);
        rPr.setOrientation(LinearLayout.HORIZONTAL);
        spPrType = makeSpinner();
        spScale2 = makeSpinner();
        View lPr = wrapLabeled("MODO DE PRÁCTICA", spPrType);
        lScale2 = wrapLabeled("ESCALA ARMÓNICA", spScale2);
        addWeighted(rPr, lPr, 1.15f, 0, 0, dp(8), 0);
        addWeighted(rPr, lScale2, 0.95f, 0, 0, 0, 0);
        rowPrType = rPr;
        selBlock.addView(rowPrType, lpMatchWrap(0, 0, 0, dp(6)));

        // Row 4: Clean 2-pill Range toggle (6 cuerdas | 3 cuerdas octava) — Notas/Dedos lives in quickToolsRow
        LinearLayout spanRow = new LinearLayout(this);
        spanRow.setOrientation(LinearLayout.HORIZONTAL);
        btnSpan6 = makeSmallPillToggle("6 cuerdas (completo)", () -> {
            octave3Str = false;
            styleSpanChips();
            defSel();
            onParamChanged();
        });
        btnSpan3 = makeSmallPillToggle("3 cuerdas (octava)", () -> {
            octave3Str = true;
            styleSpanChips();
            defSel();
            onParamChanged();
        });
        addWeighted(spanRow, btnSpan6, 1f, 0, 0, dp(6), 0);
        addWeighted(spanRow, btnSpan3, 1f, 0, 0, 0, 0);
        rowSpan = spanRow;
        selBlock.addView(rowSpan, lpMatchWrap(0, 0, 0, dp(4)));

        // Row 5: Arpeggio Style
        spStyle = makeSpinner();
        rowStyle = wrapLabeled("ESTILO", spStyle);
        selBlock.addView(rowStyle, lpMatchWrap(0, 0, 0, dp(4)));

        tvHint = makeHintText();
        selBlock.addView(tvHint, lpMatchWrap(dp(2), dp(2), dp(2), 0));

        // Listeners
        setSpinnerListener(spScale, posIdx -> {
            scaleIdx = activeScaleIds[posIdx];
            defSel();
            onParamChanged();
        });
        setSpinnerListener(spScale2, posIdx -> {
            scaleIdx = activeProgScaleIds[posIdx];
            defSel();
            onParamChanged();
        });
        setSpinnerListener(spChord, posIdx -> {
            chordIdx = activeChordIds[posIdx];
            onParamChanged();
        });
        setSpinnerListener(spProg, posIdx -> {
            progIdx = activeProgIds[posIdx];
            MusicTheory.ProgDef pd = MusicTheory.PROGRESSIONS[progIdx];
            scaleIdx = pd.recScale;
            populateProgScalesSpinner();
            onParamChanged();
        });
        setSpinnerListener(spPrType, idx -> {
            pracType = PR_VALUES[idx];
            updateModeUi();
            onParamChanged();
        });
        setSpinnerListener(spEscMode, idx -> {
            diatonicModeExercise = (idx == 1);
            diatonicDegreeIdx = 0;
            diatonicRepCount = 0;
            updateModeUi();
            onParamChanged();
        });
        setSpinnerListener(spStyle, posIdx -> {
            styleIdx = activeStyleIds[posIdx];
            applyStyleDefaultSub();
            defPos();
            updateModeUi();
            onParamChanged();
        });
    }

    private void buildLeftBlock() {
        leftBlock = new LinearLayout(this);
        leftBlock.setOrientation(LinearLayout.VERTICAL);

        // Fretboard Cabinet Frame
        bwContainer = new FrameLayout(this);
        bwContainer.setPadding(dp(6), dp(9), dp(6), dp(9));
        fretboardView = new FretboardView(this);
        fretboardView.setOnFretTapListener(this::onFretboardTap);
        bwContainer.addView(fretboardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftBlock.addView(bwContainer, lpMatchWrap(0, 0, 0, dp(5)));

        // ALWAYS-VISIBLE SCALE / MODE / ARPEGGIO NAME BANNER directly beneath the fretboard (tap for improv guide!)
        tvScaleBanner = new TextView(this);
        tvScaleBanner.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        tvScaleBanner.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        tvScaleBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvScaleBanner.setGravity(Gravity.CENTER);
        tvScaleBanner.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS, MarshallTheme.COL_GOLD_DARK, 9, 1));
        tvScaleBanner.setPadding(dp(10), dp(7), dp(10), dp(7));
        tvScaleBanner.setClickable(true);
        tvScaleBanner.setFocusable(true);
        tvScaleBanner.setOnClickListener(v -> openHelpDialog());
        leftBlock.addView(tvScaleBanner, lpMatchWrap(0, 0, 0, dp(3)));

        // Sleek countdown time bar right below the scale name warning before scale/mode/chord change
        changeBarTrack = new FrameLayout(this);
        changeBarTrack.setBackground(MarshallTheme.roundedBox(this, Color.parseColor("#252A35"), 0, 4, 0));
        changeBarFill = new View(this);
        changeBarNormalDrawable = MarshallTheme.roundedBox(this, MarshallTheme.MOD_ACCENT, 0, 4, 0);
        changeBarWarnDrawable = MarshallTheme.roundedBox(this, Color.parseColor("#FF5E4D"), 0, 4, 0);
        changeBarFill.setBackground(changeBarNormalDrawable);
        changeBarFill.setPivotX(0f);
        changeBarFill.setScaleX(0f);
        changeBarTrack.addView(changeBarFill, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(5)));
        changeBarTrack.setVisibility(View.GONE);
        leftBlock.addView(changeBarTrack, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(5)));
        ((LinearLayout.LayoutParams) changeBarTrack.getLayoutParams()).bottomMargin = dp(4);

        // Avoid-note harmonic warning banner (shown whenever the active chord/mode has an avoid note)
        tvAvoidBanner = new TextView(this);
        tvAvoidBanner.setTextColor(Color.parseColor("#FFD2D2"));
        tvAvoidBanner.setTypeface(null, Typeface.BOLD);
        tvAvoidBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvAvoidBanner.setGravity(Gravity.CENTER);
        tvAvoidBanner.setCompoundDrawablePadding(dp(6));
        setTintedStartIcon(tvAvoidBanner, R.drawable.ic_warning, Color.parseColor("#FF8080"), 15);
        tvAvoidBanner.setBackground(MarshallTheme.roundedBox(this, Color.parseColor("#3A1A1A"), Color.parseColor("#C94A4A"), 8, 1));
        tvAvoidBanner.setPadding(dp(10), dp(5), dp(10), dp(5));
        tvAvoidBanner.setVisibility(View.GONE);
        leftBlock.addView(tvAvoidBanner, lpMatchWrap(0, 0, 0, dp(4)));

        // #3 Anticipation banner (Siguiente: B Dórica / G7)
        tvNextHint = new TextView(this);
        tvNextHint.setTextColor(MarshallTheme.MOD_MINT);
        tvNextHint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvNextHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvNextHint.setGravity(Gravity.CENTER);
        tvNextHint.setVisibility(View.GONE);
        leftBlock.addView(tvNextHint, lpMatchWrap(dp(4), 0, dp(4), dp(3)));

        // #5 Milestone feedback toast pill (auto-hides after 2.4s)
        tvMilestoneToast = new TextView(this);
        tvMilestoneToast.setTextColor(MarshallTheme.COL_OK);
        tvMilestoneToast.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvMilestoneToast.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvMilestoneToast.setGravity(Gravity.CENTER);
        tvMilestoneToast.setBackground(MarshallTheme.roundedBox(this, Color.parseColor("#14261C"), MarshallTheme.COL_OK, 8, 1));
        tvMilestoneToast.setPadding(dp(10), dp(5), dp(10), dp(5));
        tvMilestoneToast.setVisibility(View.GONE);
        leftBlock.addView(tvMilestoneToast, lpMatchWrap(0, 0, 0, dp(4)));

        tvPosInfo = makeHintText();
        tvPosInfo.setGravity(Gravity.CENTER);
        leftBlock.addView(tvPosInfo, lpMatchWrap(dp(4), 0, dp(4), dp(4)));

        pstripFlow = new FlowLayout(this, dp(5), dp(5));
        pstripFlow.setVisibility(View.GONE);
        leftBlock.addView(pstripFlow, lpMatchWrap(0, dp(2), 0, dp(5)));

        // Current note + Skip button
        LinearLayout nowRow = new LinearLayout(this);
        nowRow.setOrientation(LinearLayout.HORIZONTAL);
        nowRow.setGravity(Gravity.CENTER_VERTICAL);

        tvNow = new TextView(this);
        tvNow.setTextColor(MarshallTheme.COL_CREAM);
        tvNow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvNow.setMinHeight(dp(48));
        tvNow.setGravity(Gravity.CENTER_VERTICAL);
        tvNow.setBackground(MarshallTheme.roundedBox(this, Color.argb(195, 22, 20, 18), MarshallTheme.COL_LINE, 10, 1));
        tvNow.setPadding(dp(12), dp(8), dp(12), dp(8));
        nowRow.addView(tvNow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnSkipWait = new Button(this);
        btnSkipWait.setText("Saltar ›");
        btnSkipWait.setAllCaps(false);
        btnSkipWait.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnSkipWait.setTypeface(null, Typeface.BOLD);
        btnSkipWait.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        btnSkipWait.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 9, 1));
        btnSkipWait.setPadding(dp(12), dp(10), dp(12), dp(10));
        btnSkipWait.setMinHeight(dp(48));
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
        btnSpeedAccept.setPadding(dp(10), dp(6), dp(10), dp(6));
        btnSpeedAccept.setMinHeight(dp(40));
        btnSpeedAccept.setOnClickListener(v -> {
            if (suggestedBpm > 0) {
                setBpm(suggestedBpm);
                consecutiveCleanRounds = 0;
                speedSuggestBar.setVisibility(View.GONE);
                tvMsg.setText("¡Vamos a " + bpm + " BPM!");
                persistSession();
            }
        });
        speedSuggestBar.addView(btnSpeedAccept);
        leftBlock.addView(speedSuggestBar, lpMatchWrap(0, dp(2), 0, dp(5)));

        // #6 Sliding 5-note window (prev, CURRENT, next +1, +2, +3) — zero clutter!
        seqWindowRow = new LinearLayout(this);
        seqWindowRow.setOrientation(LinearLayout.HORIZONTAL);
        seqWindowRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 5; i++) {
            TextView slot = new TextView(this);
            slot.setGravity(Gravity.CENTER);
            slot.setSingleLine(true);
            slot.setTextSize(TypedValue.COMPLEX_UNIT_SP, i == 1 ? 14 : 12);
            slot.setPadding(dp(6), dp(i == 1 ? 7 : 5), dp(6), dp(i == 1 ? 7 : 5));
            seqSlots[i] = slot;
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, i == 1 ? 1.35f : 1f);
            slp.setMargins(dp(3), 0, dp(3), 0);
            seqWindowRow.addView(slot, slp);
        }
        leftBlock.addView(seqWindowRow, lpMatchWrap(0, dp(2), 0, dp(5)));

        tvStat = new TextView(this);
        tvStat.setTextColor(MarshallTheme.COL_MUTED);
        tvStat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        leftBlock.addView(tvStat, lpMatchWrap(dp(4), 0, dp(4), dp(6)));
    }

    private void buildPanelBlock() {
        panelBlock = new LinearLayout(this);
        panelBlock.setOrientation(LinearLayout.VERTICAL);
        panelBlock.setBackground(MarshallTheme.createChassisPanel(this, 14));
        panelBlock.setPadding(dp(12), dp(12), dp(12), dp(12));
        panelBlock.setLayoutParams(lpMatchWrap(0, dp(2), 0, dp(10)));

        // Brushed Gold / Matte Dark BPM Card — single-line "75 BPM" matching reference mockup!
        LinearLayout plexi = new LinearLayout(this);
        plexi.setOrientation(LinearLayout.VERTICAL);
        plexi.setBackground(MarshallTheme.createPlexiGoldPanel(this, 12));
        plexi.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout bpmRow = new LinearLayout(this);
        bpmRow.setOrientation(LinearLayout.HORIZONTAL);
        bpmRow.setGravity(Gravity.CENTER_VERTICAL);

        btnBpmMinus = makeKnobButton("−", () -> {
            setBpm(bpm - 1);
            persistSession();
        });
        btnBpmPlus = makeKnobButton("+", () -> {
            setBpm(bpm + 1);
            persistSession();
        });

        LinearLayout bpmCenter = new LinearLayout(this);
        bpmCenter.setOrientation(LinearLayout.HORIZONTAL);
        bpmCenter.setGravity(Gravity.CENTER);

        tvBpmVal = new TextView(this);
        tvBpmVal.setText(String.valueOf(bpm));
        tvBpmVal.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvBpmVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        bpmCenter.addView(tvBpmVal);

        tvBpmSmall = new TextView(this);
        tvBpmSmall.setText(" BPM");
        tvBpmSmall.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvBpmSmall.setLetterSpacing(0.05f);
        tvBpmSmall.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        bpmCenter.addView(tvBpmSmall);

        // Compact live visual beat pulse lamp neatly aligned beside "75 BPM"
        pulseDot = new View(this);
        pulseDot.setBackground(MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_DARK, MarshallTheme.COL_INK));
        pulseDot.setAlpha(0.35f);
        LinearLayout.LayoutParams pulseLp = new LinearLayout.LayoutParams(dp(12), dp(12));
        pulseLp.leftMargin = dp(8);
        bpmCenter.addView(pulseDot, pulseLp);

        bpmRow.addView(btnBpmMinus, new LinearLayout.LayoutParams(dp(42), dp(42)));
        bpmRow.addView(bpmCenter, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bpmRow.addView(btnBpmPlus, new LinearLayout.LayoutParams(dp(42), dp(42)));
        plexi.addView(bpmRow, lpMatchWrap(0, 0, 0, dp(4)));

        sbBpm = makeSeekBar(180, bpm - 40, MarshallTheme.COL_INK, Color.parseColor("#6E541A"));
        sbBpm.setOnSeekBarChangeListener(simpleSeek(p -> {
            setBpm(40 + p);
            persistSession();
        }));
        plexi.addView(sbBpm, lpMatchWrap(0, dp(2), 0, 0));

        plexiPlate = plexi;
        panelBlock.addView(plexiPlate, lpMatchWrap(0, 0, 0, dp(6)));

        // Always-visible compact quick tools bar (Sonar escala + Notas/Dedos + Prev/Next position in ALL modes)
        quickToolsRow = new LinearLayout(this);
        quickToolsRow.setOrientation(LinearLayout.HORIZONTAL);
        quickToolsRow.setGravity(Gravity.CENTER_VERTICAL);

        chipGuide = makeChipButton("", guideOn, () -> {
            guideOn = !guideOn;
            updateGuideChipLabel();
            persistSession();
            if (guideOn && running) preloadAudio();
        });
        chipGuide.setMinHeight(dp(40));
        chipGuide.setMinimumHeight(dp(40));
        chipGuide.setPadding(dp(8), dp(6), dp(8), dp(6));
        chipGuide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);

        btnLabelToggle = makeSmallPillToggle(showFingers ? "Dedos" : "Notas", () -> {
            showFingers = !showFingers;
            styleQuickTools();
            persistSession();
            lastSig = "";
            if (!running) refresh();
        });

        btnPrevPos = makeSmallNavButton("◀", () -> changeKeepingState(() -> stepPos(-1)));
        btnPrevPos.setMinHeight(dp(40));
        btnPrevPos.setMinimumHeight(dp(40));
        btnPrevPos.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnNextPos = makeSmallNavButton("▶", () -> changeKeepingState(() -> stepPos(1)));
        btnNextPos.setMinHeight(dp(40));
        btnNextPos.setMinimumHeight(dp(40));
        btnNextPos.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);

        addWeighted(quickToolsRow, chipGuide, 1.35f, 0, 0, dp(6), 0);
        addWeighted(quickToolsRow, btnLabelToggle, 0.78f, 0, 0, dp(6), 0);
        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(dp(42), dp(40));
        prevLp.rightMargin = dp(4);
        quickToolsRow.addView(btnPrevPos, prevLp);
        quickToolsRow.addView(btnNextPos, new LinearLayout.LayoutParams(dp(42), dp(40)));
        panelBlock.addView(quickToolsRow, lpMatchWrap(0, 0, 0, dp(4)));

        // Collapsible "Más controles" fold so secondary audio/backing controls stay tidy
        moreToggleTv = new TextView(this);
        moreToggleTv.setText("Más controles ▾");
        moreToggleTv.setTextColor(modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED);
        moreToggleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        moreToggleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        moreToggleTv.setGravity(Gravity.CENTER);
        moreToggleTv.setPadding(0, dp(5), 0, dp(5));

        LinearLayout extraWrap = new LinearLayout(this);
        extraWrap.setOrientation(LinearLayout.VERTICAL);
        extraWrap.setVisibility(View.GONE);
        moreToggleTv.setOnClickListener(v -> {
            boolean open = extraWrap.getVisibility() == View.VISIBLE;
            extraWrap.setVisibility(open ? View.GONE : View.VISIBLE);
            moreToggleTv.setText(open ? "Más controles ▾" : "Ocultar controles ▴");
        });
        panelBlock.addView(moreToggleTv, lpMatchWrap(0, 0, 0, dp(2)));
        panelBlock.addView(extraWrap, lpMatchWrap(0, 0, 0, 0));

        // Subdivisions + Position slider (inside collapsible "Más controles")
        LinearLayout subPosRow = new LinearLayout(this);
        subPosRow.setOrientation(LinearLayout.HORIZONTAL);
        subPosRow.setGravity(Gravity.BOTTOM);

        spSub = makeSpinner();
        addWeighted(subPosRow, wrapLabeled("NOTAS / PULSO", spSub), 1f, 0, 0, dp(8), 0);

        LinearLayout posBox = new LinearLayout(this);
        posBox.setOrientation(LinearLayout.VERTICAL);
        tvPosVal = new TextView(this);
        tvPosVal.setTextColor(modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_GOLD);
        tvPosVal.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvPosVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        allFieldLabels.add(tvPosVal);
        posBox.addView(tvPosVal);
        sbPos = makeSeekBar(17, pos, MarshallTheme.MOD_ACCENT, MarshallTheme.MOD_BORDER);
        sbPos.setOnSeekBarChangeListener(simpleSeek(p -> {
            pos = p;
            onParamChanged();
        }));
        posBox.addView(sbPos, lpMatchWrap(0, dp(4), 0, 0));
        lPosWrap = posBox;
        addWeighted(subPosRow, lPosWrap, 1f, 0, 0, 0, 0);

        extraWrap.addView(subPosRow, lpMatchWrap(0, dp(4), 0, dp(8)));
        setSpinnerListener(spSub, idx -> {
            sub = idx + 1;
            persistSession();
        });

        // Headphones toggle (inside collapsible "Más controles")
        chipHp = makeChipButton("Audífonos: no", headphones, () -> {
            headphones = !headphones;
            styleChip(chipHp, headphones, "Audífonos");
            persistSession();
        });
        extraWrap.addView(chipHp, lpMatchWrap(0, 0, 0, dp(8)));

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
        bBox.addView(bRow2, lpMatchWrap(0, 0, 0, dp(6)));

        setSpinnerListener(spBackingRhythm, idx -> backingRhythm = BR_VALUES[idx]);
        setSpinnerListener(spPbr, idx -> {
            pbr = PBR_VALUES[idx];
            onParamChanged();
        });

        backingBox = bBox;
        extraWrap.addView(backingBox, lpMatchWrap(0, 0, 0, 0));

        // Heard line inside "Más controles"; concise status/error line stays visible below
        tvHeard = makeHintText();
        tvHeard.setText("Escucho: —");
        tvHeard.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        extraWrap.addView(tvHeard, lpMatchWrap(0, dp(4), 0, dp(2)));

        tvMsg = makeHintText();
        tvMsg.setText("Toca cualquier nota del mástil para escucharla.");
        tvMsg.setGravity(Gravity.CENTER);
        tvMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        panelBlock.addView(tvMsg, lpMatchWrap(dp(4), dp(4), dp(4), 0));
    }

    // ---------- Collapsible Main Menu (Secondary Options Tucked Away) ----------

    private void applyActiveTheme() {
        if (rootFrame == null) return;
        if (modernTheme) {
            rootFrame.setBackgroundColor(MarshallTheme.MOD_BG);
            headerBar.setBackgroundColor(Color.TRANSPARENT);
            powerJewel.setVisibility(View.GONE);
            titleView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            titleView.setTextColor(MarshallTheme.MOD_TEXT);
            titleView.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT);
            levelPillTv.setTextColor(MarshallTheme.MOD_INK);
            levelPillTv.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_MINT, 0, 12, 0));
            btnMenu.setTextColor(MarshallTheme.MOD_TEXT);
            btnMenu.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_DEEP, MarshallTheme.MOD_BORDER, 20, 1));
            selBlock.setBackgroundColor(Color.TRANSPARENT);
            bwContainer.setBackground(MarshallTheme.createModernCard(this, 14));
            tvScaleBanner.setTextColor(MarshallTheme.MOD_TEXT);
            tvScaleBanner.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_CARD, MarshallTheme.MOD_BORDER, 14, 1));
            panelBlock.setBackgroundColor(Color.TRANSPARENT);
            plexiPlate.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_CARD, MarshallTheme.MOD_BORDER, 14, 1));
            tvBpmVal.setTextColor(MarshallTheme.MOD_TEXT);
            tvBpmSmall.setTextColor(MarshallTheme.MOD_TEXT);
            btnBpmMinus.setBackground(MarshallTheme.createModernKnobButton(this));
            btnBpmMinus.setTextColor(MarshallTheme.MOD_TEXT);
            btnBpmPlus.setBackground(MarshallTheme.createModernKnobButton(this));
            btnBpmPlus.setTextColor(MarshallTheme.MOD_TEXT);
            sbBpm.setThumbTintList(ColorStateList.valueOf(MarshallTheme.MOD_ACCENT));
            sbBpm.setProgressTintList(ColorStateList.valueOf(MarshallTheme.MOD_ACCENT));
            sbBpm.setProgressBackgroundTintList(ColorStateList.valueOf(MarshallTheme.MOD_BORDER));
            boolean waitPrimary = (userLevel == MusicTheory.Level.BEGINNER);
            if (waitPrimary) {
                btnWait.setBackground(MarshallTheme.createModernPrimaryButton(this, 24));
                btnWait.setTextColor(MarshallTheme.MOD_INK);
                btnPrac.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_DEEP, MarshallTheme.MOD_ACCENT, 24, 1));
                btnPrac.setTextColor(MarshallTheme.MOD_ACCENT_BRIGHT);
            } else {
                btnPrac.setBackground(MarshallTheme.createModernPrimaryButton(this, 24));
                btnPrac.setTextColor(MarshallTheme.MOD_INK);
                btnWait.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_DEEP, MarshallTheme.MOD_BORDER, 24, 1));
                btnWait.setTextColor(MarshallTheme.MOD_TEXT);
            }
            btnMetro.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_DEEP, MarshallTheme.MOD_BORDER, 24, 1));
            btnMetro.setTextColor(MarshallTheme.MOD_TEXT);
        } else {
            rootFrame.setBackground(MarshallTheme.createTolexBackground(this));
            headerBar.setBackground(MarshallTheme.createNameplateHeader(this));
            powerJewel.setVisibility(View.VISIBLE);
            titleView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            titleView.setTextColor(MarshallTheme.COL_CREAM);
            titleView.setShadowLayer(2f, 0f, 1f, Color.BLACK);
            levelPillTv.setTextColor(MarshallTheme.COL_INK);
            levelPillTv.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_GOLD_BRIGHT, 0, 12, 0));
            btnMenu.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
            btnMenu.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 20, 1));
            selBlock.setBackgroundColor(Color.TRANSPARENT);
            bwContainer.setBackground(MarshallTheme.createGrilleCard(this, 12));
            tvScaleBanner.setTextColor(MarshallTheme.COL_CREAM);
            tvScaleBanner.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS, MarshallTheme.COL_GOLD_DARK, 14, 1));
            panelBlock.setBackgroundColor(Color.TRANSPARENT);
            plexiPlate.setBackground(MarshallTheme.createPlexiGoldPanel(this, 10));
            tvBpmVal.setTextColor(MarshallTheme.COL_INK);
            tvBpmSmall.setTextColor(MarshallTheme.COL_INK);
            btnBpmMinus.setBackground(MarshallTheme.createKnobButton(this));
            btnBpmMinus.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
            btnBpmPlus.setBackground(MarshallTheme.createKnobButton(this));
            btnBpmPlus.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
            sbBpm.setThumbTintList(ColorStateList.valueOf(MarshallTheme.COL_INK));
            sbBpm.setProgressTintList(ColorStateList.valueOf(MarshallTheme.COL_INK));
            sbBpm.setProgressBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#6E541A")));
            boolean waitPrimary = (userLevel == MusicTheory.Level.BEGINNER);
            if (waitPrimary) {
                btnWait.setBackground(MarshallTheme.createGoldPrimaryButton(this, 24));
                btnWait.setTextColor(MarshallTheme.COL_INK);
                btnPrac.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 24, 1));
                btnPrac.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
            } else {
                btnPrac.setBackground(MarshallTheme.createGoldPrimaryButton(this, 24));
                btnPrac.setTextColor(MarshallTheme.COL_INK);
                btnWait.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 24, 1));
                btnWait.setTextColor(MarshallTheme.COL_CREAM);
            }
            btnMetro.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 24, 1));
            btnMetro.setTextColor(MarshallTheme.COL_CREAM);
        }
        if (stickyFooter != null) {
            stickyFooter.setBackground(MarshallTheme.roundedBox(this,
                    modernTheme ? MarshallTheme.MOD_CARD : MarshallTheme.COL_CHASSIS,
                    modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD_DARK, 0, 1));
        }

        // Theme ALL field labels, spinners, countdown bar, banners, chips & secondary text
        int lblCol = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_GOLD;
        int txtCol = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;
        int mutedCol = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED;
        int deepBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int borderCol = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD_DARK;
        int popupBg = modernTheme ? MarshallTheme.MOD_CARD : MarshallTheme.COL_CHASSIS;
        int accentCol = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;

        for (TextView lv : allFieldLabels) lv.setTextColor(lblCol);
        if (repLblTv != null) repLblTv.setTextColor(lblCol);
        for (Spinner sp : allSpinners) {
            sp.setBackground(MarshallTheme.roundedBox(this, deepBg, borderCol, 8, 1));
            sp.setPopupBackgroundDrawable(MarshallTheme.roundedBox(this, popupBg,
                    modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD, 8, 1));
            View selView = sp.getSelectedView();
            if (selView instanceof TextView) {
                ((TextView) selView).setTextColor(txtCol);
            }
        }
        if (changeBarTrack != null) {
            changeBarTrack.setBackground(MarshallTheme.roundedBox(this,
                    modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE, 0, 4, 0));
            changeBarNormalDrawable = MarshallTheme.roundedBox(this, accentCol, 0, 4, 0);
            changeBarWarnDrawable = MarshallTheme.roundedBox(this, Color.parseColor("#FF5E4D"), 0, 4, 0);
            changeBarFill.setBackground(changeBarWarnActive ? changeBarWarnDrawable : changeBarNormalDrawable);
        }
        if (tvNow != null) {
            tvNow.setTextColor(txtCol);
            tvNow.setBackground(MarshallTheme.roundedBox(this,
                    modernTheme ? MarshallTheme.MOD_CARD : Color.argb(195, 22, 20, 18),
                    modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE, 10, 1));
        }
        if (btnSkipWait != null) {
            btnSkipWait.setTextColor(accentCol);
            btnSkipWait.setBackground(MarshallTheme.roundedBox(this, deepBg, accentCol, 9, 1));
        }
        if (tvNextHint != null) {
            tvNextHint.setTextColor(modernTheme ? MarshallTheme.MOD_MINT : MarshallTheme.COL_GOLD_BRIGHT);
        }
        if (tvPosInfo != null) tvPosInfo.setTextColor(mutedCol);
        if (tvHeard != null) tvHeard.setTextColor(txtCol);
        if (tvMsg != null) tvMsg.setTextColor(mutedCol);
        if (tvStat != null) tvStat.setTextColor(mutedCol);
        if (moreToggleTv != null) moreToggleTv.setTextColor(mutedCol);
        if (sbPos != null) {
            sbPos.setThumbTintList(ColorStateList.valueOf(accentCol));
            sbPos.setProgressTintList(ColorStateList.valueOf(accentCol));
            sbPos.setProgressBackgroundTintList(ColorStateList.valueOf(
                    modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE));
        }
        if (chipHp != null) styleChip(chipHp, headphones, "Audífonos");
        if (chipBase != null) styleChip(chipBase, backingOn, "Base");
        if (chipBass != null) styleChip(chipBass, bassOn, "Bajo");
        if (chipDrums != null) styleChip(chipDrums, drumsOn, "Batería");
        if (chipGuide != null) updateGuideChipLabel();

        styleRootChips();
        styleSpanChips();
        styleRepChips();
        styleQuickTools();
        if (fretboardView != null) {
            fretboardView.setModernTheme(modernTheme);
        }
        if (tabEsc != null) styleTab(tabEsc, "esc".equals(mode));
        if (tabArp != null) styleTab(tabArp, "arp".equals(mode));
        if (tabPrg != null) styleTab(tabPrg, "prg".equals(mode));
        if (btnMenu != null) {
            setTintedStartIcon(btnMenu, R.drawable.ic_menu,
                    modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_GOLD_BRIGHT, 18);
        }
        if (btnMetro != null && btnPrac != null && btnWait != null) {
            updateActionButtons();
        }
    }

    private void styleQuickTools() {
        int deepBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int strokeCol = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD_DARK;
        int textCol = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_GOLD_BRIGHT;
        if (btnLabelToggle != null) {
            btnLabelToggle.setText(showFingers ? "Dedos" : "Notas");
            btnLabelToggle.setBackground(MarshallTheme.roundedBox(this, deepBg, strokeCol, 8, 1));
            btnLabelToggle.setTextColor(textCol);
        }
        if (btnPrevPos != null) {
            btnPrevPos.setBackground(MarshallTheme.roundedBox(this, deepBg, strokeCol, 8, 1));
            btnPrevPos.setTextColor(textCol);
        }
        if (btnNextPos != null) {
            btnNextPos.setBackground(MarshallTheme.roundedBox(this, deepBg, strokeCol, 8, 1));
            btnNextPos.setTextColor(textCol);
        }
    }

    private final Runnable hideMilestoneRunnable = () -> {
        if (tvMilestoneToast != null) tvMilestoneToast.setVisibility(View.GONE);
    };

    private void showMilestoneToast(String msg) {
        if (tvMilestoneToast == null) return;
        uiHandler.removeCallbacks(hideMilestoneRunnable);
        tvMilestoneToast.setText(msg);
        tvMilestoneToast.setVisibility(View.VISIBLE);
        uiHandler.postDelayed(hideMilestoneRunnable, 2400);
    }

    /**
     * #7 Frameless themed dialog so Menú / Ayuda / Afinador blend 100% into Moderno or Marshall.
     */
    private android.app.Dialog createFramelessDialog(String title, View body) {
        android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setBackground(modernTheme
                ? MarshallTheme.createModernCard(this, 16)
                : MarshallTheme.createChassisPanel(this, 16));
        wrapper.setPadding(dp(16), dp(14), dp(16), dp(12));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_GOLD_BRIGHT);
        tvTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        wrapper.addView(tvTitle, lpMatchWrap(dp(2), 0, 0, dp(10)));

        wrapper.addView(body, lpMatchWrap(0, 0, 0, dp(8)));

        Button btnClose = new Button(this);
        btnClose.setText("Cerrar");
        btnClose.setAllCaps(false);
        btnClose.setTextColor(modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED);
        btnClose.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btnClose.setBackground(MarshallTheme.roundedBox(this,
                modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP,
                modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE, 10, 1));
        btnClose.setMinHeight(dp(44));
        btnClose.setOnClickListener(v -> d.dismiss());
        wrapper.addView(btnClose, lpMatchWrap(0, 0, 0, 0));

        d.setContentView(wrapper);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            d.getWindow().setLayout(
                    Math.round(getResources().getDisplayMetrics().widthPixels * 0.92f),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
        return d;
    }

    private void openMainMenu() {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);

        TextView appLbl = new TextView(this);
        appLbl.setText("APARIENCIA");
        appLbl.setTextColor(modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_GOLD);
        appLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        appLbl.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        appLbl.setLetterSpacing(0.06f);
        sheet.addView(appLbl, lpMatchWrap(dp(2), 0, 0, dp(6)));

        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        android.app.Dialog[] dialogHolder = new android.app.Dialog[1];

        Button btnModern = makeThemePill("Moderno", modernTheme, () -> {
            modernTheme = true;
            persistSession();
            applyActiveTheme();
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
        });
        Button btnMarshall = makeThemePill("Marshall", !modernTheme, () -> {
            modernTheme = false;
            persistSession();
            applyActiveTheme();
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
        });
        addWeighted(themeRow, btnModern, 1f, 0, 0, dp(8), 0);
        addWeighted(themeRow, btnMarshall, 1f, 0, 0, 0, 0);
        sheet.addView(themeRow, lpMatchWrap(0, 0, 0, dp(10)));

        sheet.addView(makeMenuRow(R.drawable.ic_kids_songs, "Modo Niños", "Blanco fácil", () -> {
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
            enterKidsMode();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_tuner, "Afinador de guitarra", "", () -> {
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
            openTuner();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_help, "Ayuda: ¿cuándo usar esta escala?", "", () -> {
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
            openHelpDialog();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_level, "Cambiar nivel", userLevel.title, () -> {
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
            openLevelPickerDialog();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_progress, "Progreso de hoy y racha",
                PracticeTracker.formatMMSS(tracker.getTodaySeconds()) + " · " + tracker.getStreakDays() + "d", () -> {
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
            openProgressDialog();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_zoom, "Zoom del mástil", zoomFretboard ? "Sí" : "No", () -> {
            zoomFretboard = !zoomFretboard;
            persistSession();
            fretboardView.setState(curBundle, pos, -1, -1,
                    waitMode ? waitResults : null, showFingers, spanishNames, zoomFretboard);
            fretboardView.requestLayout();
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_labels, "Etiquetas en el mástil", showFingers ? "Dedos" : "Notas", () -> {
            showFingers = !showFingers;
            styleQuickTools();
            persistSession();
            lastSig = "";
            if (!running) refresh();
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_note, "Nombres de notas", spanishNames ? "Do Re Mi" : "C D E", () -> {
            spanishNames = !spanishNames;
            populateSelectors();
            persistSession();
            lastSig = "";
            if (!running) refresh();
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
        }));
        sheet.addView(makeMenuRow(R.drawable.ic_settings, "Ajustes de sonido", "", () -> {
            if (dialogHolder[0] != null) dialogHolder[0].dismiss();
            openAmpSettingsDialog();
        }));

        dialogHolder[0] = createFramelessDialog("Menú", sheet);
        dialogHolder[0].show();
    }

    private Button makeThemePill(String label, boolean selected, Runnable onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(null, Typeface.BOLD);
        b.setMinHeight(dp(44));
        b.setPadding(dp(8), dp(10), dp(8), dp(10));
        if (selected) {
            if ("Marshall".equals(label)) {
                b.setBackground(MarshallTheme.createGoldPrimaryButton(this, 10));
            } else {
                b.setBackground(MarshallTheme.createModernPrimaryButton(this, 10));
            }
            b.setTextColor(MarshallTheme.MOD_INK);
        } else {
            b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.MOD_DEEP,
                    "Marshall".equals(label) ? MarshallTheme.COL_GOLD : MarshallTheme.MOD_BORDER, 10, 1));
            b.setTextColor("Marshall".equals(label) ? MarshallTheme.COL_GOLD_BRIGHT : MarshallTheme.MOD_TEXT);
        }
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void setTintedStartIcon(TextView tv, int resId, int color, int sizeDp) {
        android.graphics.drawable.Drawable d = ContextCompat.getDrawable(this, resId);
        if (d != null) {
            d = d.mutate();
            d.setTint(color);
            int px = dp(sizeDp);
            d.setBounds(0, 0, px, px);
            tv.setCompoundDrawables(d, null, null, null);
        }
    }

    private View makeMenuRow(int iconRes, String label, String badge, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(11), dp(8), dp(11));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(20), dp(20));
        ilp.rightMargin = dp(12);
        row.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM);
        tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!badge.isEmpty()) {
            TextView bv = new TextView(this);
            bv.setText(badge);
            bv.setTextColor(modernTheme ? MarshallTheme.MOD_MINT : MarshallTheme.COL_GOLD_BRIGHT);
            bv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            bv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            row.addView(bv);
        }
        return row;
    }

    private void openLevelPickerDialog() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        android.app.Dialog[] holder = new android.app.Dialog[1];
        int accentCol = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int deepBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int borderCol = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
        int txtCol = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;
        int mutedCol = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED;

        for (MusicTheory.Level lvl : MusicTheory.Level.values()) {
            boolean active = (lvl == userLevel);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setBackground(MarshallTheme.roundedBox(this, deepBg, active ? accentCol : borderCol, 12, active ? 2 : 1));
            item.setPadding(dp(14), dp(12), dp(14), dp(12));
            item.setClickable(true);
            item.setFocusable(true);
            item.setOnClickListener(v -> {
                applyLevelDefaults(lvl, true);
                levelPillTv.setText(userLevel.title);
                populateSelectors();
                defSel();
                defPos();
                updateModeUi();
                setBpm(bpm);
                onParamChanged();
                applyActiveTheme();
                if (holder[0] != null) holder[0].dismiss();
            });

            TextView t = new TextView(this);
            t.setText(lvl.title);
            t.setTextColor(active ? accentCol : txtCol);
            t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            item.addView(t);

            TextView d = new TextView(this);
            d.setText(lvl.desc);
            d.setTextColor(mutedCol);
            d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            item.addView(d, lpMatchWrap(0, dp(2), 0, 0));

            body.addView(item, lpMatchWrap(0, 0, 0, dp(8)));
        }

        holder[0] = createFramelessDialog("Cambiar nivel", body);
        holder[0].show();
    }

    private void openHelpDialog() {
        String title;
        StringBuilder body = new StringBuilder();
        if ("arp".equals(mode)) {
            MusicTheory.ChordDef cd = MusicTheory.CHORDS[chordIdx];
            title = "Improvisar · " + MusicTheory.noteName(root, spanishNames) + " " + cd.name;
            body.append(cd.usage).append("\n\n");
            body.append("Tip de fraseo: resalta la 3ª y la 7ª del acorde en los tiempos fuertes para que el solo 'dibuje' la armonía.");
        } else if ("prg".equals(mode)) {
            MusicTheory.ProgDef pd = MusicTheory.PROGRESSIONS[progIdx];
            title = "Improvisar · " + pd.name;
            body.append("PROGRESIÓN\n").append(pd.usage).append("\n\n");
            body.append("ESCALA: ").append(MusicTheory.SCALES[scaleIdx].name).append("\n");
            body.append(MusicTheory.SCALES[scaleIdx].usage).append("\n\n");
            body.append("NOTAS A EVITAR (!)\nEn el mástil se marcan en rojo las notas que chocan con la 3ª o 5ª del acorde actual. Úsalas de paso rápido, pero resuelve tus frases en notas del acorde.");
        } else {
            MusicTheory.ScaleDef sd = MusicTheory.SCALES[scaleIdx];
            title = "Improvisar · " + MusicTheory.noteName(root, spanishNames) + " " + sd.name;
            body.append(sd.usage).append("\n\n");
            if (diatonicModeExercise) {
                body.append("EJERCICIO MODOS IDA Y VUELTA\nRepites ").append(diatonicReps)
                        .append(" vueltas en cada grado subiendo (↑ I → II → III → ...) y regresando bajando (↓ ... → II → I), para entrenar el oído y los dedos en toda la tonalidad.");
            }
        }
        ScrollView helpScroll = new ScrollView(this);
        TextView tvHelp = new TextView(this);
        tvHelp.setText(body.toString());
        tvHelp.setTextColor(modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM);
        tvHelp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvHelp.setLineSpacing(dp(3), 1f);
        helpScroll.addView(tvHelp);
        createFramelessDialog(title, helpScroll).show();
    }

    private void openProgressDialog() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);

        int accentCol = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int deepBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int borderCol = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
        int txtCol = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;
        int mutedCol = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED;

        float today = tracker.getTodaySeconds();
        float goal = tracker.getGoalSec();
        int goalMins = Math.round(goal / 60f);
        boolean fullDone = today >= goal;
        boolean saved = today >= PracticeTracker.MIN_GOAL_SEC;

        TextView tvTime = new TextView(this);
        tvTime.setText("Hoy: " + PracticeTracker.formatMMSS(today) + " / " + goalMins + ":00");
        tvTime.setTextColor(accentCol);
        tvTime.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        card.addView(tvTime, lpMatchWrap(0, 0, 0, dp(6)));

        int streak = tracker.getStreakDays();
        String status = fullDone ? "Meta de hoy cumplida ✓"
                : (saved ? "Racha salvada ✓ (faltan " + PracticeTracker.formatMMSS(goal - today) + ")"
                : "Toca " + PracticeTracker.formatMMSS(PracticeTracker.MIN_GOAL_SEC - today) + " para salvar tu racha");
        TextView tvSt = new TextView(this);
        tvSt.setText(status + " · Racha: " + streak + (streak == 1 ? " día" : " días"));
        tvSt.setTextColor(txtCol);
        tvSt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        card.addView(tvSt, lpMatchWrap(0, 0, 0, dp(10)));

        int best = tracker.getBestBpm(currentRecordKey());
        if (best > 0) {
            TextView tvRec = new TextView(this);
            tvRec.setText("Récord limpio en este ejercicio: " + best + " BPM");
            tvRec.setTextColor(MarshallTheme.COL_OK);
            tvRec.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            tvRec.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            card.addView(tvRec, lpMatchWrap(0, 0, 0, dp(10)));
        }

        // Goal selector row
        LinearLayout goalRow = new LinearLayout(this);
        goalRow.setOrientation(LinearLayout.HORIZONTAL);
        goalRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView gl = makeHintText();
        gl.setTextColor(mutedCol);
        gl.setText("Meta diaria: ");
        goalRow.addView(gl);
        android.app.Dialog[] holder = new android.app.Dialog[1];
        for (int m : new int[]{5, 10, 15}) {
            Button gb = new Button(this);
            gb.setText(m + " min");
            gb.setAllCaps(false);
            gb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            gb.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            gb.setBackground(MarshallTheme.roundedBox(this,
                    goalMins == m ? accentCol : deepBg,
                    goalMins == m ? accentCol : borderCol, 8, 1));
            gb.setTextColor(goalMins == m ? MarshallTheme.MOD_INK : mutedCol);
            gb.setPadding(dp(10), dp(6), dp(10), dp(6));
            gb.setMinimumHeight(0);
            gb.setMinHeight(0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            gb.setOnClickListener(v -> {
                tracker.setGoalMinutes(m);
                persistSession();
                if (holder[0] != null) holder[0].dismiss();
                openProgressDialog();
            });
            goalRow.addView(gb, lp);
        }
        card.addView(goalRow, lpMatchWrap(0, 0, 0, dp(10)));

        FlowLayout days = new FlowLayout(this, dp(4), dp(4));
        for (PracticeTracker.DayInfo d : tracker.getLast14Days()) {
            TextView badge = new TextView(this);
            badge.setText(String.valueOf(d.dayOfMonth));
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            badge.setGravity(Gravity.CENTER);
            badge.setWidth(dp(25));
            badge.setHeight(dp(25));
            if (d.completed) {
                badge.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_OK, MarshallTheme.COL_OK, 5, 1));
                badge.setTextColor(MarshallTheme.COL_INK);
                badge.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            } else if (d.saved) {
                badge.setBackground(MarshallTheme.roundedBox(this, accentCol, accentCol, 5, 1));
                badge.setTextColor(MarshallTheme.COL_INK);
                badge.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            } else {
                badge.setBackground(MarshallTheme.roundedBox(this, deepBg, borderCol, 5, 1));
                badge.setTextColor(mutedCol);
            }
            days.addView(badge);
        }
        card.addView(days, lpMatchWrap(0, 0, 0, dp(10)));

        TextView legend = makeHintText();
        legend.setTextColor(mutedCol);
        legend.setText("Acento = racha salvada (2 min)  ·  Verde = meta completa");
        card.addView(legend, lpMatchWrap(0, 0, 0, dp(8)));

        Button btnReset = makeSettingsToggle("Borrar historial", () -> {
            tracker.resetAll();
            if (holder[0] != null) holder[0].dismiss();
        });
        btnReset.setBackground(MarshallTheme.roundedBox(this, deepBg, borderCol, 9, 1));
        btnReset.setTextColor(Color.parseColor("#FF8080"));
        card.addView(btnReset, lpMatchWrap(0, 0, 0, 0));

        holder[0] = createFramelessDialog("Progreso de hoy", card);
        holder[0].show();
    }

    private void openAmpSettingsDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        int accentCol = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int trackCol = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
        int deepBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int txtCol = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;

        Spinner spTm = makeSpinner();
        setSpinnerItems(spTm, new String[]{"Acústica de acero", "Eléctrica limpia", "Eléctrica saturada"},
                "el".equals(timbre) ? 1 : ("sat".equals(timbre) ? 2 : 0));
        setSpinnerListener(spTm, idx -> {
            timbre = TM_VALUES[idx];
            persistSession();
            if (running) preloadAudio();
        });
        box.addView(wrapLabeled("SONIDO DE LA GUITARRA", spTm), lpMatchWrap(0, 0, 0, dp(10)));

        TextView tvVG = makeHintText();
        tvVG.setTextColor(txtCol);
        tvVG.setText("Volumen guía: " + Math.round(volGuide * 100) + "%");
        box.addView(tvVG);
        SeekBar sbVG = makeSeekBar(100, Math.round(volGuide * 100), accentCol, trackCol);
        sbVG.setOnSeekBarChangeListener(simpleSeek(p -> {
            volGuide = p / 100f;
            tvVG.setText("Volumen guía: " + p + "%");
        }));
        box.addView(sbVG, lpMatchWrap(0, dp(2), 0, dp(10)));

        TextView tvVB = makeHintText();
        tvVB.setTextColor(txtCol);
        tvVB.setText("Volumen base: " + Math.round(volBacking * 100) + "%");
        box.addView(tvVB);
        SeekBar sbVB = makeSeekBar(100, Math.round(volBacking * 100), accentCol, trackCol);
        sbVB.setOnSeekBarChangeListener(simpleSeek(p -> {
            volBacking = p / 100f;
            tvVB.setText("Volumen base: " + p + "%");
        }));
        box.addView(sbVB, lpMatchWrap(0, dp(2), 0, dp(10)));

        TextView tvLt = makeHintText();
        tvLt.setTextColor(txtCol);
        tvLt.setText("Ajuste de retraso del micrófono: " + latMs + " ms");
        box.addView(tvLt);
        SeekBar sbLt = makeSeekBar(250, latMs, accentCol, trackCol);
        sbLt.setOnSeekBarChangeListener(simpleSeek(p -> {
            latMs = p;
            tvLt.setText("Ajuste de retraso del micrófono: " + p + " ms");
        }));
        box.addView(sbLt, lpMatchWrap(0, dp(2), 0, dp(10)));

        Button btnClk = makeSettingsToggle("Clic del metrónomo: " + (clickOn ? "sí" : "no"), () -> {});
        btnClk.setBackground(MarshallTheme.roundedBox(this, deepBg, trackCol, 9, 1));
        btnClk.setTextColor(txtCol);
        btnClk.setOnClickListener(v -> {
            clickOn = !clickOn;
            btnClk.setText("Clic del metrónomo: " + (clickOn ? "sí" : "no"));
        });
        box.addView(btnClk, lpMatchWrap(0, dp(4), 0, 0));

        createFramelessDialog("Ajustes de sonido", box).show();
    }

    // ---------- Fretboard Tap (Play Note + Move Position) ----------

    private void onFretboardTap(int stringIdx, int fret) {
        int midi = MusicTheory.OPEN[stringIdx] + fret;
        audio.start();
        audio.scheduleNote(midi, audio.getCurrentTimeSec() + 0.01, 0.9, Math.max(0.45f, volGuide * 0.85f), 0f, timbre);

        if (waitMode && running) {
            if (curBundle != null && waitIdx < curBundle.seq.size()) {
                MusicTheory.NotePos target = curBundle.seq.get(waitIdx);
                if (target.stringIdx == stringIdx && target.fret == fret) {
                    advanceWaitNote(false);
                }
            }
            return;
        }

        if ("esc".equals(mode) && diatonicModeExercise) {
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

    // ---------- Smart Conflict Resolver on "Practicar" ----------

    private void handlePracticeTap() {
        if (isLoud() && !headphones) {
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            android.app.Dialog[] holder = new android.app.Dialog[1];
            int txtCol = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;
            int mutedCol = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED;
            int deepBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
            int borderCol = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;

            TextView msg = new TextView(this);
            msg.setText("Tienes el sonido guía/base activo sin audífonos. Si usas altavoz, el micrófono captará la propia app.");
            msg.setTextColor(mutedCol);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            body.addView(msg, lpMatchWrap(0, 0, 0, dp(12)));

            Button bHp = new Button(this);
            bHp.setText("Llevo audífonos (evaluar)");
            bHp.setAllCaps(false);
            bHp.setTextColor(MarshallTheme.MOD_INK);
            bHp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            bHp.setBackground(modernTheme
                    ? MarshallTheme.createModernPrimaryButton(this, 12)
                    : MarshallTheme.createGoldPrimaryButton(this, 12));
            bHp.setMinHeight(dp(46));
            bHp.setOnClickListener(v -> {
                headphones = true;
                styleChip(chipHp, true, "Audífonos");
                persistSession();
                if (holder[0] != null) holder[0].dismiss();
                requestStart(true);
            });
            body.addView(bHp, lpMatchWrap(0, 0, 0, dp(8)));

            Button bSpk = makeSettingsToggle("Altavoz (solo guía)", () -> {
                if (holder[0] != null) holder[0].dismiss();
                startSessionInternal(true, false);
            });
            bSpk.setBackground(MarshallTheme.roundedBox(this, deepBg, borderCol, 12, 1));
            bSpk.setTextColor(txtCol);
            body.addView(bSpk, lpMatchWrap(0, 0, 0, dp(8)));

            Button bNoGuide = makeSettingsToggle("Sin guía (evaluar)", () -> {
                guideOn = false;
                if ("prg".equals(mode)) {
                    backingOn = false;
                    styleChip(chipBase, false, "Base");
                }
                updateGuideChipLabel();
                persistSession();
                if (holder[0] != null) holder[0].dismiss();
                requestStart(true);
            });
            bNoGuide.setBackground(MarshallTheme.roundedBox(this, deepBg, borderCol, 12, 1));
            bNoGuide.setTextColor(txtCol);
            body.addView(bNoGuide, lpMatchWrap(0, 0, 0, 0));

            holder[0] = createFramelessDialog("¿Cómo quieres practicar?", body);
            holder[0].show();
            return;
        }
        requestStart(true);
    }

    // ---------- "Espera mi nota" Mode ----------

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
        diatonicDegreeIdx = 0;
        diatonicRepCount = 0;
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
        tvNow.setVisibility(View.VISIBLE);
        updateActionButtons();
        showCurrentWaitNote();

        tvMsg.setText(micOK
                ? "Toca la nota resaltada a tu ritmo."
                : "Sin micrófono: usa «Saltar» o toca la nota en pantalla.");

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
        updateScaleAndAvoidBanners(curBundle, -1);

        SpannableStringBuilder nowTxt = new SpannableStringBuilder();
        appendStyled(nowTxt, MusicTheory.noteName(q.midi, spanishNames) + "  ", MarshallTheme.COL_GOLD_BRIGHT, 1.95f, true);
        nowTxt.append("cuerda ").append(String.valueOf(6 - q.stringIdx))
                .append(" · traste ").append(String.valueOf(q.fret));
        if (q.finger > 0 && curBundle.pattern != null) {
            nowTxt.append(" · dedo ").append(String.valueOf(q.finger));
        }
        tvNow.setText(nowTxt);

        if ("esc".equals(mode) && diatonicModeExercise && !diatonicModesList.isEmpty()) {
            tvStat.setText("Modo " + (diatonicDegreeIdx + 1) + "/" + diatonicModesList.size()
                    + " · vuelta " + (diatonicRepCount + 1) + "/" + diatonicReps
                    + " · nota " + (waitIdx + 1) + "/" + curBundle.seq.size());
        } else {
            tvStat.setText("Espera mi nota · paso " + (waitIdx + 1) + " de " + curBundle.seq.size());
        }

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
            if ("esc".equals(mode) && diatonicModeExercise && !diatonicModesList.isEmpty()) {
                diatonicRepCount++;
                if (diatonicRepCount >= diatonicReps) {
                    diatonicRepCount = 0;
                    diatonicDegreeIdx = (diatonicDegreeIdx + 1) % diatonicModesList.size();
                    curBundle = diatonicModesList.get(diatonicDegreeIdx);
                    if (curBundle.modeLabel != null) {
                        showMilestoneToast("¡Bien! Siguiente: " + curBundle.modeLabel);
                    }
                }
            }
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

    // ---------- Mini Native Tuner ----------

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

        int accentCol = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int deepBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int borderCol = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
        int txtCol = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;
        int mutedCol = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(4), dp(4), dp(4), dp(4));

        TextView hint = new TextView(this);
        hint.setText("Toca una cuerda al aire:  6E · 5A · 4D · 3G · 2B · 1e");
        hint.setTextColor(accentCol);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setGravity(Gravity.CENTER);
        box.addView(hint, lpMatchWrap(0, 0, 0, dp(10)));

        tunerNoteTv = new TextView(this);
        tunerNoteTv.setText("—");
        tunerNoteTv.setTextColor(accentCol);
        tunerNoteTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tunerNoteTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 52);
        tunerNoteTv.setGravity(Gravity.CENTER);
        box.addView(tunerNoteTv);

        tunerFreqTv = new TextView(this);
        tunerFreqTv.setText("Esperando sonido…");
        tunerFreqTv.setTextColor(mutedCol);
        tunerFreqTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tunerFreqTv.setGravity(Gravity.CENTER);
        box.addView(tunerFreqTv, lpMatchWrap(0, 0, 0, dp(12)));

        FrameLayout track = new FrameLayout(this);
        track.setBackground(MarshallTheme.roundedBox(this, deepBg, borderCol, 8, 1));
        View centerLine = new View(this);
        centerLine.setBackgroundColor(MarshallTheme.COL_OK);
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(dp(3), dp(22));
        cLp.gravity = Gravity.CENTER;
        track.addView(centerLine, cLp);

        tunerIndicator = new View(this);
        tunerIndicator.setBackground(MarshallTheme.roundedBox(this, accentCol, MarshallTheme.COL_INK, 7, 1));
        FrameLayout.LayoutParams iLp = new FrameLayout.LayoutParams(dp(14), dp(14));
        iLp.gravity = Gravity.CENTER;
        track.addView(tunerIndicator, iLp);
        box.addView(track, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24)));

        tunerStatusTv = new TextView(this);
        tunerStatusTv.setText(" ");
        tunerStatusTv.setTextColor(txtCol);
        tunerStatusTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tunerStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tunerStatusTv.setGravity(Gravity.CENTER);
        box.addView(tunerStatusTv, lpMatchWrap(0, dp(10), 0, dp(4)));

        LinearLayout refRow = new LinearLayout(this);
        refRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] refLabels = {"E", "A", "D", "G", "B", "e"};
        for (int i = 0; i < 6; i++) {
            final int strMidi = MusicTheory.OPEN[i];
            Button sb = new Button(this);
            sb.setText(refLabels[i]);
            sb.setAllCaps(false);
            sb.setTextColor(txtCol);
            sb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            sb.setBackground(MarshallTheme.roundedBox(this, deepBg, borderCol, 7, 1));
            sb.setPadding(0, dp(8), 0, dp(8));
            sb.setMinimumHeight(0);
            sb.setMinHeight(0);
            sb.setOnClickListener(v -> {
                audio.start();
                audio.scheduleNote(strMidi, audio.getCurrentTimeSec() + 0.01, 1.4, 0.7f, 0f, timbre);
            });
            addWeighted(refRow, sb, 1f, dp(2), 0, dp(2), 0);
        }
        box.addView(refRow, lpMatchWrap(0, dp(8), 0, 0));

        tunerDialog = createFramelessDialog("Afinador de guitarra", box);
        tunerDialog.setOnDismissListener(d -> {
            tunerActive = false;
            uiHandler.removeCallbacks(tunerRunnable);
            if (!running) pitchDetector.stop();
        });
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
        lbl.setTextColor(modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_GOLD);
        lbl.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        lbl.setLetterSpacing(0.05f);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        allFieldLabels.add(lbl);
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
        b.setPadding(dp(4), dp(11), dp(4), dp(11));
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void styleTab(Button b, boolean active) {
        b.setBackground(MarshallTheme.createUnderlineTab(this, active, modernTheme));
        if (modernTheme) {
            b.setTextColor(active ? MarshallTheme.MOD_TEXT : MarshallTheme.MOD_MUTED);
        } else {
            b.setTextColor(active ? MarshallTheme.COL_GOLD_BRIGHT : MarshallTheme.COL_CREAM);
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
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD_DARK, 8, 1));
        b.setMinHeight(dp(46));
        b.setMinimumHeight(dp(46));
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
        b.setMinHeight(dp(50));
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
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTypeface(null, Typeface.BOLD);
        b.setPadding(dp(6), dp(10), dp(6), dp(10));
        b.setMinHeight(dp(42));
        b.setMinimumHeight(dp(42));
        applyChipVisual(b, on);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void applyChipVisual(Button b, boolean on) {
        if (on) {
            int onBg = modernTheme ? MarshallTheme.MOD_MINT : MarshallTheme.COL_OK;
            b.setBackground(MarshallTheme.roundedBox(this, onBg, onBg, 9, 1));
            b.setTextColor(MarshallTheme.MOD_INK);
        } else {
            int offBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
            int offStroke = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
            int offTxt = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_MUTED;
            b.setBackground(MarshallTheme.roundedBox(this, offBg, offStroke, 9, 1));
            b.setTextColor(offTxt);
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

    private Button makeSettingsToggle(String text, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(MarshallTheme.COL_CREAM);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_LINE, 8, 1));
        b.setPadding(dp(12), dp(11), dp(12), dp(11));
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private Spinner makeSpinner() {
        Spinner s = new Spinner(this);
        s.setBackground(MarshallTheme.roundedBox(this,
                modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP,
                modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD_DARK, 8, 1));
        s.setPopupBackgroundDrawable(MarshallTheme.roundedBox(this,
                modernTheme ? MarshallTheme.MOD_CARD : MarshallTheme.COL_CHASSIS,
                modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD, 8, 1));
        s.setPadding(dp(8), dp(8), dp(8), dp(8));
        s.setMinimumHeight(dp(44));
        allSpinners.add(s);
        return s;
    }

    private void setSpinnerItems(Spinner sp, String[] items, int selectedIdx) {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                tv.setSingleLine(true);
                tv.setPadding(dp(4), dp(4), dp(4), dp(4));
                return tv;
            }

            @Override
            public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
                tv.setTextColor(modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM);
                tv.setBackgroundColor(modernTheme ? MarshallTheme.MOD_CARD : MarshallTheme.COL_CHASSIS);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                tv.setPadding(dp(14), dp(12), dp(14), dp(12));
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

    // ---------- Selector Population & Harmonic Filtering ----------

    private Button makeSmallPillToggle(String text, Runnable onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setMinHeight(dp(40));
        b.setMinimumHeight(dp(40));
        b.setPadding(dp(6), dp(6), dp(6), dp(6));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private void styleRootChips() {
        String[] labels = spanishNames ? MusicTheory.ES : MusicTheory.ABC;
        int onBg = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int offBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int offStroke = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
        int offText = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;
        for (int i = 0; i < 12; i++) {
            Button b = rootChips[i];
            if (b == null) continue;
            b.setText(labels[i]);
            boolean active = (i == root);
            b.setBackground(MarshallTheme.roundedBox(this, active ? onBg : offBg, active ? onBg : offStroke, 10, 1));
            b.setTextColor(active ? MarshallTheme.MOD_INK : offText);
        }
    }

    private void styleSpanChips() {
        if (btnSpan6 == null || btnSpan3 == null) return;
        int onBg = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int offBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int offStroke = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
        int offText = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_CREAM;

        btnSpan6.setBackground(MarshallTheme.roundedBox(this, !octave3Str ? onBg : offBg, !octave3Str ? onBg : offStroke, 9, 1));
        btnSpan6.setTextColor(!octave3Str ? MarshallTheme.MOD_INK : offText);
        btnSpan3.setBackground(MarshallTheme.roundedBox(this, octave3Str ? onBg : offBg, octave3Str ? onBg : offStroke, 9, 1));
        btnSpan3.setTextColor(octave3Str ? MarshallTheme.MOD_INK : offText);
    }

    private void styleRepChips() {
        int onBg = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int offBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP;
        int offStroke = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;
        int offText = modernTheme ? MarshallTheme.MOD_MUTED : MarshallTheme.COL_CREAM;
        for (int i = 0; i < DIATONIC_REP_OPTIONS.length; i++) {
            Button b = repChips[i];
            if (b == null) continue;
            boolean active = (DIATONIC_REP_OPTIONS[i] == diatonicReps);
            b.setBackground(MarshallTheme.roundedBox(this, active ? onBg : offBg, active ? onBg : offStroke, 8, 1));
            b.setTextColor(active ? MarshallTheme.MOD_INK : offText);
        }
    }

    private void populateSelectors() {
        levelPillTv.setText(userLevel.title);
        styleRootChips();

        activeScaleIds = MusicTheory.scalesForLevel(userLevel);
        activeChordIds = MusicTheory.chordsForLevel(userLevel);
        activeStyleIds = MusicTheory.stylesForLevel(userLevel);
        activeProgIds = MusicTheory.progsForLevel(userLevel);

        String[] scaleNames = new String[activeScaleIds.length];
        for (int i = 0; i < activeScaleIds.length; i++) {
            scaleNames[i] = MusicTheory.SCALES[activeScaleIds[i]].name;
        }
        setSpinnerItems(spScale, scaleNames, indexOfInt(activeScaleIds, scaleIdx));

        String[] chordNames = new String[activeChordIds.length];
        for (int i = 0; i < activeChordIds.length; i++) {
            chordNames[i] = MusicTheory.CHORDS[activeChordIds[i]].name;
        }
        setSpinnerItems(spChord, chordNames, indexOfInt(activeChordIds, chordIdx));

        String[] progNames = new String[activeProgIds.length];
        for (int i = 0; i < activeProgIds.length; i++) {
            progNames[i] = MusicTheory.PROGRESSIONS[activeProgIds[i]].name;
        }
        setSpinnerItems(spProg, progNames, indexOfInt(activeProgIds, progIdx));

        String[] styleNames = new String[activeStyleIds.length];
        for (int i = 0; i < activeStyleIds.length; i++) {
            styleNames[i] = MusicTheory.STYLES[activeStyleIds[i]].name;
        }
        setSpinnerItems(spStyle, styleNames, indexOfInt(activeStyleIds, styleIdx));

        styleSpanChips();
        setSpinnerItems(spEscMode, new String[]{"Escala normal", "Modos (ida y vuelta)"}, diatonicModeExercise ? 1 : 0);
        styleRepChips();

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

        populateProgScalesSpinner();
    }

    /**
     * Strictly filters the scale dropdown in Progressions to ONLY scales
     * harmonically compatible with the selected progression!
     */
    private void populateProgScalesSpinner() {
        MusicTheory.ProgDef pd = MusicTheory.PROGRESSIONS[progIdx];
        activeProgScaleIds = pd.allowedScales;
        if (!containsInt(activeProgScaleIds, scaleIdx)) {
            scaleIdx = pd.recScale;
            if (!containsInt(activeProgScaleIds, scaleIdx)) {
                scaleIdx = activeProgScaleIds[0];
            }
        }
        String[] names = new String[activeProgScaleIds.length];
        for (int i = 0; i < activeProgScaleIds.length; i++) {
            names[i] = MusicTheory.SCALES[activeProgScaleIds[i]].name;
        }
        setSpinnerItems(spScale2, names, indexOfInt(activeProgScaleIds, scaleIdx));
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
        if ("arp".equals(mode)) {
            pos = Math.max(0, Math.min(MusicTheory.FR - MusicTheory.W + 1, pos + d));
            return;
        }
        if ("prg".equals(mode)) {
            area = Math.max(1, Math.min(MusicTheory.FR - 2, area + 3 * d));
            return;
        }
        if ("esc".equals(mode) && diatonicModeExercise && !diatonicModesList.isEmpty()) {
            diatonicDegreeIdx = (diatonicDegreeIdx + d + diatonicModesList.size()) % diatonicModesList.size();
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
            if (diatonicModeExercise && iv.length >= 5) {
                diatonicModesList = MusicTheory.buildDiatonicModesCycle(scaleIdx, root, octave3Str);
                if (diatonicDegreeIdx >= diatonicModesList.size()) diatonicDegreeIdx = 0;
                return diatonicModesList.get(diatonicDegreeIdx);
            }
            diatonicModesList.clear();
            return MusicTheory.buildScaleBundle(iv, root, selS, selJ, octave3Str);
        }
        MusicTheory.StyleDef sty = MusicTheory.STYLES[styleIdx];
        return sty.lowStr >= 0
                ? MusicTheory.buildSweep(iv, sty, root, pos)
                : MusicTheory.winSeq(iv, root, pos);
    }

    private void applyStyleDefaultSub() {
        sub = MusicTheory.STYLES[styleIdx].defaultSub;
        updatingUi = true;
        spSub.setSelection(sub - 1, false);
        updatingUi = false;
    }

    private void setMode(String m) {
        mode = m;
        if ("arp".equals(m)) {
            applyStyleDefaultSub();
            defPos();
        } else if ("esc".equals(m)) {
            defSel();
        } else if ("prg".equals(m)) {
            populateProgScalesSpinner();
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
        boolean allowDiatonic = isEsc; // Always visible in Escalas for all levels!

        styleTab(tabEsc, isEsc);
        styleTab(tabArp, isArp);
        styleTab(tabPrg, isPrg);

        lScale.setVisibility(isEsc ? View.VISIBLE : View.GONE);
        lChord.setVisibility(isArp ? View.VISIBLE : View.GONE);
        lProg.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        rowDiatonic.setVisibility(allowDiatonic ? View.VISIBLE : View.GONE);
        rowPrType.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        lScale2.setVisibility(isPrgArp ? View.GONE : View.VISIBLE);
        rowSpan.setVisibility((isEsc || (isPrg && !isPrgArp)) ? View.VISIBLE : View.GONE);
        rowStyle.setVisibility((isArp || isPrgArp) ? View.VISIBLE : View.GONE);
        tvHint.setVisibility((isArp || isPrgArp) ? View.VISIBLE : View.GONE);
        lPosWrap.setVisibility(isArp ? View.VISIBLE : View.GONE);
        backingBox.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        pstripFlow.setVisibility(isPrg ? View.VISIBLE : View.GONE);
        plexiPlate.setVisibility(waitMode ? View.GONE : View.VISIBLE);

        if (isArp || isPrgArp) {
            tvHint.setText(MusicTheory.STYLES[styleIdx].desc);
        }
        updateGuideChipLabel();
        updateActionButtons();
    }

    private void updateActionButtons() {
        boolean metroActive = running && !practicing && !waitMode;
        boolean playActive = running && practicing && !waitMode;
        boolean waitActive = running && waitMode;

        btnMetro.setText("");
        setTintedStartIcon(btnMetro, R.drawable.ic_metronome,
                metroActive ? MarshallTheme.MOD_INK : (modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_GOLD_BRIGHT),
                22);
        btnMetro.setBackground(MarshallTheme.roundedBox(this,
                metroActive ? (modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT)
                        : (modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP),
                metroActive ? (modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT)
                        : (modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD),
                24, 1));

        boolean waitPrimary = (userLevel == MusicTheory.Level.BEGINNER);
        boolean playShowingStop = running && !waitMode;
        btnPrac.setText(playShowingStop ? "Stop" : "Play");
        int pracIconColor;
        if (playShowingStop) {
            // Unmistakable high-contrast Stop button in both themes and all levels
            btnPrac.setBackground(MarshallTheme.roundedBox(this, Color.parseColor("#E05353"), Color.parseColor("#FF7A7A"), 24, 1));
            btnPrac.setTextColor(Color.WHITE);
            pracIconColor = Color.WHITE;
        } else if (waitPrimary) {
            btnPrac.setBackground(MarshallTheme.roundedBox(this,
                    modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP,
                    modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD, 24, 1));
            pracIconColor = modernTheme ? MarshallTheme.MOD_ACCENT_BRIGHT : MarshallTheme.COL_GOLD_BRIGHT;
            btnPrac.setTextColor(pracIconColor);
        } else {
            btnPrac.setBackground(modernTheme
                    ? MarshallTheme.createModernPrimaryButton(this, 24)
                    : MarshallTheme.createGoldPrimaryButton(this, 24));
            pracIconColor = MarshallTheme.MOD_INK;
            btnPrac.setTextColor(pracIconColor);
        }
        setTintedStartIcon(btnPrac, playShowingStop ? R.drawable.ic_stop : R.drawable.ic_play, pracIconColor, 20);

        btnWait.setText(waitActive ? "Stop" : "Espera");
        if (waitActive) {
            btnWait.setBackground(MarshallTheme.roundedBox(this, Color.parseColor("#E05353"), Color.parseColor("#FF7A7A"), 24, 1));
            btnWait.setTextColor(Color.WHITE);
        } else if (waitPrimary) {
            btnWait.setBackground(modernTheme
                    ? MarshallTheme.createModernPrimaryButton(this, 24)
                    : MarshallTheme.createGoldPrimaryButton(this, 24));
            btnWait.setTextColor(MarshallTheme.MOD_INK);
        } else {
            btnWait.setBackground(MarshallTheme.roundedBox(this,
                    modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS_DEEP,
                    modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD, 24, 1));
            btnWait.setTextColor(modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM);
        }
        btnSkipWait.setVisibility(waitActive ? View.VISIBLE : View.GONE);
        ensureJewelDrawables();
        powerJewel.setBackground(running ? pwrOnDrawable : pwrOffDrawable);
    }

    private void onParamChanged() {
        if (running) stopEngine(true);
        speedSuggestBar.setVisibility(View.GONE);
        consecutiveCleanRounds = 0;
        lastEvaluatedRound = -1;
        diatonicDegreeIdx = 0;
        diatonicRepCount = 0;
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

    /**
     * Always updates the clear Scale/Mode/Chord banner right below the fretboard
     * and the Avoid-Note harmonic indicator when applicable.
     */
    private void updateScaleAndAvoidBanners(@Nullable MusicTheory.Bundle b, int activeCi) {
        if (b == null) return;
        String rtName = MusicTheory.noteName(b.root, spanishNames);
        if ("arp".equals(mode)) {
            MusicTheory.ChordDef cd = MusicTheory.CHORDS[chordIdx];
            tvScaleBanner.setText("Arpegio: " + rtName + " " + cd.name);
        } else if ("prg".equals(mode)) {
            String chordLabel = (activeCi >= 0 && activeCi < curProg.names.size())
                    ? curProg.names.get(activeCi)
                    : MusicTheory.noteName(root, spanishNames);
            if ("arp".equals(pracType)) {
                tvScaleBanner.setText("Arpegio sobre " + chordLabel + " · " + rtName);
            } else {
                String modeName = b.modeLabel != null ? b.modeLabel : MusicTheory.SCALES[scaleIdx].name;
                tvScaleBanner.setText("Sobre " + chordLabel + ": " + rtName + " " + modeName);
            }
        } else {
            if (diatonicModeExercise && b.modeLabel != null) {
                tvScaleBanner.setText(b.modeLabel + " (" + rtName + ")");
            } else {
                tvScaleBanner.setText("Escala: " + rtName + " " + MusicTheory.SCALES[scaleIdx].name);
            }
        }

        if (b.avoidNoteReason != null && !b.avoidNoteReason.isEmpty()) {
            tvAvoidBanner.setVisibility(View.VISIBLE);
            tvAvoidBanner.setText(b.avoidNoteReason);
        } else {
            tvAvoidBanner.setVisibility(View.GONE);
        }

        // #3 Visual anticipation for next chord / next diatonic mode
        if (tvNextHint != null) {
            String nextTxt = null;
            if ("prg".equals(mode) && activeCi >= 0 && curProg.names.size() > 1) {
                int nextCi = (activeCi + 1) % curProg.names.size();
                nextTxt = "Siguiente acorde: " + curProg.names.get(nextCi);
            } else if ("esc".equals(mode) && diatonicModeExercise && diatonicModesList.size() > 1) {
                int nextIdx = (diatonicDegreeIdx + 1) % diatonicModesList.size();
                MusicTheory.Bundle nb = diatonicModesList.get(nextIdx);
                if (nb.modeLabel != null) {
                    nextTxt = "Siguiente: " + nb.modeLabel + " (" + MusicTheory.noteName(nb.root, spanishNames) + ")";
                }
            }
            if (nextTxt != null) {
                tvNextHint.setText(nextTxt);
                tvNextHint.setVisibility(View.VISIBLE);
            } else {
                tvNextHint.setVisibility(View.GONE);
            }
        }
    }

    private void refresh() {
        curBundle = buildAll();
        updatingUi = true;
        sbPos.setProgress(Math.max(0, Math.min(17, pos)));
        updatingUi = false;
        tvPosVal.setText("TRASTE: " + pos + "–" + (pos + MusicTheory.W - 1));

        updateScaleAndAvoidBanners(curBundle, "prg".equals(mode) ? 0 : -1);

        tvPosInfo.setVisibility("arp".equals(mode) ? View.GONE : View.VISIBLE);
        if ("esc".equals(mode) && curBundle.pattern != null) {
            MusicTheory.Pattern p = curBundle.pattern;
            if (diatonicModeExercise && !diatonicModesList.isEmpty()) {
                tvPosInfo.setText("Ida y vuelta · paso " + (diatonicDegreeIdx + 1) + "/" + diatonicModesList.size()
                        + " · " + diatonicReps + " vueltas cada modo · ◀ ▶ cambia");
            } else if (p.octave3Str) {
                tvPosInfo.setText("Octava " + (6 - p.minStr) + "ª–" + (6 - p.maxStr) + "ª · trastes " + p.minF + "–" + p.maxF
                        + " · " + MusicTheory.formatScaleFormula(curIv(), root, spanishNames));
            } else {
                tvPosInfo.setText("Trastes " + p.minF + "–" + p.maxF
                        + " · " + MusicTheory.formatScaleFormula(curIv(), root, spanishNames));
            }
        } else if ("prg".equals(mode)) {
            lastCi = -2;
            drawProgStrip(-1);
            if ("modo_fijo".equals(pracType)) {
                tvPosInfo.setText("Misma figura (~traste " + area + ") · cambia tónica por acorde");
            } else if ("modo_pos".equals(pracType)) {
                tvPosInfo.setText("Varias posiciones · énfasis en la tónica del acorde");
            } else {
                tvPosInfo.setText("Zona ~traste " + area + " · toca un acorde para previsualizar");
            }
        }

        fretboardView.setState(curBundle, pos, -1, -1, null, showFingers, spanishNames, zoomFretboard);
        drawSeqStrip(-1, null);
        // Pre-warm audio buffers asynchronously so Practicar starts instantaneously
        if (guideOn) preloadAudio();

        if ("prg".equals(mode)) {
            tvNow.setVisibility(View.VISIBLE);
            tvNow.setText("Progresión de " + curProg.names.size() + " acordes · pulsa Play.");
            seqWindowRow.setVisibility(View.GONE);
        } else if (curBundle.seq.size() < 2) {
            tvNow.setVisibility(View.VISIBLE);
            tvNow.setText("Pocas notas aquí. Mueve la posición en el mástil.");
            seqWindowRow.setVisibility(View.GONE);
        } else {
            // Keep screen airy & faithful to mockup while idle; live readout appears on Play / Espera!
            tvNow.setVisibility(running ? View.VISIBLE : View.GONE);
            seqWindowRow.setVisibility(running ? View.VISIBLE : View.GONE);
        }
        tvStat.setText("");
    }

    private final List<TextView> progPills = new ArrayList<>();
    private final List<TextView> seqPills = new ArrayList<>();
    private int lastSeqBundleHash = 0;

    private void drawProgStrip(int activeCi) {
        int count = curProg.names.size();
        if (progPills.size() != count) {
            pstripFlow.removeAllViews();
            progPills.clear();
            for (int i = 0; i < count; i++) {
                final int chordIndex = i;
                TextView pill = new TextView(this);
                pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                pill.setPadding(dp(11), dp(6), dp(11), dp(6));
                pill.setOnClickListener(v -> {
                    if (!running && chordIndex < curProg.bundles.size()) {
                        curBundle = curProg.bundles.get(chordIndex);
                        fretboardView.setState(curBundle, pos, -1, -1, null, showFingers, spanishNames, zoomFretboard);
                        drawSeqStrip(-1, null);
                        drawProgStrip(chordIndex);
                        updateScaleAndAvoidBanners(curBundle, chordIndex);
                        tvNow.setText("Vista previa: " + curProg.names.get(chordIndex) + " (" + curBundle.seq.size() + " notas)");
                    }
                });
                progPills.add(pill);
                pstripFlow.addView(pill);
            }
        }
        int activeBg = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int idleBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS;
        int idleStroke = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_GOLD_DARK;
        int activeInk = MarshallTheme.MOD_INK;
        int idleText = modernTheme ? MarshallTheme.MOD_TEXT : MarshallTheme.COL_CREAM;
        for (int i = 0; i < count; i++) {
            boolean cur = i == activeCi;
            TextView pill = progPills.get(i);
            String label = curProg.names.get(i) + (pbr > 1 ? " ×" + pbr : "");
            if (!label.contentEquals(pill.getText())) pill.setText(label);
            pill.setBackground(MarshallTheme.roundedBox(this, cur ? activeBg : idleBg, cur ? activeBg : idleStroke, 8, 1));
            pill.setTextColor(cur ? activeInk : idleText);
            pill.setTypeface(Typeface.create("sans-serif", cur ? Typeface.BOLD : Typeface.NORMAL));
        }
    }

    /**
     * #6 Sliding 5-note window: [prev] [CURRENT] [next +1] [next +2] [next +3]
     * Reuses 5 fixed TextViews — zero allocations and zero clutter.
     */
    private void drawSeqStrip(int activeK, @Nullable Map<Integer, String> rm) {
        if (curBundle == null || curBundle.seq.isEmpty() || !running) {
            seqWindowRow.setVisibility(View.GONE);
            return;
        }
        seqWindowRow.setVisibility(View.VISIBLE);
        int n = curBundle.seq.size();
        int center = activeK >= 0 ? activeK : 0;

        int curBg = modernTheme ? MarshallTheme.MOD_ACCENT : MarshallTheme.COL_GOLD_BRIGHT;
        int idleBg = modernTheme ? MarshallTheme.MOD_DEEP : MarshallTheme.COL_CHASSIS;
        int idleStroke = modernTheme ? MarshallTheme.MOD_BORDER : MarshallTheme.COL_LINE;

        for (int s = 0; s < 5; s++) {
            int offset = s - 1; // -1, 0, +1, +2, +3
            TextView slot = seqSlots[s];
            int idx = center + offset;
            if (activeK < 0 && offset < 0) {
                slot.setVisibility(View.INVISIBLE);
                continue;
            }
            idx = ((idx % n) + n) % n;
            slot.setVisibility(View.VISIBLE);
            MusicTheory.NotePos q = curBundle.seq.get(idx);
            slot.setText(MusicTheory.pickArrow(q.pick) + MusicTheory.noteName(q.midi, spanishNames));

            boolean isCur = (activeK >= 0 && offset == 0);
            String res = rm != null ? rm.get(idx) : null;
            int bg = isCur ? curBg : idleBg;
            int stroke = isCur ? curBg : idleStroke;
            int textCol = isCur ? MarshallTheme.MOD_INK : (offset < 0 ? MarshallTheme.MOD_MUTED : MarshallTheme.MOD_TEXT);
            if (!isCur && res != null) {
                switch (res) {
                    case "ok": stroke = MarshallTheme.COL_OK; textCol = MarshallTheme.COL_OK; break;
                    case "early":
                    case "late": stroke = MarshallTheme.COL_WARN; textCol = MarshallTheme.COL_WARN; break;
                    case "miss": stroke = MarshallTheme.COL_ERR; textCol = MarshallTheme.COL_ERR; break;
                }
            }
            slot.setAlpha(offset < 0 ? 0.6f : 1f);
            slot.setBackground(MarshallTheme.roundedBox(this, bg, stroke, 8, isCur ? 2 : 1));
            slot.setTextColor(textCol);
            slot.setTypeface(Typeface.create("sans-serif", isCur ? Typeface.BOLD : Typeface.NORMAL));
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
        diatonicDegreeIdx = 0;
        diatonicRepCount = 0;
        diatonicNotesInMode = 0;
        speedSuggestBar.setVisibility(View.GONE);
        tvNow.setVisibility(View.VISIBLE);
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
        lastBlockStartSec = -1.0;

        audio.newSession();
        preloadAudio();

        double t0 = audio.getCurrentTimeSec() + 0.28;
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
        if (changeBarTrack != null) {
            changeBarTrack.setVisibility(View.GONE);
            changeBarFill.setScaleX(0f);
            changeBarWarnActive = false;
        }
        if (!quiet) {
            pitchDetector.stop();
            micOK = false;
            updateActionButtons();
            refresh();
        }
    }

    private void preloadAudio() {
        Set<Integer> need = new HashSet<>();
        Set<Integer> bsNeed = new HashSet<>();
        List<MusicTheory.Bundle> arr;
        if ("prg".equals(mode)) {
            arr = curProg.bundles;
        } else if ("esc".equals(mode) && diatonicModeExercise && !diatonicModesList.isEmpty()) {
            arr = diatonicModesList;
        } else {
            arr = Collections.singletonList(curBundle);
        }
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
        if (nbT < now - 0.05) {
            // Prevent cold-start double-clicks from clamping onto the same audio frame
            nbT = now + 0.02;
        }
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

        if (practicing && !"prg".equals(mode)) {
            if (nsT < now - 0.05) {
                nsT = now + 0.02;
            }
            while (nsT < now + 0.18) {
                if ("esc".equals(mode) && diatonicModeExercise && !diatonicModesList.isEmpty()) {
                    MusicTheory.Bundle b = diatonicModesList.get(diatonicDegreeIdx);
                    int n = b.seq.size();
                    if (n < 2) break;
                    int k = diatonicNotesInMode % n;
                    int repInMode = diatonicNotesInMode / n;
                    if (repInMode >= diatonicReps) {
                        diatonicNotesInMode = 0;
                        diatonicDegreeIdx = (diatonicDegreeIdx + 1) % diatonicModesList.size();
                        b = diatonicModesList.get(diatonicDegreeIdx);
                        n = b.seq.size();
                        k = 0;
                        repInMode = 0;
                    }
                    double d = 60.0 / bpm / sub;
                    MusicTheory.NotePos q = b.seq.get(k);
                    int rd = stepG / Math.max(1, n);
                    steps.add(new StepEvent(nsT, d, stepG, k, q.midi, q, b,
                            diatonicDegreeIdx * 100 + repInMode, rd, diatonicDegreeIdx));
                    if (guideOn) {
                        audio.scheduleNote(q.midi, nsT, Math.max(0.25, d * 1.3), volGuide * 0.9f, 0f, timbre);
                    }
                    stepG++;
                    diatonicNotesInMode++;
                    nsT += d;
                } else {
                    int n = curBundle.seq.size();
                    if (n < 2) break;
                    double d = 60.0 / bpm / sub;
                    int k = stepG % n;
                    MusicTheory.NotePos q = curBundle.seq.get(k);
                    int rd = stepG / n;
                    steps.add(new StepEvent(nsT, d, stepG, k, q.midi, q, curBundle, rd, rd, -1));
                    if (guideOn) {
                        audio.scheduleNote(q.midi, nsT, Math.max(0.25, d * 1.3), volGuide * 0.9f, 0f, timbre);
                    }
                    stepG++;
                    nsT += d;
                }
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
        if (p != lastP) {
            tvHeard.setText("Escucho: " + (p > 0 ? MusicTheory.noteName(p, spanishNames) : "—"));
        } else if (p > 0) {
            m = p;
        }
        lastP = p;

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
            tracker.recordBestBpm(currentRecordKey(), bpm);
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

    private String buildStatText(StepEvent cur) {
        if ("esc".equals(mode) && diatonicModeExercise && !diatonicModesList.isEmpty()) {
            int modeIdx = cur.grp / 100;
            int rep = (cur.grp % 100) + 1;
            String dir = cur.bundle.modeLabel != null && cur.bundle.modeLabel.startsWith("↓") ? "Vuelta" : "Ida";
            return dir + " · paso " + (modeIdx + 1) + "/" + diatonicModesList.size()
                    + " · repetición " + rep + "/" + diatonicReps;
        }
        if (!micOK) return "Modo guiado: sigue el pulso y memoriza la figura.";
        if (!canEvaluate()) return "Evaluación en pausa mientras suena el altavoz.";
        int n = Math.max(1, roundLen());
        int[] r = summarizeRound(cur.rd);
        StringBuilder sb = new StringBuilder();
        sb.append("Ronda ").append(cur.rd + 1).append(": ✓ ").append(r[0])
                .append(" a tiempo · ◐ ").append(r[1])
                .append(" fuera · ✗ ").append(r[2])
                .append(" (de ").append(n).append(")");
        return sb.toString();
    }

    private android.graphics.drawable.Drawable jewelRedDrawable;
    private android.graphics.drawable.Drawable jewelGoldDrawable;
    private android.graphics.drawable.Drawable jewelDarkDrawable;
    private android.graphics.drawable.Drawable pwrOnDrawable;
    private android.graphics.drawable.Drawable pwrOffDrawable;

    private void ensureJewelDrawables() {
        if (jewelRedDrawable == null) {
            jewelRedDrawable = MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_RED, MarshallTheme.COL_INK);
            jewelGoldDrawable = MarshallTheme.createJewelLamp(this, MarshallTheme.COL_GOLD_BRIGHT, MarshallTheme.COL_INK);
            jewelDarkDrawable = MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_DARK, MarshallTheme.COL_INK);
            pwrOnDrawable = MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_RED, MarshallTheme.COL_GOLD);
            pwrOffDrawable = MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_DARK, MarshallTheme.COL_GOLD);
        }
    }

    private void animateBeatPulse(boolean accent) {
        ensureJewelDrawables();
        pulseDot.setBackground(accent ? jewelRedDrawable : jewelGoldDrawable);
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
                if ((b.bar % pbr) == 0 && b.beat == 0) {
                    lastBlockStartSec = b.t;
                }
                if (b.ci != lastCi) {
                    lastCi = b.ci;
                    if (lastBlockStartSec < 0) lastBlockStartSec = b.t;
                    drawProgStrip(b.ci);
                    if (!practicing && b.ci < curProg.bundles.size()) {
                        updateScaleAndAvoidBanners(curProg.bundles.get(b.ci), b.ci);
                    }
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

        if (!practicing) {
            updateChangeBar(t, null);
            return;
        }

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
            if (changeBarTrack != null) changeBarTrack.setVisibility(View.GONE);
            return;
        }

        updateChangeBar(t, cur);

        checkRoundCompletion(cur.rd);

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

        // Only update banners, fretboard, and sequence strip when the active note or result actually changes!
        curBundle = cur.bundle;
        if ("esc".equals(mode) && diatonicModeExercise && cur.ci != lastDiatonicToastIdx) {
            if (lastDiatonicToastIdx >= 0 && curBundle.modeLabel != null) {
                showMilestoneToast("¡Bien! Ahora: " + curBundle.modeLabel);
            }
            lastDiatonicToastIdx = cur.ci;
        }
        updateScaleAndAvoidBanners(curBundle, "prg".equals(mode) ? cur.ci : -1);

        MusicTheory.NotePos q = cur.note;
        int nextK = (cur.k + 1) % curBundle.seq.size();
        fretboardView.setState(curBundle, pos, cur.k, nextK, rm, showFingers, spanishNames, zoomFretboard);
        drawSeqStrip(cur.k, rm);

        SpannableStringBuilder nowTxt = new SpannableStringBuilder();
        if ("prg".equals(mode) && cur.ci >= 0 && cur.ci < curProg.names.size()) {
            appendStyled(nowTxt, curProg.names.get(cur.ci) + "  ", MarshallTheme.COL_GOLD, 1.25f, true);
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
        tvStat.setText(buildStatText(cur));
    }

    private void updateChangeBar(double t, @Nullable StepEvent cur) {
        if (changeBarTrack == null || changeBarFill == null) return;
        float frac = -1f;
        double bd = 60.0 / bpm;

        if ("prg".equals(mode) && lastBlockStartSec >= 0.0) {
            double blockDurSec = Math.max(1, pbr * 4) * bd;
            frac = (float) ((t - lastBlockStartSec) / Math.max(0.1, blockDurSec));
        } else if (cur != null && practicing) {
            int n = Math.max(1, cur.bundle.seq.size());
            if ("esc".equals(mode) && diatonicModeExercise && !diatonicModesList.isEmpty()) {
                int totalSteps = n * Math.max(1, diatonicReps);
                int repInMode = cur.grp % 100;
                int doneSteps = repInMode * n + cur.k;
                double elapsedInStep = Math.max(0.0, t - cur.t);
                frac = (float) ((doneSteps + Math.min(1.0, elapsedInStep / Math.max(0.05, cur.d))) / totalSteps);
            } else {
                double elapsedInStep = Math.max(0.0, t - cur.t);
                frac = (float) ((cur.k + Math.min(1.0, elapsedInStep / Math.max(0.05, cur.d))) / n);
            }
        }

        if (frac < 0f) {
            if (changeBarTrack.getVisibility() != View.GONE) {
                changeBarTrack.setVisibility(View.GONE);
            }
            return;
        }
        if (changeBarTrack.getVisibility() != View.VISIBLE) {
            changeBarTrack.setVisibility(View.VISIBLE);
        }
        float clamped = Math.max(0f, Math.min(1f, frac));
        changeBarFill.setScaleX(clamped);

        boolean warn = clamped >= 0.72f;
        if (warn != changeBarWarnActive) {
            changeBarWarnActive = warn;
            changeBarFill.setBackground(warn ? changeBarWarnDrawable : changeBarNormalDrawable);
        }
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
}
