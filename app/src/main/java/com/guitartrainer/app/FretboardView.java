package com.guitartrainer.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Custom native Canvas view rendering the interactive guitar neck in a vintage
 * Marshall / rosewood-and-gold aesthetic, with:
 * - String labels (6E–1e) on the left gutter
 * - Full 21-fret view OR zoomed active-window view for effortless mobile reading
 * - Support for both 6-string patterns and 3-string octave-to-octave shapes
 */
public final class FretboardView extends View {

    public interface OnFretTapListener {
        void onFretTap(int stringIdx, int fret);
    }

    private static final float SW = 640f;
    private static final float SH = 224f;
    private static final float X_GUTTER = 44f; // Room for 6E–1e string labels + nut
    private static final float X_RIGHT = SW - 8f;

    private static final int[] SINGLE_DOTS = {3, 5, 7, 9, 15, 17, 19, 21};
    private static final String[] STRING_LABELS = {"6E", "5A", "4D", "3G", "2B", "1e"};

    private static final int COL_WOOD = Color.parseColor("#1D1612");
    private static final int COL_BINDING = Color.parseColor("#C9B996");
    private static final int COL_GOLD = Color.parseColor("#D4AF37");
    private static final int COL_GOLD_BRIGHT = Color.parseColor("#FFD25A");
    private static final int COL_ROOT = Color.parseColor("#E5A93C");
    private static final int COL_FRET = Color.parseColor("#736B61");
    private static final int COL_NUT = Color.parseColor("#EFE6D5");
    private static final int COL_DOT = Color.parseColor("#3E342A");
    private static final int COL_STRING = Color.parseColor("#B5BDC4");
    private static final int COL_NOTE = Color.parseColor("#D4D9DF");
    private static final int COL_MUTED = Color.parseColor("#C7B99B");
    private static final int COL_DARK = Color.parseColor("#12110F");
    private static final int COL_OK = Color.parseColor("#5FD38D");
    private static final int COL_WARN = Color.parseColor("#FFB020");
    private static final int COL_MISS = Color.parseColor("#FF5252");
    private static final int COL_AVOID = Color.parseColor("#E05353");

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint woodTexPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private android.graphics.BitmapShader rosewoodShader;
    private boolean rosewoodChecked = false;
    private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint avoidDashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF boxRect = new RectF();
    private final RectF neckRect = new RectF();
    private final Map<String, String> rkCache = new HashMap<>(64);
    private final Map<String, MusicTheory.NotePos> pmCache = new HashMap<>(64);

    @Nullable
    private MusicTheory.Bundle bundle;
    private int pos = 4;
    private int curIdx = -1;
    private int nextIdx = -1;
    private boolean showFingers = true;
    private boolean spanishNames = false;
    private boolean zoomEnabled = true;
    private boolean modernTheme = true;
    private Map<Integer, String> resultMap = Collections.emptyMap();

    // Computed visible fret span for current draw / touch mapping
    private int visStart = 0; // first fret index drawn (0 = nut/open)
    private int visEnd = MusicTheory.FR; // last fret index drawn (inclusive)

    @Nullable
    private OnFretTapListener tapListener;

    private float pulseScale = 1.0f;
    private final ValueAnimator pulseAnimator;

    public FretboardView(Context context) {
        super(context);
        strokePaint.setStyle(Paint.Style.STROKE);
        dashPaint.setStyle(Paint.Style.STROKE);
        dashPaint.setColor(COL_GOLD_BRIGHT);
        dashPaint.setStrokeWidth(2.4f);
        dashPaint.setPathEffect(new DashPathEffect(new float[]{5f, 3f}, 0f));

        avoidDashPaint.setStyle(Paint.Style.STROKE);
        avoidDashPaint.setColor(COL_AVOID);
        avoidDashPaint.setStrokeWidth(2.1f);
        avoidDashPaint.setPathEffect(new DashPathEffect(new float[]{3f, 2.5f}, 0f));

        textPaint.setTextAlign(Paint.Align.CENTER);

        pulseAnimator = ValueAnimator.ofFloat(1.0f, 1.13f);
        pulseAnimator.setDuration(550);
        pulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        pulseAnimator.addUpdateListener(anim -> {
            pulseScale = (float) anim.getAnimatedValue();
            if (curIdx >= 0) invalidate();
        });
    }

