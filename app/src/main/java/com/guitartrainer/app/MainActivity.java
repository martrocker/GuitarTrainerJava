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
import java.util.Map;
import java.util.Set;

/**
 * 100% Native Java Android Guitar Scales and Arpeggios Trainer
 * styled after a classic Marshall JCM / Plexi amplifier.
 */
public class MainActivity extends AppCompatActivity {

    private static final int[] ARP_PATTERN = {0, 2, 3, 2, 1, 2, 3, 2};
    private static final String[] PR_VALUES = {"tono", "modo_fijo", "modo_pos", "arp"};
    private static final String[] BR_VALUES = {"str", "sus", "arp"};
    private static final int[] PBR_VALUES = {1, 2, 4};
    private static final String[] TM_VALUES = {"ac", "el", "sat"};

    // App state
    private String mode = "esc"; // "esc", "arp", "prg"
    private boolean octave3Str = false; // false = 6 cuerdas, true = octava (3 cuerdas)
    private int chordIdx = 1;
    private int styleIdx = 2;
    private int root = 9; // A
    private int scaleIdx = 5; // Minor natural
    private int pos = 4;
    private int selS = 0;
    private int selJ = 0;
    private int bpm = 80;
    private int sub = 1;
    private int latMs = 90;
    private boolean showFingers = true;
    private boolean spanishNames = false;
    private boolean running = false;
    private boolean practicing = false;

    private int progIdx = 1;
    private String pracType = "tono"; // "tono", "modo_fijo", "modo_pos", "arp"
    private int area = 7;
    private int pbr = 1;
    private String backingRhythm = "str";
    private boolean bassOn = true;
    private boolean drumsOn = false;
    private boolean guideOn = true; // Active by default so scale/arpeggio sounds on Practicar
    private boolean backingOn = true;
    private boolean headphones = false;
    private boolean clickOn = true;
    private String timbre = "ac";
    private float volGuide = 0.8f;
    private float volBacking = 0.7f;

    // Active music data
    private MusicTheory.Bundle curBundle;
    private MusicTheory.ProgBuild curProg = new MusicTheory.ProgBuild();

    // Audio, pitch, tracker
    private AudioEngine audio;
    private PitchDetector pitchDetector;
    private PracticeTracker tracker;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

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

    // Layout containers for smooth portrait/landscape switching
    private LinearLayout rootFrame;
    private LinearLayout contentHost;
    private LinearLayout selBlock;
    private LinearLayout leftBlock;
    private LinearLayout panelBlock;

    // Header views
    private TextView titleView;
    private View powerJewel;

    // Selector views
    private Button tabEsc, tabArp, tabPrg;
    private Spinner spRoot, spScale, spChord, spProg, spPrType, spScale2, spStyle, spSpan;
    private View lScale, lChord, lProg, rowPrType, lScale2, rowStyle, rowSpan;
    private TextView tvHint;

    // Left / Fretboard views
    private FretboardView fretboardView;
    private TextView tvPosInfo;
    private FlowLayout pstripFlow;
    private TextView tvNow;
    private FlowLayout seqFlow;
    private TextView tvStat;

    // Daily practice views
    private TextView tvTodayTime;
    private View barFill;
    private TextView tvStreak;
    private FlowLayout daysFlow;

