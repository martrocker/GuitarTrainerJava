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
 * Custom native Canvas view rendering the interactive 21-fret guitar neck
 * in a vintage Marshall / rosewood-and-gold aesthetic, supporting both
 * 6-string patterns and 3-string octave-to-octave shapes.
 */
public final class FretboardView extends View {

    public interface OnFretTapListener {
        void onFretTap(int stringIdx, int fret);
    }

    private static final float SW = 640f;
    private static final float SH = 212f;
    private static final float X0 = 34f;
    private static final float DX = (SW - X0 - 8f) / MusicTheory.FR;

    private static final int[] SINGLE_DOTS = {3, 5, 7, 9, 15, 17, 19, 21};
    private static final int[] FRET_LABELS = {3, 5, 7, 9, 12, 15, 17, 19, 21};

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

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF boxRect = new RectF();
    private final RectF neckRect = new RectF();

    @Nullable
    private MusicTheory.Bundle bundle;
    private int pos = 4;
    private int curIdx = -1;
    private int nextIdx = -1;
    private boolean showFingers = true;
    private boolean spanishNames = false;
    private Map<Integer, String> resultMap = Collections.emptyMap();

    @Nullable
    private OnFretTapListener tapListener;

    private float pulseScale = 1.0f;
    private final ValueAnimator pulseAnimator;

