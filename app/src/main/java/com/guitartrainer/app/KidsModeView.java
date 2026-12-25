package com.guitartrainer.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * White minimalist, kid/teen-friendly Guitarra Kids mode (100% pure Java, zero emojis, zero serif).
 * Sections:
 *  - Acordes (interactive open-chord diagrams with tap-to-strum)
 *  - Ritmo de rasgueo basico (animated arrows synced to studio woodblock metronome)
 *  - Canciones de practica (easy songs with live chord preview & change-warning bar)
 * Automatically loads Nano Banana raster illustrations (kids_hero, kids_icon_chords,
 * kids_icon_strumming, kids_icon_songs) from res/drawable-nodpi/ when present,
 * falling back cleanly to bundled vector XML icons.
 */
public final class KidsModeView extends LinearLayout {

    private static final int COL_BG = Color.parseColor("#F8FAFC");
    private static final int COL_WHITE = Color.WHITE;
    private static final int COL_BORDER = Color.parseColor("#E2E8F0");
    private static final int COL_INK = Color.parseColor("#1E293B");
    private static final int COL_MUTED = Color.parseColor("#64748B");
    private static final int COL_SKY = Color.parseColor("#38BDF8");
    private static final int COL_SKY_SOFT = Color.parseColor("#E0F2FE");
    private static final int COL_CORAL = Color.parseColor("#FB923C");
    private static final int COL_CORAL_SOFT = Color.parseColor("#FFEDD5");
    private static final int COL_MINT = Color.parseColor("#34D399");
    private static final int COL_MINT_SOFT = Color.parseColor("#D1FAE5");
    private static final int COL_AMBER = Color.parseColor("#FBBF24");

    private static final class StrumPattern {
        final String name;
        final String desc;
        final int beatsPerBar;
        final int subdiv; // 1 = quarter notes, 2 = eighth notes
        /** "D" = down, "U" = up, "-" = rest */
        final String[] steps;
        final int defaultBpm;

        StrumPattern(String name, String desc, int beatsPerBar, int subdiv, String[] steps, int defaultBpm) {
            this.name = name;
            this.desc = desc;
            this.beatsPerBar = beatsPerBar;
            this.subdiv = subdiv;
            this.steps = steps;
            this.defaultBpm = defaultBpm;
        }
    }

    private static final class SongStep {
        final int chordIdx;
        final String lyricHint;

        SongStep(int chordIdx, String lyricHint) {
            this.chordIdx = chordIdx;
            this.lyricHint = lyricHint;
        }
    }

    private static final class KidsSong {
        final String title;
        final String subtitle;
        final int beatsPerBar;
        final int defaultBpm;
        final SongStep[] bars;

        KidsSong(String title, String subtitle, int beatsPerBar, int defaultBpm, SongStep[] bars) {
            this.title = title;
            this.subtitle = subtitle;
            this.beatsPerBar = beatsPerBar;
            this.defaultBpm = defaultBpm;
            this.bars = bars;
        }
    }

    private static final KidsChordView.ChordShape[] CHORDS = {
            new KidsChordView.ChordShape("C", "Do mayor",
                    "Curva tus dedos como un arco para no tapar las cuerdas abiertas.",
                    new int[]{-1, 3, 2, 0, 1, 0}, new int[]{0, 3, 2, 0, 1, 0}),
            new KidsChordView.ChordShape("G", "Sol mayor",
                    "Usa los dedos 1, 2 y 3. Rasguea las 6 cuerdas con calma.",
                    new int[]{3, 2, 0, 0, 0, 3}, new int[]{2, 1, 0, 0, 0, 3}),
            new KidsChordView.ChordShape("D", "Re mayor",
                    "Forma un triángulo en las cuerdas finas. Empieza desde la cuerda D.",
                    new int[]{-1, -1, 0, 2, 3, 2}, new int[]{0, 0, 0, 1, 3, 2}),
            new KidsChordView.ChordShape("Em", "Mi menor",
                    "El acorde más fácil de todos: solo dos dedos juntos.",
                    new int[]{0, 2, 2, 0, 0, 0}, new int[]{0, 2, 3, 0, 0, 0}),
            new KidsChordView.ChordShape("Am", "La menor",
                    "Como el acorde de Mi pero una cuerda más abajo. Suena genial.",
                    new int[]{-1, 0, 2, 2, 1, 0}, new int[]{0, 0, 2, 3, 1, 0}),
            new KidsChordView.ChordShape("E", "Mi mayor",
                    "Alegre y potente. Rasguea las 6 cuerdas.",
                    new int[]{0, 2, 2, 1, 0, 0}, new int[]{0, 2, 3, 1, 0, 0}),
            new KidsChordView.ChordShape("A", "La mayor",
                    "Tres dedos en fila dentro del traste 2. Desde la cuerda A.",
                    new int[]{-1, 0, 2, 2, 2, 0}, new int[]{0, 0, 1, 2, 3, 0}),
            new KidsChordView.ChordShape("F", "Fa fácil",
                    "Versión sin cejilla para aprender rápido. Toca las 4 cuerdas agudas.",
                    new int[]{-1, -1, 3, 2, 1, 1}, new int[]{0, 0, 3, 2, 1, 1})
    };

    private static final StrumPattern[] STRUMS = {
            new StrumPattern("Pulso básico", "Cuatro rasgueos suaves hacia abajo en cada compás.",
                    4, 1, new String[]{"D", "D", "D", "D"}, 68),
            new StrumPattern("Pop fácil", "El ritmo más usado en canciones alegres.",
                    4, 2, new String[]{"D", "-", "D", "-", "D", "U", "D", "U"}, 74),
            new StrumPattern("Fogata", "Ideal para tocar junto a amigos y familia.",
                    4, 2, new String[]{"D", "-", "D", "U", "-", "U", "D", "U"}, 76),
            new StrumPattern("Vals alegre", "Tres tiempos suaves: uno fuerte y dos ligeros.",
                    3, 1, new String[]{"D", "D", "D"}, 78)
    };