    // Control panel views
    private TextView tvBpmVal;
    private View pulseDot;
    private SeekBar sbBpm;
    private Spinner spSub;
    private View lPosWrap, lPnWrap;
    private TextView tvPosVal;
    private SeekBar sbPos;
    private Button btnMetro, btnPrac;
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
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    startSessionInternal(true, granted));

    private final Runnable loopRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            tick();
            judge();
            frame();
            uiHandler.postDelayed(this, 20);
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
        defSel();
        defPos();
        updateModeUi();
        setBpm(80);
        refresh();
        updateActionButtons();
        showProgress();
        applyOrientationLayout(getResources().getConfiguration());
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyOrientationLayout(newConfig);
    }

    @Override
    protected void onPause() {
        super.onPause();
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
        if (!running) {
            pitchDetector.stop();
            micOK = false;
            audio.stop();
        }
    }

    @Override
    protected void onDestroy() {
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

        // Marshall Amp Nameplate Header
        LinearLayout headerBar = new LinearLayout(this);
        headerBar.setOrientation(LinearLayout.HORIZONTAL);
        headerBar.setGravity(Gravity.CENTER_VERTICAL);
        headerBar.setBackground(MarshallTheme.createNameplateHeader(this));
        headerBar.setPadding(dp(12), dp(8), dp(12), dp(8));

        titleView = new TextView(this);
        titleView.setText("GUITAR SCALES & ARPEGGIOS");
        titleView.setTextColor(MarshallTheme.COL_CREAM);
        titleView.setTypeface(Typeface.create("serif", Typeface.BOLD_ITALIC));
        titleView.setLetterSpacing(0.08f);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        titleView.setShadowLayer(4f, 0f, 1.5f, Color.BLACK);
        headerBar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView powerLbl = new TextView(this);
        powerLbl.setText("PWR ");
        powerLbl.setTextColor(MarshallTheme.COL_GOLD);
        powerLbl.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        powerLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        headerBar.addView(powerLbl);

        powerJewel = new View(this);
        powerJewel.setBackground(MarshallTheme.createJewelLamp(this, MarshallTheme.COL_JEWEL_DARK, MarshallTheme.COL_GOLD));
        headerBar.addView(powerJewel, new LinearLayout.LayoutParams(dp(14), dp(14)));

        LinearLayout.LayoutParams hdrLp = lpMatchWrap(dp(10), dp(8), dp(10), dp(4));
        rootFrame.addView(headerBar, hdrLp);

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

        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, landscape ? 14 : 17);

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
        selBlock.setPadding(dp(10), dp(10), dp(10), dp(8));
        selBlock.setLayoutParams(lpMatchWrap(0, dp(4), 0, dp(4)));

        // Tabs
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabEsc = makeTabButton("Escalas", () -> setMode("esc"));
        tabArp = makeTabButton("Arpegios y sweep", () -> setMode("arp"));
        tabPrg = makeTabButton("Progresiones", () -> setMode("prg"));
        addWeighted(tabs, tabEsc, 1f, 0, 0, dp(6), 0);
        addWeighted(tabs, tabArp, 1f, 0, 0, dp(6), 0);
        addWeighted(tabs, tabPrg, 1f, 0, 0, 0, 0);
        selBlock.addView(tabs, lpMatchWrap(0, 0, 0, dp(8)));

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

        // Row 3: Scale Span (6 cuerdas vs Octava a octava en 3 cuerdas)
        spSpan = makeSpinner();
        rowSpan = wrapLabeled("RANGO DE ESCALA", spSpan);
        selBlock.addView(rowSpan, lpMatchWrap(0, dp(4), 0, dp(4)));

        // Row 4: Arpeggio Style
        spStyle = makeSpinner();
        rowStyle = wrapLabeled("ESTILO", spStyle);
        selBlock.addView(rowStyle, lpMatchWrap(0, dp(4), 0, dp(4)));

        // Hint
        tvHint = makeHintText();
        selBlock.addView(tvHint, lpMatchWrap(dp(2), dp(2), dp(2), dp(2)));

        // Listeners
        setSpinnerListener(spRoot, idx -> {
            root = idx;
            defSel();
            defPos();
            onParamChanged();
        });
        setSpinnerListener(spScale, this::setScaleIdx);
        setSpinnerListener(spScale2, this::setScaleIdx);
        setSpinnerListener(spChord, idx -> {
            chordIdx = idx;
            onParamChanged();
        });
        setSpinnerListener(spProg, idx -> {
            progIdx = idx;
            scaleIdx = MusicTheory.PROGRESSIONS[progIdx].recScale;
            syncSpinner(spScale, scaleIdx);
            syncSpinner(spScale2, scaleIdx);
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

        // Fretboard Speaker-Cabinet Frame (Marshall Basketweave Grille + Gold Piping)
        FrameLayout bw = new FrameLayout(this);
        bw.setBackground(MarshallTheme.createGrilleCard(this, 12));
        bw.setPadding(dp(6), dp(10), dp(6), dp(10));
        fretboardView = new FretboardView(this);
        fretboardView.setOnFretTapListener((stringIdx, fret) -> changeKeepingState(() -> {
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
        }));
        bw.addView(fretboardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftBlock.addView(bw, lpMatchWrap(0, dp(6), 0, dp(6)));

        tvPosInfo = makeHintText();
        leftBlock.addView(tvPosInfo, lpMatchWrap(dp(4), 0, dp(4), dp(6)));

        pstripFlow = new FlowLayout(this, dp(5), dp(5));
        pstripFlow.setVisibility(View.GONE);
        leftBlock.addView(pstripFlow, lpMatchWrap(0, dp(2), 0, dp(6)));

        tvNow = new TextView(this);
        tvNow.setTextColor(MarshallTheme.COL_CREAM);
        tvNow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvNow.setMinHeight(dp(44));
        tvNow.setGravity(Gravity.CENTER_VERTICAL);
        tvNow.setBackground(MarshallTheme.roundedBox(this, Color.argb(185, 22, 20, 18), MarshallTheme.COL_LINE, 10, 1));
        tvNow.setPadding(dp(10), dp(6), dp(10), dp(6));
        leftBlock.addView(tvNow, lpMatchWrap(0, dp(2), 0, dp(6)));

        seqFlow = new FlowLayout(this, dp(5), dp(5));
        leftBlock.addView(seqFlow, lpMatchWrap(0, dp(2), 0, dp(6)));

        tvStat = new TextView(this);
        tvStat.setTextColor(MarshallTheme.COL_MUTED);
        tvStat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        leftBlock.addView(tvStat, lpMatchWrap(dp(4), dp(2), dp(4), dp(6)));

        // Daily practice card (Marshall chassis style)
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(MarshallTheme.createChassisPanel(this, 12));
        card.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout pt = new LinearLayout(this);
        pt.setOrientation(LinearLayout.HORIZONTAL);
        TextView tvTitleToday = new TextView(this);
        tvTitleToday.setText("PRÁCTICA DE HOY");
        tvTitleToday.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
        tvTitleToday.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        tvTitleToday.setLetterSpacing(0.06f);
        tvTitleToday.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pt.addView(tvTitleToday, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvTodayTime = new TextView(this);
        tvTodayTime.setText("0:00 / 15:00");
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

        daysFlow = new FlowLayout(this, dp(4), dp(4));
        card.addView(daysFlow, lpMatchWrap(0, 0, 0, 0));

        leftBlock.addView(card, lpMatchWrap(0, dp(2), 0, dp(6)));
    }

    private void buildPanelBlock() {
        panelBlock = new LinearLayout(this);
        panelBlock.setOrientation(LinearLayout.VERTICAL);
        panelBlock.setBackground(MarshallTheme.createChassisPanel(this, 14));
        panelBlock.setPadding(dp(12), dp(12), dp(12), dp(12));
        panelBlock.setLayoutParams(lpMatchWrap(0, dp(6), 0, dp(8)));

        // Signature Brushed Gold Marshall Plexi BPM Faceplate
        LinearLayout plexiPlate = new LinearLayout(this);
        plexiPlate.setOrientation(LinearLayout.VERTICAL);
        plexiPlate.setBackground(MarshallTheme.createPlexiGoldPanel(this, 10));
        plexiPlate.setPadding(dp(10), dp(10), dp(10), dp(8));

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
        tvBpmVal.setText("80");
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
        plexiPlate.addView(bpmRow, lpMatchWrap(0, 0, 0, dp(4)));

        // BPM SeekBar on Plexi plate
        sbBpm = makeSeekBar(180, bpm - 40, MarshallTheme.COL_INK, Color.parseColor("#6E541A"));
        sbBpm.setOnSeekBarChangeListener(simpleSeek(p -> setBpm(40 + p)));
        plexiPlate.addView(sbBpm, lpMatchWrap(0, dp(2), 0, 0));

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
        setSpinnerListener(spSub, idx -> sub = idx + 1);

        // Main Action Buttons: Metrónomo & Practicar
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        btnMetro = makeActionButton("Metrónomo", false, () -> {
            if (running && !practicing) stopEngine(false);
            else requestStart(false);
        });
        btnPrac = makeActionButton("Practicar", true, () -> {
            if (running && practicing) stopEngine(false);
            else requestStart(true);
        });
        addWeighted(actRow, btnMetro, 1f, 0, 0, dp(8), 0);
        addWeighted(actRow, btnPrac, 1f, 0, 0, 0, 0);
        panelBlock.addView(actRow, lpMatchWrap(0, 0, 0, dp(8)));

        // Always-visible Sound & Headphones Chips across ALL sections
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipGuide = makeChipButton("", guideOn, () -> {
            guideOn = !guideOn;
            updateGuideChipLabel();
            if (guideOn && running) preloadAudio();
        });
        chipHp = makeChipButton("Audífonos: no", headphones, () -> {
            headphones = !headphones;
            styleChip(chipHp, headphones, "Audífonos");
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
        tvMsg.setText("Usa audífonos para que el clic y el sonido no entren al micrófono.");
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
        tvLatVal.setText("Compensación de latencia: 90 ms");
        settingsBody.addView(tvLatVal);
        sbLat = makeSeekBar(250, 90, MarshallTheme.COL_GOLD_BRIGHT, MarshallTheme.COL_LINE);
        sbLat.setOnSeekBarChangeListener(simpleSeek(p -> {
            latMs = p;
            tvLatVal.setText("Compensación de latencia: " + p + " ms");
        }));
        settingsBody.addView(sbLat, lpMatchWrap(0, dp(2), 0, dp(8)));

        btnClick = makeSettingsToggle("Clic del metrónomo: sí", () -> {
            clickOn = !clickOn;
            btnClick.setText("Clic del metrónomo: " + (clickOn ? "sí" : "no"));
        });
        btnLabels = makeSettingsToggle("Etiquetas en el mástil: dedos", () -> {
            showFingers = !showFingers;
            btnLabels.setText("Etiquetas en el mástil: " + (showFingers ? "dedos" : "notas"));
            lastSig = "";
            if (!running) refresh();
        });
        btnNames = makeSettingsToggle("Nombres: C D E / Do Re Mi", () -> {
            spanishNames = !spanishNames;
            populateSelectors();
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
        sp.setSelection(idx, false);
        updatingUi = false;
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

        String[] scaleNames = new String[MusicTheory.SCALES.length];
        for (int i = 0; i < MusicTheory.SCALES.length; i++) {
            scaleNames[i] = MusicTheory.SCALES[i].name;
        }
        setSpinnerItems(spScale, scaleNames, scaleIdx);
        setSpinnerItems(spScale2, scaleNames, scaleIdx);

        String[] chordNames = new String[MusicTheory.CHORDS.length];
        for (int i = 0; i < MusicTheory.CHORDS.length; i++) {
            chordNames[i] = MusicTheory.CHORDS[i].name;
        }
        setSpinnerItems(spChord, chordNames, chordIdx);

        String[] progNames = new String[MusicTheory.PROGRESSIONS.length];
        for (int i = 0; i < MusicTheory.PROGRESSIONS.length; i++) {
            progNames[i] = MusicTheory.PROGRESSIONS[i].name;
        }
        setSpinnerItems(spProg, progNames, progIdx);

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
        syncSpinner(spScale, idx);
        syncSpinner(spScale2, idx);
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
        if (running && !practicing && !"prg".equals(mode)) {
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

        if (isArp || isPrgArp) {
            tvHint.setText(MusicTheory.STYLES[styleIdx].desc + " Toca el mástil para mover la zona.");
        }
        updateGuideChipLabel();
        updateActionButtons();
    }

    private void updateActionButtons() {
        btnMetro.setText(running && !practicing ? "Detener" : ("prg".equals(mode) ? "Solo base" : "Metrónomo"));
        btnPrac.setText(running && practicing ? "Detener" : "Practicar");
        powerJewel.setBackground(MarshallTheme.createJewelLamp(
                this,
                running ? MarshallTheme.COL_JEWEL_RED : MarshallTheme.COL_JEWEL_DARK,
                MarshallTheme.COL_GOLD
        ));
    }

    private void onParamChanged() {
        if (running) stopEngine(true);
        updateActionButtons();
        refresh();
    }

    private void changeKeepingState(Runnable fn) {
        int was = running ? (practicing ? 2 : 1) : 0;
        if (running) stopEngine(true);
        fn.run();
        updateActionButtons();
        refresh();
        if (was != 0) requestStart(was == 2);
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
                int loNum = 6 - p.minStr;
                int hiNum = 6 - p.maxStr;
                tvPosInfo.setText("Octava a octava (cuerdas " + loNum + "ª–" + hiNum + "ª) · tónica "
                        + MusicTheory.noteName(root, spanishNames) + " · trastes " + p.minF + "–" + p.maxF
                        + ". Toca el mástil o usa ◀ ▶ para cambiar de octava.");
            } else {
                int[] iv = curIv();
                tvPosInfo.setText("Posición desde " + MusicTheory.noteName(root + iv[p.s], spanishNames)
                        + " (grado " + (p.s + 1) + " de " + iv.length + ") · trastes " + p.minF + "–" + p.maxF
                        + ". Toca el mástil para cambiar de posición.");
            }
        } else if ("prg".equals(mode)) {
            if ("modo_fijo".equals(pracType)) {
                tvPosInfo.setText("Modos en la misma figura (traste ~" + area
                        + "): mantienes el bloque y cambia la tónica resaltada en cada acorde.");
            } else if ("modo_pos".equals(pracType)) {
                tvPosInfo.setText("Modos en varias posiciones (énfasis en la tónica): cada acorde mueve la figura para empezar en su tónica.");
            } else {
                tvPosInfo.setText("Zona de práctica: alrededor del traste " + area
                        + ". Toca el mástil para moverla (◀ ▶ la mueven 3 trastes).");
            }
            lastCi = -2;
            drawProgStrip(-1);
        }

        fretboardView.setState(curBundle, pos, -1, -1, null, showFingers, spanishNames);
        drawSeqStrip(-1, null);

        if ("prg".equals(mode)) {
            tvNow.setText("Progresión de " + curProg.names.size()
                    + " acordes. Pulsa Practicar para tocar con la base, o Solo base para escucharla.");
        } else if (curBundle.seq.size() < 2) {
            tvNow.setText("Hay muy pocas notas en esta zona. Toca otro lugar del mástil.");
        } else {
            tvNow.setText("Recorrido de " + curBundle.seq.size() + " notas, sube y baja. Pulsa Practicar.");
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
                    fretboardView.setState(curBundle, pos, -1, -1, null, showFingers, spanishNames);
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

        practicing = prac;
        running = true;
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
                    ? "Usa audífonos para que el clic y el sonido no entren al micrófono."
                    : "No pude abrir el micrófono: practicas en modo guiado, sin evaluación.");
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
                // In "modo_pos" (tonic emphasis across neck positions), begin directly on the chord's tonic (index 0)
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
            tvHeard.setText("Evaluación en pausa: con sonido activo marca «Audífonos» (si los usas) o apaga el sonido.");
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

    private String buildStatText(int rd) {
        if (!micOK) return "Modo guiado: sin micrófono no puedo evaluar si vas a tempo.";
        if (!canEvaluate()) return "Evaluación en pausa: con sonido activo marca «Audífonos» (si los usas) o apaga el sonido.";
        int n = Math.max(1, roundLen());
        int[] r = summarizeRound(rd);
        StringBuilder sb = new StringBuilder();
        sb.append("Ronda ").append(rd + 1).append(": ✓ ").append(r[0])
                .append(" a tiempo · ◐ ").append(r[1])
                .append(" fuera de tempo · ✗ ").append(r[2])
                .append(" falladas (de ").append(n).append(")");
        if (rd > 0) {
            int[] prev = summarizeRound(rd - 1);
            sb.append("\nRonda ").append(rd).append(": ✓ ").append(prev[0])
                    .append(" · ◐ ").append(prev[1])
                    .append(" · ✗ ").append(prev[2])
                    .append(" → ").append(Math.round(100f * prev[0] / n)).append("% a tiempo");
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
        fretboardView.setState(curBundle, pos, cur.k, nextK, rm, showFingers, spanishNames);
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

    // ---------- Daily Progress UI ----------

    private void showProgress() {
        float today = tracker.getTodaySeconds();
        boolean done = today >= PracticeTracker.GOAL_SEC;
        tvTodayTime.setText(PracticeTracker.formatMMSS(today) + " / 15:00");

        View parent = (View) barFill.getParent();
        parent.post(() -> {
            int fullW = parent.getWidth();
            float frac = Math.min(1f, today / PracticeTracker.GOAL_SEC);
            ViewGroup.LayoutParams lp = barFill.getLayoutParams();
            lp.width = Math.round(fullW * frac);
            barFill.setLayoutParams(lp);
            barFill.setBackground(MarshallTheme.roundedBox(this,
                    done ? MarshallTheme.COL_OK : MarshallTheme.COL_GOLD, 0, 6, 0));
        });

        int streak = tracker.getStreakDays();
        String streakPart = " · racha " + streak + (streak == 1 ? " día" : " días");
        tvStreak.setText((done
                ? "Meta de hoy cumplida ✓"
                : "Faltan " + PracticeTracker.formatMMSS(PracticeTracker.GOAL_SEC - today) + " para la meta")
                + streakPart);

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
            } else if (d.partial) {
                badge.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_GOLD, 5, 1));
                badge.setTextColor(MarshallTheme.COL_GOLD_BRIGHT);
            } else {
                badge.setBackground(MarshallTheme.roundedBox(this, MarshallTheme.COL_CHASSIS_DEEP, MarshallTheme.COL_LINE, 5, 1));
                badge.setTextColor(MarshallTheme.COL_MUTED);
            }
            daysFlow.addView(badge);
        }
    }
}