    public FretboardView(Context context) {
        super(context);
        strokePaint.setStyle(Paint.Style.STROKE);
        dashPaint.setStyle(Paint.Style.STROKE);
        dashPaint.setColor(COL_GOLD_BRIGHT);
        dashPaint.setStrokeWidth(2f);
        dashPaint.setPathEffect(new DashPathEffect(new float[]{4f, 3f}, 0f));

        textPaint.setTextAlign(Paint.Align.CENTER);

        pulseAnimator = ValueAnimator.ofFloat(1.0f, 1.12f);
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

    public void setState(
            @Nullable MusicTheory.Bundle bundle,
            int pos,
            int curIdx,
            int nextIdx,
            @Nullable Map<Integer, String> resultMap,
            boolean showFingers,
            boolean spanishNames
    ) {
        this.bundle = bundle;
        this.pos = pos;
        this.curIdx = curIdx;
        this.nextIdx = nextIdx;
        this.resultMap = resultMap != null ? resultMap : Collections.emptyMap();
        this.showFingers = showFingers;
        this.spanishNames = spanishNames;

        if (curIdx >= 0) {
            if (!pulseAnimator.isStarted()) pulseAnimator.start();
        } else {
            if (pulseAnimator.isStarted()) pulseAnimator.cancel();
            pulseScale = 1.0f;
        }
        invalidate();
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
        int h = Math.round(w * (SH / SW));
        setMeasuredDimension(w, h);
    }

    private static float yStr(int i) {
        return 26f + (5 - i) * 30f;
    }

    private static float fx(int f) {
        return f > 0 ? X0 + (f - 0.5f) * DX : 16f;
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

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (bundle == null || getWidth() == 0 || getHeight() == 0) return;

        canvas.save();
        canvas.scale(getWidth() / SW, getHeight() / SH);

        MusicTheory.Pattern p = bundle.pattern;
        int[] iv = bundle.iv;
        int rt = bundle.root;

        Map<String, String> rk = new HashMap<>();
        for (Map.Entry<Integer, String> e : resultMap.entrySet()) {
            int k = e.getKey();
            if (k >= 0 && k < bundle.seq.size()) {
                MusicTheory.NotePos q = bundle.seq.get(k);
                rk.put(q.stringIdx + ":" + q.fret, e.getValue());
            }
        }

        Map<String, MusicTheory.NotePos> pm = new HashMap<>();
        if (p != null) {
            for (MusicTheory.NotePos x : p.notes) {
                pm.put(x.stringIdx + ":" + x.fret, x);
            }
        }

        // Dark rosewood fretboard wood + cream binding lines
        neckRect.set(X0, 16f, SW - 6f, 186f);
        fillPaint.setColor(COL_WOOD);
        fillPaint.setAlpha(240);
        canvas.drawRoundRect(neckRect, 4f, 4f, fillPaint);

        strokePaint.setColor(COL_BINDING);
        strokePaint.setAlpha(155);
        strokePaint.setStrokeWidth(1.6f);
        canvas.drawLine(X0, 16.5f, SW - 6f, 16.5f, strokePaint);
        canvas.drawLine(X0, 185.5f, SW - 6f, 185.5f, strokePaint);

        // Active position gold highlight box (wraps all 6 strings OR only 3 active strings in Octave mode)
        float wx0, wx1, wy0, wy1;
        if (p != null) {
            wx0 = p.minF > 0 ? X0 + (p.minF - 1) * DX : 2f;
            wx1 = X0 + p.maxF * DX;
            wy0 = yStr(p.maxStr) - 18f;
            wy1 = yStr(p.minStr) + 18f;
        } else {
            wx0 = pos > 0 ? X0 + (pos - 1) * DX : 2f;
            wx1 = X0 + (pos + MusicTheory.W - 1) * DX;
            wy0 = 8f;
            wy1 = 194f;
        }
        boxRect.set(wx0, wy0, wx1, wy1);
        fillPaint.setColor(COL_GOLD);
        fillPaint.setAlpha(56);
        canvas.drawRoundRect(boxRect, 8f, 8f, fillPaint);

        strokePaint.setColor(COL_GOLD);
        strokePaint.setAlpha(195);
        strokePaint.setStrokeWidth(1.8f);
        canvas.drawRoundRect(boxRect, 8f, 8f, strokePaint);

        // Frets (bone nut + nickel-silver wires)
        for (int f = 0; f <= MusicTheory.FR; f++) {
            float x = X0 + f * DX;
            strokePaint.setColor(f == 0 ? COL_NUT : COL_FRET);
            strokePaint.setAlpha(255);
            strokePaint.setStrokeWidth(f == 0 ? 5.5f : 1.5f);
            canvas.drawLine(x, 17f, x, 185f, strokePaint);
        }

        // Inlay dots
        fillPaint.setColor(COL_DOT);
        fillPaint.setAlpha(255);
        for (int f : SINGLE_DOTS) {
            canvas.drawCircle(fx(f), 101f, 4.2f, fillPaint);
        }
        canvas.drawCircle(fx(12), 71f, 4.2f, fillPaint);
        canvas.drawCircle(fx(12), 131f, 4.2f, fillPaint);

        // Strings
        strokePaint.setColor(COL_STRING);
        strokePaint.setAlpha(195);
        for (int i = 0; i < 6; i++) {
            strokePaint.setStrokeWidth(2.6f - i * 0.38f);
            float y = yStr(i);
            canvas.drawLine(4f, y, SW - 4f, y, strokePaint);
        }

        // Fret labels
        textPaint.setColor(COL_MUTED);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextSize(11f);
        for (int f : FRET_LABELS) {
            canvas.drawText(String.valueOf(f), fx(f), 206f, textPaint);
        }

        // Scale/chord notes
        float noteFontSize = spanishNames ? 8.5f : 11f;
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        for (int i = 0; i < 6; i++) {
            for (int f = 0; f <= MusicTheory.FR; f++) {
                int m = MusicTheory.OPEN[i] + f;
                int d = MusicTheory.mod12(m - rt);
                if (!MusicTheory.contains(iv, d)) continue;

                String key = i + ":" + f;
                MusicTheory.NotePos x = pm.get(key);
                boolean inw = p != null ? (x != null) : (f >= pos && f < pos + MusicTheory.W);
                String res = rk.get(key);
                int rCol = resultColor(res);
                int col = rCol != 0 ? rCol : (d == 0 ? COL_ROOT : COL_NOTE);

                float cx = fx(f);
                float cy = yStr(i);

                fillPaint.setColor(col);
                fillPaint.setAlpha(inw ? 255 : 68);
                canvas.drawCircle(cx, cy, inw ? 11.2f : 6.8f, fillPaint);

                // Subtle bright cream halo on in-window tonic notes to emphasize the root
                if (inw && d == 0 && rCol == 0) {
                    strokePaint.setColor(COL_NUT);
                    strokePaint.setAlpha(210);
                    strokePaint.setStrokeWidth(1.5f);
                    canvas.drawCircle(cx, cy, 11.8f, strokePaint);
                }

                if (inw) {
                    boolean fingerLab = p != null && showFingers && x != null;
                    textPaint.setColor(COL_DARK);
                    textPaint.setTextSize(fingerLab ? 12f : noteFontSize);
                    String lbl = fingerLab ? String.valueOf(x.finger) : MusicTheory.noteName(m, spanishNames);
                    canvas.drawText(lbl, cx, cy + 4f, textPaint);
                }
            }
        }

        // Next note dashed ring
        if (nextIdx >= 0 && nextIdx < bundle.seq.size()) {
            MusicTheory.NotePos qn = bundle.seq.get(nextIdx);
            canvas.drawCircle(fx(qn.fret), yStr(qn.stringIdx), 16f, dashPaint);
        }

        // Current note pulsing gold highlight
        if (curIdx >= 0 && curIdx < bundle.seq.size()) {
            MusicTheory.NotePos qc = bundle.seq.get(curIdx);
            float cx = fx(qc.fret);
            float cy = yStr(qc.stringIdx);
            float rad = 17f * pulseScale;

            fillPaint.setColor(COL_GOLD_BRIGHT);
            fillPaint.setAlpha(255);
            canvas.drawCircle(cx, cy, rad, fillPaint);

            strokePaint.setColor(Color.WHITE);
            strokePaint.setAlpha(255);
            strokePaint.setStrokeWidth(2.2f);
            canvas.drawCircle(cx, cy, rad, strokePaint);

            textPaint.setColor(COL_DARK);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextSize(spanishNames ? 10.5f : 13f);
            canvas.drawText(MusicTheory.noteName(qc.midi, spanishNames), cx, cy + 4.5f, textPaint);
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
                int stringIdx = Math.max(0, Math.min(5, Math.round(5f - (vy - 26f) / 30f)));
                int fret = vx < X0 ? 0 : Math.min(MusicTheory.FR, (int) Math.floor((vx - X0) / DX) + 1);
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