    // Chord indices: 0=C, 1=G, 2=D, 3=Em, 4=Am, 5=E, 6=A, 7=F
    private static final KidsSong[] SONGS = {
            new KidsSong("Estrellita", "C · F fácil · G  (4/4)", 4, 70, new SongStep[]{
                    new SongStep(0, "Estrellita dónde estás"),
                    new SongStep(7, "Me pregunto"),
                    new SongStep(0, "qué serás"),
                    new SongStep(1, "En el cielo"),
                    new SongStep(0, "y en el mar"),
                    new SongStep(7, "un diamante"),
                    new SongStep(0, "de verdad"),
                    new SongStep(1, "volverás")
            }),
            new KidsSong("Martinillo", "Solo 2 acordes: C · G", 4, 80, new SongStep[]{
                    new SongStep(0, "Martinillo, Martinillo"),
                    new SongStep(0, "dónde estás"),
                    new SongStep(1, "toca la campana"),
                    new SongStep(0, "din don dan")
            }),
            new KidsSong("Oda a la Alegría", "C · G  (4/4)", 4, 78, new SongStep[]{
                    new SongStep(0, "Escucha hermano"),
                    new SongStep(1, "la canción de"),
                    new SongStep(0, "la alegría"),
                    new SongStep(1, "canta y sueña")
            }),
            new KidsSong("Cumpleaños Feliz", "C · G · F fácil  (Vals 3/4)", 3, 78, new SongStep[]{
                    new SongStep(0, "Cumpleaños feliz"),
                    new SongStep(1, "te deseamos"),
                    new SongStep(1, "a ti"),
                    new SongStep(0, "cumpleaños"),
                    new SongStep(7, "querido amigo"),
                    new SongStep(0, "que los cumplas"),
                    new SongStep(1, "feliz")
            }),
            new KidsSong("Mi Primera Pop", "C · G · Am · F fácil", 4, 76, new SongStep[]{
                    new SongStep(0, "Acorde 1: Do mayor"),
                    new SongStep(1, "Acorde 2: Sol mayor"),
                    new SongStep(4, "Acorde 3: La menor"),
                    new SongStep(7, "Acorde 4: Fa fácil")
            })
    };

    private final AudioEngine audio;
    private final Runnable onExitKidsMode;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String screen = "home"; // "home", "chords", "strum", "songs"
    private int chordIdx = 0;
    private int strumIdx = 0;
    private int strumChordIdx = 0;
    private int strumBpm = 68;
    private int songIdx = 0;
    private int songBpm = 70;
    private boolean playing = false;
    private boolean songGuitarOn = true;

    private double nextStepSec = 0;
    private int stepCounter = 0;
    private int activeStrumArrow = -1;
    private int activeSongBar = 0;
    private int activeSongBeat = 0;
    private long songBarStartMs = 0;

    private FrameLayout bodyContainer;
    private Button btnBack;
    private TextView tvHeaderTitle;

    // Live references updated during playback
    private final List<View> arrowCards = new ArrayList<>();
    private final List<TextView> songBarPills = new ArrayList<>();
    private KidsChordView songChordDiagram;
    private TextView songChordLabel, songLyricTv, songNextTv;
    private View songProgressFill;
    private GradientDrawable songBarNormalBg;
    private GradientDrawable songBarWarnBg;
    private boolean songBarWarnActive = false;
    private Button btnStrumPlay, btnSongPlay;
    private final List<View> songBeatDots = new ArrayList<>();

    private final Runnable playLoop = new Runnable() {
        @Override
        public void run() {
            if (!playing) return;
            if ("strum".equals(screen)) {
                tickStrum();
            } else if ("songs".equals(screen)) {
                tickSong();
            }
            handler.postDelayed(this, 35);
        }
    };