    public void setOnFretTapListener(@Nullable OnFretTapListener listener) {
        this.tapListener = listener;
    }

    public void setModernTheme(boolean modern) {
        if (this.modernTheme != modern) {
            this.modernTheme = modern;
            dashPaint.setColor(modern ? MarshallTheme.MOD_ACCENT_BRIGHT : COL_GOLD_BRIGHT);
            invalidate();
        }
    }

    public void setState(
            @Nullable MusicTheory.Bundle bundle,
            int pos,
            int curIdx,
            int nextIdx,
            @Nullable Map<Integer, String> resultMap,
            boolean showFingers,
            boolean spanishNames,
            boolean zoomEnabled
    ) {
        this.bundle = bundle;
        this.pos = pos;
        this.curIdx = curIdx;
        this.nextIdx = nextIdx;
        this.resultMap = resultMap != null ? resultMap : Collections.emptyMap();
        this.showFingers = showFingers;
        this.spanishNames = spanishNames;
        this.zoomEnabled = zoomEnabled;

        rkCache.clear();
        if (bundle != null && resultMap != null) {
            for (Map.Entry<Integer, String> e : resultMap.entrySet()) {
                int k = e.getKey();
                if (k >= 0 && k < bundle.seq.size()) {
                    MusicTheory.NotePos q = bundle.seq.get(k);
                    rkCache.put(q.stringIdx + ":" + q.fret, e.getValue());
                }
            }
        }
        pmCache.clear();
        if (bundle != null && bundle.pattern != null) {
            for (MusicTheory.NotePos x : bundle.pattern.notes) {
                pmCache.put(x.stringIdx + ":" + x.fret, x);
            }
        }

        computeVisibleFrets();

        if (curIdx >= 0) {
            if (!pulseAnimator.isStarted()) pulseAnimator.start();
        } else {
            if (pulseAnimator.isStarted()) pulseAnimator.cancel();
            pulseScale = 1.0f;
        }
        invalidate();
    }

    private void computeVisibleFrets() {
        if (!zoomEnabled || bundle == null) {
            visStart = 0;
            visEnd = MusicTheory.FR;
            return;
        }
        int minF, maxF;
        if (bundle.pattern != null) {
            minF = bundle.pattern.minF;
            maxF = bundle.pattern.maxF;
        } else {
            minF = pos;
            maxF = pos + MusicTheory.W - 1;
        }
        int s = Math.max(0, minF - 1);
        int e = Math.min(MusicTheory.FR, maxF + 1);
        // Ensure a comfortable minimum width of 6 frets
        while (e - s < 6) {
            if (e < MusicTheory.FR) e++;
            if (e - s < 6 && s > 0) s--;
            if (s == 0 && e == MusicTheory.FR) break;
        }
        visStart = s;
        visEnd = e;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        pulseAnimator.cancel();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        if (w <= 0) w = (int) SW;
        float aspect = zoomEnabled ? (250f / SW) : (SH / SW);
        int h = Math.round(w * aspect);
        setMeasuredDimension(w, h);
    }

    private static float yStr(int i) {
        return 26f + (5 - i) * 31f;
    }

    private float getDx() {
        int fretCount = Math.max(1, visEnd - visStart + (visStart == 0 ? 0 : 1));
        return (X_RIGHT - X_GUTTER) / fretCount;
    }

    private float xFretWire(int f) {
        float dx = getDx();
        if (visStart == 0) {
            return X_GUTTER + f * dx;
        }
        return X_GUTTER + (f - visStart + 1) * dx;
    }

    private float fx(int f) {
        float dx = getDx();
        if (f == 0 && visStart == 0) {
            return X_GUTTER - 14f;
        }
        return xFretWire(f) - dx * 0.5f;
    }