    public KidsModeView(Context context, AudioEngine audio, Runnable onExitKidsMode) {
        super(context);
        this.audio = audio;
        this.onExitKidsMode = onExitKidsMode;
        setOrientation(VERTICAL);
        setBackgroundColor(COL_BG);

        buildHeader();
        bodyContainer = new FrameLayout(context);
        addView(bodyContainer, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        showHome();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable cardBg(int fill, int stroke, int radiusDp, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) d.setStroke(dp(strokeDp), stroke);
        return d;
    }

    private void loadArtOrFallback(ImageView iv, String resName, int fallbackDrawable) {
        int resId = getResources().getIdentifier(resName, "drawable", getContext().getPackageName());
        if (resId != 0) {
            iv.setImageResource(resId);
        } else {
            Drawable d = ContextCompat.getDrawable(getContext(), fallbackDrawable);
            if (d != null) iv.setImageDrawable(d);
        }
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
    }

    private void buildHeader() {
        LinearLayout bar = new LinearLayout(getContext());
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(COL_WHITE);
        bar.setPadding(dp(12), dp(10), dp(14), dp(10));

        btnBack = new Button(getContext());
        btnBack.setText("Modo normal");
        btnBack.setAllCaps(false);
        btnBack.setTextColor(COL_INK);
        btnBack.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnBack.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        btnBack.setBackground(cardBg(COL_BG, COL_BORDER, 20, 1));
        btnBack.setCompoundDrawablePadding(dp(4));
        Drawable backIc = ContextCompat.getDrawable(getContext(), R.drawable.ic_kids_back);
        if (backIc != null) {
            backIc = backIc.mutate();
            backIc.setTint(COL_INK);
            int px = dp(18);
            backIc.setBounds(0, 0, px, px);
            btnBack.setCompoundDrawables(backIc, null, null, null);
        }
        btnBack.setPadding(dp(12), dp(6), dp(14), dp(6));
        btnBack.setMinHeight(dp(40));
        btnBack.setMinimumHeight(dp(40));
        btnBack.setOnClickListener(v -> {
            stopPlayback();
            if ("home".equals(screen)) {
                onExitKidsMode.run();
            } else {
                showHome();
            }
        });
        bar.addView(btnBack);

        tvHeaderTitle = new TextView(getContext());
        tvHeaderTitle.setText("GUITARRA KIDS");
        tvHeaderTitle.setTextColor(COL_INK);
        tvHeaderTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvHeaderTitle.setLetterSpacing(0.03f);
        tvHeaderTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        LayoutParams tlp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        bar.addView(tvHeaderTitle, tlp);

        View dot = new View(getContext());
        dot.setBackground(cardBg(COL_SKY, 0, 8, 0));
        bar.addView(dot, new LayoutParams(dp(10), dp(10)));

        addView(bar, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View divider = new View(getContext());
        divider.setBackgroundColor(COL_BORDER);
        addView(divider, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private void showHome() {
        stopPlayback();
        screen = "home";
        btnBack.setText("Modo normal");
        btnBack.setOnClickListener(v -> {
            stopPlayback();
            onExitKidsMode.run();
        });
        tvHeaderTitle.setText("GUITARRA KIDS");
        bodyContainer.removeAllViews();

        ScrollView scroll = new ScrollView(getContext());
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(VERTICAL);
        col.setPadding(dp(16), dp(16), dp(16), dp(24));

        // Hero Card with Nano Banana illustration
        LinearLayout hero = new LinearLayout(getContext());
        hero.setOrientation(VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setBackground(cardBg(COL_WHITE, COL_BORDER, 20, 1));
        hero.setPadding(dp(16), dp(18), dp(16), dp(18));

        ImageView heroImg = new ImageView(getContext());
        loadArtOrFallback(heroImg, "kids_hero", R.drawable.ic_kids_songs);
        hero.addView(heroImg, new LayoutParams(dp(164), dp(164)));

        TextView heroTitle = new TextView(getContext());
        heroTitle.setText("Aprende guitarra paso a paso");
        heroTitle.setTextColor(COL_INK);
        heroTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heroTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        heroTitle.setGravity(Gravity.CENTER);
        LayoutParams htlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        htlp.topMargin = dp(8);
        hero.addView(heroTitle, htlp);

        TextView heroSub = new TextView(getContext());
        heroSub.setText("Acordes fáciles, ritmos divertidos y tus primeras canciones.");
        heroSub.setTextColor(COL_MUTED);
        heroSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        heroSub.setGravity(Gravity.CENTER);
        LayoutParams hslp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hslp.topMargin = dp(4);
        hero.addView(heroSub, hslp);

        LayoutParams heroLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroLp.bottomMargin = dp(16);
        col.addView(hero, heroLp);

        col.addView(makeHomeCard(
                "Acordes",
                "Mira donde poner cada dedo y escucha como suena.",
                "kids_icon_chords",
                R.drawable.ic_kids_chords,
                COL_SKY,
                COL_SKY_SOFT,
                this::showChords
        ));
        col.addView(makeHomeCard(
                "Ritmo de rasgueo",
                "Sigue las flechas arriba y abajo con un pulso fácil.",
                "kids_icon_strumming",
                R.drawable.ic_kids_strum,
                COL_CORAL,
                COL_CORAL_SOFT,
                this::showStrum
        ));
        col.addView(makeHomeCard(
                "Canciones de práctica",
                "Toca melodías conocidas cambiando de acorde a tiempo.",
                "kids_icon_songs",
                R.drawable.ic_kids_songs,
                COL_MINT,
                COL_MINT_SOFT,
                this::showSongs
        ));

        scroll.addView(col);
        bodyContainer.addView(scroll);
    }

    private View makeHomeCard(String title, String sub, String artRes, int fallbackIc,
                              int accent, int softBg, Runnable onClick) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(cardBg(COL_WHITE, COL_BORDER, 18, 1));
        card.setPadding(dp(14), dp(14), dp(16), dp(14));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> onClick.run());

        FrameLayout iconWrap = new FrameLayout(getContext());
        iconWrap.setBackground(cardBg(softBg, 0, 14, 0));
        iconWrap.setPadding(dp(6), dp(6), dp(6), dp(6));
        ImageView iv = new ImageView(getContext());
        loadArtOrFallback(iv, artRes, fallbackIc);
        iconWrap.addView(iv, new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER));
        LayoutParams ilp = new LayoutParams(dp(70), dp(70));
        ilp.rightMargin = dp(14);
        card.addView(iconWrap, ilp);

        LinearLayout texts = new LinearLayout(getContext());
        texts.setOrientation(VERTICAL);
        TextView tvT = new TextView(getContext());
        tvT.setText(title);
        tvT.setTextColor(COL_INK);
        tvT.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        texts.addView(tvT);

        TextView tvS = new TextView(getContext());
        tvS.setText(sub);
        tvS.setTextColor(COL_MUTED);
        tvS.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LayoutParams slp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(2);
        texts.addView(tvS, slp);
        card.addView(texts, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View pill = new View(getContext());
        pill.setBackground(cardBg(accent, 0, 4, 0));
        card.addView(pill, new LayoutParams(dp(6), dp(36)));

        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    // ---------- Section 1: Acordes ----------

    private void showChords() {
        stopPlayback();
        screen = "chords";
        btnBack.setText("Inicio");
        tvHeaderTitle.setText("ACORDES FÁCILES");
        bodyContainer.removeAllViews();

        ScrollView scroll = new ScrollView(getContext());
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(24));

        // Horizontal chord chips
        HorizontalScrollView hs = new HorizontalScrollView(getContext());
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(getContext());
        chipRow.setOrientation(HORIZONTAL);
        final Button[] buttons = new Button[CHORDS.length];
        for (int i = 0; i < CHORDS.length; i++) {
            final int idx = i;
            Button b = new Button(getContext());
            b.setText(CHORDS[i].symbol);
            b.setAllCaps(false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            b.setMinWidth(dp(50));
            b.setMinimumWidth(dp(50));
            b.setMinHeight(dp(44));
            b.setMinimumHeight(dp(44));
            b.setPadding(dp(14), dp(6), dp(14), dp(6));
            buttons[i] = b;
            LayoutParams blp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.rightMargin = dp(8);
            chipRow.addView(b, blp);
        }
        hs.addView(chipRow);
        LayoutParams hslp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hslp.bottomMargin = dp(14);
        col.addView(hs, hslp);

        TextView tvName = new TextView(getContext());
        tvName.setTextColor(COL_INK);
        tvName.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        tvName.setGravity(Gravity.CENTER);
        col.addView(tvName);

        // Prev / Chord Diagram / Next
        LinearLayout diagRow = new LinearLayout(getContext());
        diagRow.setOrientation(HORIZONTAL);
        diagRow.setGravity(Gravity.CENTER);
        Button btnPrevChord = makeRoundSmall("‹", () -> {});
        Button btnNextChord = makeRoundSmall("›", () -> {});
        KidsChordView diagram = new KidsChordView(getContext());
        diagRow.addView(btnPrevChord, new LayoutParams(dp(44), dp(44)));
        LayoutParams dlp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMargins(dp(10), 0, dp(10), 0);
        diagRow.addView(diagram, dlp);
        diagRow.addView(btnNextChord, new LayoutParams(dp(44), dp(44)));
        LayoutParams drwLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drwLp.topMargin = dp(10);
        drwLp.bottomMargin = dp(12);
        col.addView(diagRow, drwLp);

        // Finger color legend
        LinearLayout legend = new LinearLayout(getContext());
        legend.setOrientation(HORIZONTAL);
        legend.setGravity(Gravity.CENTER);
        String[] fNames = {"1 Índice", "2 Medio", "3 Anular", "4 Meñique"};
        int[] fCols = {COL_SKY, COL_CORAL, COL_MINT, COL_AMBER};
        for (int i = 0; i < 4; i++) {
            TextView pill = new TextView(getContext());
            pill.setText(fNames[i]);
            pill.setTextColor(Color.WHITE);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            pill.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            pill.setBackground(cardBg(fCols[i], 0, 10, 0));
            pill.setPadding(dp(8), dp(4), dp(8), dp(4));
            LayoutParams plp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.setMargins(dp(3), 0, dp(3), 0);
            legend.addView(pill, plp);
        }
        LayoutParams llp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.bottomMargin = dp(14);
        col.addView(legend, llp);

        TextView tvTip = new TextView(getContext());
        tvTip.setTextColor(COL_MUTED);
        tvTip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvTip.setGravity(Gravity.CENTER);
        tvTip.setBackground(cardBg(COL_WHITE, COL_BORDER, 14, 1));
        tvTip.setPadding(dp(14), dp(12), dp(14), dp(12));
        LayoutParams tipLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipLp.bottomMargin = dp(14);
        col.addView(tvTip, tipLp);

        Button btnStrum = makePrimaryBtn("Escuchar acorde", COL_SKY, () -> strumChord(chordIdx, 1.5, 0.85f));
        col.addView(btnStrum, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        final Runnable updateChordUi = () -> {
            KidsChordView.ChordShape cs = CHORDS[chordIdx];
            tvName.setText(cs.symbol + "  ·  " + cs.spanishName);
            tvTip.setText(cs.tip);
            diagram.setChord(cs);
            for (int i = 0; i < buttons.length; i++) {
                boolean active = (i == chordIdx);
                buttons[i].setBackground(cardBg(active ? COL_SKY : COL_WHITE, active ? COL_SKY : COL_BORDER, 16, 1));
                buttons[i].setTextColor(active ? Color.WHITE : COL_INK);
            }
        };

        for (int i = 0; i < buttons.length; i++) {
            final int idx = i;
            buttons[i].setOnClickListener(v -> {
                chordIdx = idx;
                updateChordUi.run();
                strumChord(idx, 1.4, 0.8f);
            });
        }
        btnPrevChord.setOnClickListener(v -> {
            chordIdx = (chordIdx - 1 + CHORDS.length) % CHORDS.length;
            updateChordUi.run();
            strumChord(chordIdx, 1.4, 0.8f);
        });
        btnNextChord.setOnClickListener(v -> {
            chordIdx = (chordIdx + 1) % CHORDS.length;
            updateChordUi.run();
            strumChord(chordIdx, 1.4, 0.8f);
        });
        updateChordUi.run();

        scroll.addView(col);
        bodyContainer.addView(scroll);
    }

    // ---------- Section 2: Ritmo de rasgueo basico ----------

    private void showStrum() {
        stopPlayback();
        screen = "strum";
        btnBack.setText("Inicio");
        tvHeaderTitle.setText("RITMO DE RASGUEO");
        bodyContainer.removeAllViews();

        ScrollView scroll = new ScrollView(getContext());
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(24));

        // Pattern selector chips
        HorizontalScrollView patScroll = new HorizontalScrollView(getContext());
        patScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout patRow = new LinearLayout(getContext());
        patRow.setOrientation(HORIZONTAL);
        final Button[] patBtns = new Button[STRUMS.length];
        for (int i = 0; i < STRUMS.length; i++) {
            Button b = new Button(getContext());
            b.setText(STRUMS[i].name);
            b.setAllCaps(false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            b.setPadding(dp(14), dp(6), dp(14), dp(6));
            b.setMinHeight(dp(42));
            b.setMinimumHeight(dp(42));
            patBtns[i] = b;
            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            patRow.addView(b, lp);
        }
        patScroll.addView(patRow);
        LayoutParams pslp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pslp.bottomMargin = dp(12);
        col.addView(patScroll, pslp);

        TextView tvDesc = new TextView(getContext());
        tvDesc.setTextColor(COL_MUTED);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvDesc.setGravity(Gravity.CENTER);
        LayoutParams dlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.bottomMargin = dp(14);
        col.addView(tvDesc, dlp);

        // Arrow cards container
        LinearLayout arrowRow = new LinearLayout(getContext());
        arrowRow.setOrientation(HORIZONTAL);
        arrowRow.setGravity(Gravity.CENTER);
        arrowRow.setBackground(cardBg(COL_WHITE, COL_BORDER, 18, 1));
        arrowRow.setPadding(dp(10), dp(18), dp(10), dp(18));
        LayoutParams arlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arlp.bottomMargin = dp(14);
        col.addView(arrowRow, arlp);

        // Chord choice pills for strumming
        TextView cLbl = new TextView(getContext());
        cLbl.setText("ACORDE PARA PRACTICAR");
        cLbl.setTextColor(COL_MUTED);
        cLbl.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        cLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        col.addView(cLbl);

        LinearLayout cRow = new LinearLayout(getContext());
        cRow.setOrientation(HORIZONTAL);
        final int[] quickChords = {0, 1, 2, 3, 4};
        final Button[] chordBtns = new Button[quickChords.length];
        for (int i = 0; i < quickChords.length; i++) {
            final int ci = quickChords[i];
            Button cb = new Button(getContext());
            cb.setText(CHORDS[ci].symbol);
            cb.setAllCaps(false);
            cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            cb.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            cb.setMinWidth(0);
            cb.setMinimumWidth(0);
            cb.setMinHeight(dp(42));
            cb.setMinimumHeight(dp(42));
            chordBtns[i] = cb;
            LayoutParams clp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            clp.setMargins(dp(3), dp(6), dp(3), dp(14));
            cb.setOnClickListener(v -> {
                strumChordIdx = ci;
                for (int j = 0; j < chordBtns.length; j++) {
                    boolean act = quickChords[j] == strumChordIdx;
                    chordBtns[j].setBackground(cardBg(act ? COL_CORAL : COL_WHITE, act ? COL_CORAL : COL_BORDER, 14, 1));
                    chordBtns[j].setTextColor(act ? Color.WHITE : COL_INK);
                }
                if (!playing) strumChord(ci, 0.9, 0.7f);
            });
            cRow.addView(cb, clp);
        }
        col.addView(cRow);

        // Simple tempo card
        LinearLayout tempoCard = new LinearLayout(getContext());
        tempoCard.setOrientation(VERTICAL);
        tempoCard.setBackground(cardBg(COL_WHITE, COL_BORDER, 16, 1));
        tempoCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView tvBpm = new TextView(getContext());
        tvBpm.setTextColor(COL_INK);
        tvBpm.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvBpm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvBpm.setGravity(Gravity.CENTER);
        tempoCard.addView(tvBpm);

        SeekBar sb = new SeekBar(getContext());
        sb.setMax(60); // 50..110
        sb.setProgress(strumBpm - 50);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                strumBpm = 50 + progress;
                String pace = strumBpm < 68 ? "Lento" : (strumBpm < 88 ? "Normal" : "Rápido");
                tvBpm.setText(strumBpm + " BPM  ·  " + pace);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        tempoCard.addView(sb, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LayoutParams tclp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tclp.bottomMargin = dp(16);
        col.addView(tempoCard, tclp);

        btnStrumPlay = makePrimaryBtn("Play", COL_CORAL, () -> {
            if (playing) stopPlayback();
            else startStrumPlayback();
        });
        col.addView(btnStrumPlay, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        final Runnable refreshStrumUi = () -> {
            StrumPattern sp = STRUMS[strumIdx];
            tvDesc.setText(sp.desc);
            strumBpm = sp.defaultBpm;
            sb.setProgress(strumBpm - 50);
            String pace = strumBpm < 68 ? "Lento" : (strumBpm < 88 ? "Normal" : "Rápido");
            tvBpm.setText(strumBpm + " BPM  ·  " + pace);

            for (int i = 0; i < patBtns.length; i++) {
                boolean act = i == strumIdx;
                patBtns[i].setBackground(cardBg(act ? COL_CORAL : COL_WHITE, act ? COL_CORAL : COL_BORDER, 16, 1));
                patBtns[i].setTextColor(act ? Color.WHITE : COL_INK);
            }
            for (int j = 0; j < chordBtns.length; j++) {
                boolean act = quickChords[j] == strumChordIdx;
                chordBtns[j].setBackground(cardBg(act ? COL_CORAL : COL_WHITE, act ? COL_CORAL : COL_BORDER, 14, 1));
                chordBtns[j].setTextColor(act ? Color.WHITE : COL_INK);
            }

            arrowRow.removeAllViews();
            arrowCards.clear();
            for (int i = 0; i < sp.steps.length; i++) {
                String sym = sp.steps[i];
                LinearLayout cell = new LinearLayout(getContext());
                cell.setOrientation(VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(cardBg(COL_BG, COL_BORDER, 12, 1));
                cell.setPadding(dp(4), dp(10), dp(4), dp(8));

                if ("D".equals(sym) || "U".equals(sym)) {
                    ImageView arrowIv = new ImageView(getContext());
                    arrowIv.setImageResource("D".equals(sym) ? R.drawable.ic_kids_arrow_down : R.drawable.ic_kids_arrow_up);
                    arrowIv.setColorFilter("D".equals(sym) ? COL_SKY : COL_MINT);
                    cell.addView(arrowIv, new LayoutParams(dp(24), dp(24)));
                } else {
                    TextView rest = new TextView(getContext());
                    rest.setText("-");
                    rest.setTextColor(COL_MUTED);
                    rest.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
                    rest.setGravity(Gravity.CENTER);
                    cell.addView(rest, new LayoutParams(dp(24), dp(24)));
                }

                TextView subLbl = new TextView(getContext());
                subLbl.setText(sp.subdiv == 2 ? (i % 2 == 0 ? String.valueOf(i / 2 + 1) : "y") : String.valueOf(i + 1));
                subLbl.setTextColor(COL_MUTED);
                subLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                subLbl.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                cell.addView(subLbl);

                arrowCards.add(cell);
                LayoutParams clp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                clp.setMargins(dp(2), 0, dp(2), 0);
                arrowRow.addView(cell, clp);
            }
        };

        for (int i = 0; i < patBtns.length; i++) {
            final int idx = i;
            patBtns[i].setOnClickListener(v -> {
                stopPlayback();
                strumIdx = idx;
                refreshStrumUi.run();
            });
        }
        refreshStrumUi.run();

        scroll.addView(col);
        bodyContainer.addView(scroll);
    }

    private void startStrumPlayback() {
        audio.start();
        audio.newSession();
        for (int m : CHORDS[strumChordIdx].midiVoicing) audio.preloadNote(m, "ac");
        playing = true;
        stepCounter = 0;
        activeStrumArrow = -1;
        nextStepSec = audio.getCurrentTimeSec() + 0.25;
        if (btnStrumPlay != null) btnStrumPlay.setText("Stop");
        handler.post(playLoop);
    }

    private void tickStrum() {
        StrumPattern sp = STRUMS[strumIdx];
        double now = audio.getCurrentTimeSec();
        double stepDur = 60.0 / strumBpm / sp.subdiv;

        if (nextStepSec < now - 0.05) nextStepSec = now + 0.02;
        while (nextStepSec < now + 0.16) {
            int idx = stepCounter % sp.steps.length;
            String sym = sp.steps[idx];
            if (idx % sp.subdiv == 0) {
                audio.scheduleClick(nextStepSec, idx == 0);
            }
            if ("D".equals(sym)) {
                audio.scheduleStrum(CHORDS[strumChordIdx].midiVoicing, nextStepSec, stepDur * 1.6, 0.72f, "ac");
            } else if ("U".equals(sym)) {
                int[] v = CHORDS[strumChordIdx].midiVoicing;
                int[] rev = new int[v.length];
                for (int i = 0; i < v.length; i++) rev[i] = v[v.length - 1 - i];
                audio.scheduleStrum(rev, nextStepSec, stepDur * 1.2, 0.56f, "ac");
            }
            final int showIdx = idx;
            long delayMs = Math.max(0, Math.round((nextStepSec - now) * 1000.0));
            handler.postDelayed(() -> {
                if (playing && "strum".equals(screen)) highlightArrow(showIdx);
            }, delayMs);

            stepCounter++;
            nextStepSec += stepDur;
        }
    }

    private void highlightArrow(int idx) {
        if (idx == activeStrumArrow) return;
        activeStrumArrow = idx;
        for (int i = 0; i < arrowCards.size(); i++) {
            View v = arrowCards.get(i);
            boolean active = i == idx;
            v.setBackground(cardBg(active ? COL_CORAL_SOFT : COL_BG, active ? COL_CORAL : COL_BORDER, 12, active ? 2 : 1));
            v.animate().scaleX(active ? 1.08f : 1f).scaleY(active ? 1.08f : 1f).setDuration(90).start();
        }
    }

    // ---------- Section 3: Canciones de practica ----------

    private void showSongs() {
        stopPlayback();
        screen = "songs";
        btnBack.setText("Inicio");
        btnBack.setOnClickListener(v -> {
            stopPlayback();
            showHome();
        });
        tvHeaderTitle.setText("CANCIONES DE PRÁCTICA");
        bodyContainer.removeAllViews();

        ScrollView scroll = new ScrollView(getContext());
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(VERTICAL);
        col.setPadding(dp(16), dp(14), dp(16), dp(24));

        for (int i = 0; i < SONGS.length; i++) {
            final int idx = i;
            KidsSong s = SONGS[i];
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(cardBg(COL_WHITE, COL_BORDER, 16, 1));
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> showSongPlayer(idx));

            View badge = new View(getContext());
            int[] cols = {COL_MINT, COL_SKY, COL_CORAL, COL_AMBER, COL_MINT};
            badge.setBackground(cardBg(cols[i % cols.length], 0, 12, 0));
            LayoutParams blp = new LayoutParams(dp(10), dp(42));
            blp.rightMargin = dp(14);
            card.addView(badge, blp);

            LinearLayout texts = new LinearLayout(getContext());
            texts.setOrientation(VERTICAL);
            TextView tvT = new TextView(getContext());
            tvT.setText(s.title);
            tvT.setTextColor(COL_INK);
            tvT.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            texts.addView(tvT);

            TextView tvSub = new TextView(getContext());
            tvSub.setText(s.subtitle + "  ·  " + s.defaultBpm + " BPM");
            tvSub.setTextColor(COL_MUTED);
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            texts.addView(tvSub);

            card.addView(texts, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView go = new TextView(getContext());
            go.setText("Tocar");
            go.setTextColor(Color.WHITE);
            go.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            go.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            go.setBackground(cardBg(COL_MINT, 0, 16, 0));
            go.setPadding(dp(14), dp(7), dp(14), dp(7));
            card.addView(go);

            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            col.addView(card, lp);
        }

        scroll.addView(col);
        bodyContainer.addView(scroll);
    }

    private void showSongPlayer(int idx) {
        stopPlayback();
        songIdx = idx;
        KidsSong song = SONGS[songIdx];
        songBpm = song.defaultBpm;
        activeSongBar = 0;
        activeSongBeat = 0;

        screen = "songs";
        btnBack.setText("Canciones");
        btnBack.setOnClickListener(v -> {
            stopPlayback();
            btnBack.setOnClickListener(v2 -> {
                stopPlayback();
                if ("home".equals(screen)) onExitKidsMode.run();
                else showHome();
            });
            showSongs();
        });
        tvHeaderTitle.setText(song.title.toUpperCase(java.util.Locale.ROOT));
        bodyContainer.removeAllViews();

        boolean isLandscape = getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        ScrollView scroll = new ScrollView(getContext());
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(16), dp(12), dp(16), dp(24));

        // Optional 2-column split on landscape so diagram stays fully visible beside timeline
        LinearLayout mainArea = new LinearLayout(getContext());
        mainArea.setOrientation(isLandscape ? HORIZONTAL : VERTICAL);
        mainArea.setGravity(isLandscape ? Gravity.TOP : Gravity.CENTER_HORIZONTAL);
        LinearLayout leftPane = new LinearLayout(getContext());
        leftPane.setOrientation(VERTICAL);
        leftPane.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout rightPane = new LinearLayout(getContext());
        rightPane.setOrientation(VERTICAL);
        rightPane.setGravity(Gravity.CENTER_HORIZONTAL);

        // Song chord timeline strip
        FlowLayout strip = new FlowLayout(getContext(), dp(6), dp(6));
        songBarPills.clear();
        for (int i = 0; i < song.bars.length; i++) {
            final int bi = i;
            TextView pill = new TextView(getContext());
            pill.setText(CHORDS[song.bars[i].chordIdx].symbol);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            pill.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            pill.setPadding(dp(12), dp(6), dp(12), dp(6));
            pill.setOnClickListener(v -> {
                if (!playing) {
                    activeSongBar = bi;
                    updateSongChordUi(bi);
                    strumChord(song.bars[bi].chordIdx, 1.0, 0.72f);
                }
            });
            songBarPills.add(pill);
            strip.addView(pill);
        }
        LayoutParams slp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = dp(8);
        rightPane.addView(strip, slp);

        // Sleek countdown bar before chord change
        FrameLayout track = new FrameLayout(getContext());
        track.setBackground(cardBg(Color.parseColor("#E2E8F0"), 0, 4, 0));
        songProgressFill = new View(getContext());
        songBarNormalBg = cardBg(COL_MINT, 0, 4, 0);
        songBarWarnBg = cardBg(COL_CORAL, 0, 4, 0);
        songBarWarnActive = false;
        songProgressFill.setBackground(songBarNormalBg);
        songProgressFill.setPivotX(0f);
        songProgressFill.setScaleX(0f);
        track.addView(songProgressFill, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(7)));
        LayoutParams trLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(7));
        trLp.bottomMargin = dp(8);
        rightPane.addView(track, trLp);

        songNextTv = new TextView(getContext());
        songNextTv.setTextColor(COL_MUTED);
        songNextTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        songNextTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        rightPane.addView(songNextTv);

        songChordLabel = new TextView(getContext());
        songChordLabel.setTextColor(COL_INK);
        songChordLabel.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        songChordLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        LayoutParams cllp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cllp.topMargin = dp(6);
        leftPane.addView(songChordLabel, cllp);

        songLyricTv = new TextView(getContext());
        songLyricTv.setTextColor(COL_SKY);
        songLyricTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        songLyricTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        songLyricTv.setGravity(Gravity.CENTER);
        leftPane.addView(songLyricTv);

        songChordDiagram = new KidsChordView(getContext());
        songChordDiagram.setCompact(true);
        LayoutParams dlp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(10);
        dlp.bottomMargin = dp(10);
        leftPane.addView(songChordDiagram, dlp);

        // Beat indicator dots
        LinearLayout dotRow = new LinearLayout(getContext());
        dotRow.setOrientation(HORIZONTAL);
        dotRow.setGravity(Gravity.CENTER);
        songBeatDots.clear();
        for (int b = 0; b < song.beatsPerBar; b++) {
            View d = new View(getContext());
            d.setBackground(cardBg(COL_BORDER, 0, 10, 0));
            LayoutParams blp = new LayoutParams(dp(16), dp(16));
            blp.setMargins(dp(5), 0, dp(5), 0);
            dotRow.addView(d, blp);
            songBeatDots.add(d);
        }
        LayoutParams drlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drlp.bottomMargin = dp(12);
        rightPane.addView(dotRow, drlp);

        // Guitar backing toggle pill (lets kids play solo with just woodblock or with strum guide)
        Button btnGuitarToggle = new Button(getContext());
        btnGuitarToggle.setAllCaps(false);
        btnGuitarToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btnGuitarToggle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        btnGuitarToggle.setMinHeight(dp(40));
        btnGuitarToggle.setMinimumHeight(dp(40));
        Runnable styleGuitarBtn = () -> {
            btnGuitarToggle.setText(songGuitarOn ? "Guitarra guía: sí" : "Guitarra guía: no");
            btnGuitarToggle.setBackground(cardBg(songGuitarOn ? COL_SKY_SOFT : COL_WHITE,
                    songGuitarOn ? COL_SKY : COL_BORDER, 18, 1));
            btnGuitarToggle.setTextColor(songGuitarOn ? Color.parseColor("#0369A1") : COL_MUTED);
        };
        styleGuitarBtn.run();
        btnGuitarToggle.setOnClickListener(v -> {
            songGuitarOn = !songGuitarOn;
            styleGuitarBtn.run();
        });
        LayoutParams gtlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gtlp.bottomMargin = dp(10);
        rightPane.addView(btnGuitarToggle, gtlp);

        // Tempo row
        LinearLayout tempoRow = new LinearLayout(getContext());
        tempoRow.setOrientation(HORIZONTAL);
        tempoRow.setGravity(Gravity.CENTER);
        tempoRow.setBackground(cardBg(COL_WHITE, COL_BORDER, 14, 1));
        tempoRow.setPadding(dp(10), dp(8), dp(10), dp(8));

        TextView tvBpm = new TextView(getContext());
        tvBpm.setText(songBpm + " BPM");
        tvBpm.setTextColor(COL_INK);
        tvBpm.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tvBpm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvBpm.setGravity(Gravity.CENTER);

        Button btnMinus = makeRoundSmall("-", () -> {
            songBpm = Math.max(50, songBpm - 5);
            tvBpm.setText(songBpm + " BPM");
        });
        Button btnPlus = makeRoundSmall("+", () -> {
            songBpm = Math.min(120, songBpm + 5);
            tvBpm.setText(songBpm + " BPM");
        });

        tempoRow.addView(btnMinus, new LayoutParams(dp(40), dp(40)));
        tempoRow.addView(tvBpm, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tempoRow.addView(btnPlus, new LayoutParams(dp(40), dp(40)));
        LayoutParams trl = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trl.bottomMargin = dp(12);
        rightPane.addView(tempoRow, trl);

        btnSongPlay = makePrimaryBtn("Tocar canción", COL_MINT, () -> {
            if (playing) stopPlayback();
            else startSongPlayback();
        });
        rightPane.addView(btnSongPlay, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        if (isLandscape) {
            LayoutParams lpL = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f);
            lpL.rightMargin = dp(14);
            mainArea.addView(leftPane, lpL);
            mainArea.addView(rightPane, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
        } else {
            mainArea.addView(rightPane, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LayoutParams sepLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sepLp.topMargin = dp(12);
            mainArea.addView(leftPane, sepLp);
        }
        col.addView(mainArea, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        updateSongChordUi(0);
        scroll.addView(col);
        bodyContainer.addView(scroll);
    }

    private void startSongPlayback() {
        KidsSong song = SONGS[songIdx];
        audio.start();
        audio.newSession();
        for (SongStep st : song.bars) {
            for (int m : CHORDS[st.chordIdx].midiVoicing) audio.preloadNote(m, "ac");
        }
        playing = true;
        stepCounter = 0;
        activeSongBar = 0;
        activeSongBeat = 0;
        nextStepSec = audio.getCurrentTimeSec() + 0.25;
        songBarStartMs = System.currentTimeMillis() + 250;
        if (btnSongPlay != null) btnSongPlay.setText("Stop");
        handler.post(playLoop);
    }

    private void tickSong() {
        KidsSong song = SONGS[songIdx];
        double now = audio.getCurrentTimeSec();
        double bd = 60.0 / songBpm;

        if (nextStepSec < now - 0.05) nextStepSec = now + 0.02;
        while (nextStepSec < now + 0.16) {
            final int bi = (stepCounter / song.beatsPerBar) % song.bars.length;
            final int beat = stepCounter % song.beatsPerBar;
            final int ci = song.bars[bi].chordIdx;
            audio.scheduleClick(nextStepSec, beat == 0);
            if (songGuitarOn) {
                float vol = beat == 0 ? 0.72f : 0.45f;
                audio.scheduleStrum(CHORDS[ci].midiVoicing, nextStepSec, bd * (beat == 0 ? 1.8 : 0.9), vol, "ac");
            }
            long delayMs = Math.max(0, Math.round((nextStepSec - now) * 1000.0));
            handler.postDelayed(() -> {
                if (!playing) return;
                if (beat == 0) {
                    activeSongBar = bi;
                    songBarStartMs = System.currentTimeMillis();
                    updateSongChordUi(bi);
                }
                activeSongBeat = beat;
                updateBeatDots(beat);
            }, delayMs);

            stepCounter++;
            nextStepSec += bd;
        }

        // Smooth GPU progress bar warning right before chord change
        if (songProgressFill != null) {
            double barMs = bd * song.beatsPerBar * 1000.0;
            float frac = (float) Math.max(0.0, Math.min(1.0, (System.currentTimeMillis() - songBarStartMs) / barMs));
            songProgressFill.setScaleX(frac);
            boolean warn = frac >= 0.72f;
            if (warn != songBarWarnActive) {
                songBarWarnActive = warn;
                songProgressFill.setBackground(warn ? songBarWarnBg : songBarNormalBg);
            }
        }
    }

    private void updateSongChordUi(int bi) {
        KidsSong song = SONGS[songIdx];
        SongStep st = song.bars[bi];
        KidsChordView.ChordShape cs = CHORDS[st.chordIdx];
        if (songChordLabel != null) songChordLabel.setText(cs.symbol + "  ·  " + cs.spanishName);
        if (songLyricTv != null) songLyricTv.setText(st.lyricHint);
        if (songChordDiagram != null) songChordDiagram.setChord(cs);
        if (songNextTv != null) {
            int nextBi = (bi + 1) % song.bars.length;
            songNextTv.setText("Siguiente acorde: " + CHORDS[song.bars[nextBi].chordIdx].symbol);
        }
        for (int i = 0; i < songBarPills.size(); i++) {
            TextView p = songBarPills.get(i);
            boolean act = i == bi;
            p.setBackground(cardBg(act ? COL_MINT : COL_WHITE, act ? COL_MINT : COL_BORDER, 14, 1));
            p.setTextColor(act ? Color.WHITE : COL_INK);
        }
    }

    private void updateBeatDots(int active) {
        for (int i = 0; i < songBeatDots.size(); i++) {
            boolean act = i == active;
            songBeatDots.get(i).setBackground(cardBg(act ? (i == 0 ? COL_CORAL : COL_SKY) : COL_BORDER, 0, 10, 0));
        }
    }

    private void strumChord(int idx, double holdSec, float vol) {
        audio.start();
        audio.scheduleStrum(CHORDS[idx].midiVoicing, audio.getCurrentTimeSec() + 0.02, holdSec, vol, "ac");
    }

    private Button makePrimaryBtn(String text, int bgColor, Runnable onClick) {
        Button b = new Button(getContext());
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setBackground(cardBg(bgColor, 0, 26, 0));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    private Button makeRoundSmall(String text, Runnable onClick) {
        Button b = new Button(getContext());
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(COL_INK);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        b.setBackground(cardBg(COL_BG, COL_BORDER, 20, 1));
        b.setPadding(0, 0, 0, 0);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    public void stopPlayback() {
        playing = false;
        handler.removeCallbacksAndMessages(null);
        audio.endSession();
        if (btnStrumPlay != null) btnStrumPlay.setText("Play");
        if (btnSongPlay != null) btnSongPlay.setText("Tocar canción");
        if (songProgressFill != null) {
            songProgressFill.setScaleX(0f);
            songBarWarnActive = false;
            if (songBarNormalBg != null) songProgressFill.setBackground(songBarNormalBg);
        }
        activeStrumArrow = -1;
        for (View v : arrowCards) {
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.setBackground(cardBg(COL_BG, COL_BORDER, 12, 1));
        }
    }

    public void refreshOrientation() {
        if ("songs".equals(screen) && songChordDiagram != null) {
            showSongPlayer(songIdx);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopPlayback();
    }
}