    private static int resultColor(@Nullable String res) {
        if (res == null) return 0;
        switch (res) {
            case "ok": return COL_OK;
            case "early":
            case "late": return COL_WARN;
            case "miss": return COL_MISS;
            default: return 0;
        }
    }

    private static boolean containsInt(int[] arr, int v) {
        for (int x : arr) if (x == v) return true;
        return false;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (bundle == null || getWidth() == 0 || getHeight() == 0) return;

        float scaleX = getWidth() / SW;
        float scaleY = getHeight() / SH;
        canvas.save();
        canvas.scale(scaleX, scaleY);

        MusicTheory.Pattern p = bundle.pattern;
        int[] iv = bundle.iv;
        int rt = bundle.root;
        float dx = getDx();
        boolean zoomed = zoomEnabled && (visEnd - visStart) <= 10;

        Map<String, String> rk = rkCache;
        Map<String, MusicTheory.NotePos> pm = pmCache;

        int colWood = modernTheme ? Color.parseColor("#141821") : COL_WOOD;
        int colBinding = modernTheme ? Color.parseColor("#2A3140") : COL_BINDING;
        int colAccent = modernTheme ? MarshallTheme.MOD_ACCENT : COL_GOLD;
        int colAccentBright = modernTheme ? MarshallTheme.MOD_ACCENT_BRIGHT : COL_GOLD_BRIGHT;
        int colRoot = modernTheme ? MarshallTheme.MOD_ACCENT : COL_ROOT;
        int colNote = modernTheme ? Color.parseColor("#DCE2EA") : COL_NOTE;
        int colMuted = modernTheme ? MarshallTheme.MOD_MUTED : COL_MUTED;
        int colDot = modernTheme ? Color.parseColor("#262D3B") : COL_DOT;
        int colFret = modernTheme ? Color.parseColor("#3B4354") : COL_FRET;
        int colNut = modernTheme ? Color.parseColor("#E8ECF2") : COL_NUT;

        // Fretboard wood + binding lines (uses Nano Banana rosewood texture in Marshall mode when present)
        neckRect.set(X_GUTTER, 14f, X_RIGHT, 193f);
        if (!modernTheme && !rosewoodChecked) {
            rosewoodChecked = true;
            android.graphics.Bitmap rw = MarshallTheme.getRosewoodTexture(getContext());
            if (rw != null) {
                rosewoodShader = new android.graphics.BitmapShader(
                        rw, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
                woodTexPaint.setShader(rosewoodShader);
            }
        }
        if (!modernTheme && rosewoodShader != null) {
            canvas.drawRoundRect(neckRect, 4f, 4f, woodTexPaint);
        } else {
            fillPaint.setColor(colWood);
            fillPaint.setAlpha(255);
            canvas.drawRoundRect(neckRect, modernTheme ? 6f : 4f, modernTheme ? 6f : 4f, fillPaint);
        }

        strokePaint.setColor(colBinding);
        strokePaint.setAlpha(modernTheme ? 200 : 160);
        strokePaint.setStrokeWidth(modernTheme ? 1.2f : 1.6f);
        canvas.drawLine(X_GUTTER, 14.5f, X_RIGHT, 14.5f, strokePaint);
        canvas.drawLine(X_GUTTER, 192.5f, X_RIGHT, 192.5f, strokePaint);

        // Active position highlight box
        float wx0, wx1, wy0, wy1;
        if (p != null) {
            int bMin = Math.max(visStart, p.minF);
            int bMax = Math.min(visEnd, p.maxF);
            wx0 = bMin == 0 ? (X_GUTTER - 22f) : (xFretWire(bMin) - dx);
            wx1 = xFretWire(bMax);
            wy0 = yStr(p.maxStr) - 18f;
            wy1 = yStr(p.minStr) + 18f;
        } else {
            int bMin = Math.max(visStart, pos);
            int bMax = Math.min(visEnd, pos + MusicTheory.W - 1);
            wx0 = bMin == 0 ? (X_GUTTER - 22f) : (xFretWire(bMin) - dx);
            wx1 = xFretWire(bMax);
            wy0 = 8f;
            wy1 = 199f;
        }
        boxRect.set(wx0, wy0, wx1, wy1);
        fillPaint.setColor(colAccent);
        fillPaint.setAlpha(modernTheme ? 32 : 56);
        canvas.drawRoundRect(boxRect, 8f, 8f, fillPaint);

        strokePaint.setColor(colAccent);
        strokePaint.setAlpha(modernTheme ? 145 : 200);
        strokePaint.setStrokeWidth(modernTheme ? 1.5f : 2f);
        canvas.drawRoundRect(boxRect, 8f, 8f, strokePaint);

        // Frets
        for (int f = visStart; f <= visEnd; f++) {
            float x = xFretWire(f);
            if (x < X_GUTTER - 2f || x > X_RIGHT + 2f) continue;
            strokePaint.setColor(f == 0 ? colNut : colFret);
            strokePaint.setAlpha(255);
            strokePaint.setStrokeWidth(f == 0 ? 5.5f : 1.7f);
            canvas.drawLine(x, 15f, x, 192f, strokePaint);
        }

        // Inlay dots
        fillPaint.setColor(colDot);
        fillPaint.setAlpha(255);
        for (int f = Math.max(1, visStart); f <= visEnd; f++) {
            if (containsInt(SINGLE_DOTS, f)) {
                canvas.drawCircle(fx(f), 103.5f, zoomed ? 6f : 4.2f, fillPaint);
            } else if (f == 12) {
                canvas.drawCircle(fx(f), 72.5f, zoomed ? 6f : 4.2f, fillPaint);
                canvas.drawCircle(fx(f), 134.5f, zoomed ? 6f : 4.2f, fillPaint);
            }
        }

        // Strings
        strokePaint.setColor(COL_STRING);
        strokePaint.setAlpha(modernTheme ? 150 : 195);
        for (int i = 0; i < 6; i++) {
            strokePaint.setStrokeWidth(2.6f - i * 0.36f);
            float y = yStr(i);
            canvas.drawLine(X_GUTTER - 4f, y, X_RIGHT, y, strokePaint);
        }

        // Left-side string labels (6E–1e)
        textPaint.setColor(colAccent);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextSize(zoomed ? 12.5f : 11f);
        for (int i = 0; i < 6; i++) {
            canvas.drawText(STRING_LABELS[i], 18f, yStr(i) + 4f, textPaint);
        }

        // Fret labels
        textPaint.setColor(colMuted);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextSize(zoomed ? 13f : 11f);
        for (int f = visStart; f <= visEnd; f++) {
            if (f == 0) continue;
            if (!zoomed && f != 3 && f != 5 && f != 7 && f != 9 && f != 12 && f != 15 && f != 17 && f != 19 && f != 21) {
                continue;
            }
            canvas.drawText(String.valueOf(f), fx(f), 213f, textPaint);
        }

        // Scale/chord notes
        float inwRadius = zoomed ? 16.5f : 11.2f;
        float outRadius = zoomed ? 10.5f : 6.8f;
        float noteFontSize = zoomed ? (spanishNames ? 11.5f : 14.5f) : (spanishNames ? 8.5f : 11f);
        float fingerFontSize = zoomed ? 16.5f : 12f;

        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        for (int i = 0; i < 6; i++) {
            for (int f = visStart; f <= visEnd; f++) {
                int m = MusicTheory.OPEN[i] + f;
                int d = MusicTheory.mod12(m - rt);
                if (!MusicTheory.contains(iv, d)) continue;

                String key = i + ":" + f;
                MusicTheory.NotePos x = pm.get(key);
                boolean inw = p != null ? (x != null) : (f >= pos && f < pos + MusicTheory.W);
                String res = rk.get(key);
                int rCol = resultColor(res);
                boolean isAvoid = bundle.avoidSemitone >= 0 && d == bundle.avoidSemitone;
                int col = rCol != 0 ? rCol : (d == 0 ? colRoot : (isAvoid ? Color.parseColor("#5D2D2D") : colNote));

                float cx = fx(f);
                float cy = yStr(i);

                fillPaint.setColor(col);
                fillPaint.setAlpha(inw ? 255 : 68);
                canvas.drawCircle(cx, cy, inw ? inwRadius : outRadius, fillPaint);

                if (inw && isAvoid && rCol == 0) {
                    canvas.drawCircle(cx, cy, inwRadius + 1.2f, avoidDashPaint);
                } else if (inw && d == 0 && rCol == 0) {
                    strokePaint.setColor(colNut);
                    strokePaint.setAlpha(modernTheme ? 180 : 220);
                    strokePaint.setStrokeWidth(zoomed ? 2.2f : 1.5f);
                    canvas.drawCircle(cx, cy, inwRadius + 0.8f, strokePaint);
                }

                if (inw) {
                    boolean fingerLab = p != null && showFingers && x != null;
                    textPaint.setColor(isAvoid && rCol == 0 ? Color.parseColor("#FFD3D3") : COL_DARK);
                    textPaint.setTextSize(fingerLab ? fingerFontSize : noteFontSize);
                    String lbl = fingerLab ? String.valueOf(x.finger) : MusicTheory.noteName(m, spanishNames);
                    canvas.drawText(lbl, cx, cy + (zoomed ? 5.5f : 4f), textPaint);
                    if (isAvoid && rCol == 0) {
                        fillPaint.setColor(COL_AVOID);
                        fillPaint.setAlpha(255);
                        float bx = cx + inwRadius * 0.72f;
                        float by = cy - inwRadius * 0.72f;
                        canvas.drawCircle(bx, by, zoomed ? 5.5f : 4.2f, fillPaint);
                        textPaint.setColor(Color.WHITE);
                        textPaint.setTextSize(zoomed ? 8.5f : 6.5f);
                        canvas.drawText("!", bx, by + (zoomed ? 3f : 2.2f), textPaint);
                    }
                }
            }
        }

        // Next note dashed ring
        if (nextIdx >= 0 && nextIdx < bundle.seq.size()) {
            MusicTheory.NotePos qn = bundle.seq.get(nextIdx);
            if (qn.fret >= visStart && qn.fret <= visEnd) {
                canvas.drawCircle(fx(qn.fret), yStr(qn.stringIdx), inwRadius + 5f, dashPaint);
            }
        }

        // Current note pulsing highlight
        if (curIdx >= 0 && curIdx < bundle.seq.size()) {
            MusicTheory.NotePos qc = bundle.seq.get(curIdx);
            if (qc.fret >= visStart && qc.fret <= visEnd) {
                float cx = fx(qc.fret);
                float cy = yStr(qc.stringIdx);
                float rad = (zoomed ? 21.5f : 17f) * pulseScale;

                fillPaint.setColor(colAccentBright);
                fillPaint.setAlpha(255);
                canvas.drawCircle(cx, cy, rad, fillPaint);

                strokePaint.setColor(Color.WHITE);
                strokePaint.setAlpha(255);
                strokePaint.setStrokeWidth(2.4f);
                canvas.drawCircle(cx, cy, rad, strokePaint);

                textPaint.setColor(COL_DARK);
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(zoomed ? (spanishNames ? 13f : 16f) : (spanishNames ? 10.5f : 13f));
                canvas.drawText(MusicTheory.noteName(qc.midi, spanishNames), cx, cy + (zoomed ? 5.5f : 4.5f), textPaint);
            }
        }

        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP) {
            if (getWidth() > 0 && getHeight() > 0 && tapListener != null) {
                float vx = event.getX() * SW / getWidth();
                float vy = event.getY() * SH / getHeight();
                int stringIdx = Math.max(0, Math.min(5, Math.round(5f - (vy - 26f) / 31f)));

                float dx = getDx();
                int fret;
                if (vx < X_GUTTER) {
                    fret = visStart;
                } else {
                    int idx = (int) Math.floor((vx - X_GUTTER) / dx);
                    fret = (visStart == 0) ? (idx + 1) : (visStart + idx);
                }
                fret = Math.max(0, Math.min(MusicTheory.FR, fret));
                tapListener.onFretTap(stringIdx, fret);
                performClick();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
