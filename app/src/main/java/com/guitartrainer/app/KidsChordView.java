package com.guitartrainer.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Crisp white minimalist vertical open-chord diagram for Kids Mode.
 * Displays 6 strings (E A D G B e), 4 frets, O/X markers, and colorful finger dots (1-4).
 */
public final class KidsChordView extends View {

    public static final class ChordShape {
        public final String symbol;
        public final String spanishName;
        public final String tip;
        /** Fret per string from 6E (index 0) to 1e (index 5). -1 = muted (X), 0 = open (O). */
        public final int[] frets;
        /** Finger number per string (0 = none/open, 1=index, 2=middle, 3=ring, 4=pinky). */
        public final int[] fingers;
        /** MIDI notes played when strumming the chord. */
        public final int[] midiVoicing;

        public ChordShape(String symbol, String spanishName, String tip, int[] frets, int[] fingers) {
            this.symbol = symbol;
            this.spanishName = spanishName;
            this.tip = tip;
            this.frets = frets;
            this.fingers = fingers;

            int count = 0;
            for (int f : frets) if (f >= 0) count++;
            this.midiVoicing = new int[count];
            int idx = 0;
            for (int i = 0; i < frets.length; i++) {
                if (frets[i] >= 0) {
                    this.midiVoicing[idx++] = MusicTheory.OPEN[i] + frets[i];
                }
            }
        }
    }

    private static final String[] STR_NAMES = {"E", "A", "D", "G", "B", "e"};
    private static final int[] FINGER_COLORS = {
            Color.parseColor("#94A3B8"), // 0 unused
            Color.parseColor("#38BDF8"), // 1 Sky blue
            Color.parseColor("#FB923C"), // 2 Sunny coral
            Color.parseColor("#34D399"), // 3 Fresh mint
            Color.parseColor("#FBBF24")  // 4 Warm amber
    };

    private static final int COL_INK = Color.parseColor("#1E293B");
    private static final int COL_GRID = Color.parseColor("#CBD5E1");
    private static final int COL_STR = Color.parseColor("#64748B");
    private static final int COL_OPEN = Color.parseColor("#10B981");
    private static final int COL_MUTE = Color.parseColor("#94A3B8");
    private static final int COL_CARD = Color.WHITE;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();

    @Nullable
    private ChordShape shape;
    private boolean compact = false;

    public KidsChordView(Context context) {
        super(context);
        strokePaint.setStyle(Paint.Style.STROKE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
    }

    public void setCompact(boolean compact) {
        this.compact = compact;
        requestLayout();
        invalidate();
    }

    public void setChord(@Nullable ChordShape chord) {
        this.shape = chord;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        if (w <= 0) w = Math.round(240 * getResources().getDisplayMetrics().density);
        int maxW = Math.round((compact ? 170 : 280) * getResources().getDisplayMetrics().density);
        if (w > maxW) w = maxW;
        int h = Math.round(w * (compact ? 1.02f : 1.08f));
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (shape == null || getWidth() == 0 || getHeight() == 0) return;

        float w = getWidth();
        float h = getHeight();
        float pad = w * 0.08f;

        // Clean white rounded card surface
        cardRect.set(pad * 0.2f, pad * 0.2f, w - pad * 0.2f, h - pad * 0.2f);
        paint.setColor(COL_CARD);
        canvas.drawRoundRect(cardRect, w * 0.07f, w * 0.07f, paint);

        strokePaint.setColor(Color.parseColor("#E2E8F0"));
        strokePaint.setStrokeWidth(Math.max(2f, w * 0.008f));
        canvas.drawRoundRect(cardRect, w * 0.07f, w * 0.07f, strokePaint);

        float left = w * 0.17f;
        float right = w * 0.83f;
        float top = h * 0.22f;
        float bottom = h * 0.82f;
        float strGap = (right - left) / 5f;
        float fretGap = (bottom - top) / 4f;

        // Top nut bar
        strokePaint.setColor(COL_INK);
        strokePaint.setStrokeWidth(Math.max(5f, h * 0.025f));
        canvas.drawLine(left - 2f, top, right + 2f, top, strokePaint);

        // Fret lines (1..4)
        strokePaint.setColor(COL_GRID);
        strokePaint.setStrokeWidth(Math.max(2f, h * 0.008f));
        for (int f = 1; f <= 4; f++) {
            float y = top + f * fretGap;
            canvas.drawLine(left, y, right, y, strokePaint);
        }

        // 6 vertical strings
        for (int s = 0; s < 6; s++) {
            float x = left + s * strGap;
            strokePaint.setColor(COL_STR);
            strokePaint.setStrokeWidth(Math.max(1.8f, (4.4f - s * 0.45f) * (w / 420f)));
            canvas.drawLine(x, top, x, bottom, strokePaint);
        }

        // O / X markers above nut & string names at bottom
        float markerY = top - h * 0.085f;
        float markerR = strGap * 0.24f;
        textPaint.setTextSize(compact ? w * 0.065f : w * 0.055f);

        for (int s = 0; s < 6; s++) {
            float x = left + s * strGap;
            int f = shape.frets[s];
            if (f == 0) {
                strokePaint.setColor(COL_OPEN);
                strokePaint.setStrokeWidth(Math.max(2.6f, w * 0.012f));
                canvas.drawCircle(x, markerY, markerR, strokePaint);
            } else if (f < 0) {
                strokePaint.setColor(COL_MUTE);
                strokePaint.setStrokeWidth(Math.max(2.6f, w * 0.012f));
                float r = markerR * 0.9f;
                canvas.drawLine(x - r, markerY - r, x + r, markerY + r, strokePaint);
                canvas.drawLine(x - r, markerY + r, x + r, markerY - r, strokePaint);
            }

            textPaint.setColor(COL_STR);
            canvas.drawText(STR_NAMES[s], x, bottom + h * 0.095f, textPaint);
        }

        // Fret number guides on left
        textPaint.setColor(Color.parseColor("#94A3B8"));
        textPaint.setTextSize(compact ? w * 0.052f : w * 0.045f);
        for (int f = 1; f <= 4; f++) {
            float y = top + (f - 0.5f) * fretGap + textPaint.getTextSize() * 0.35f;
            canvas.drawText(String.valueOf(f), left - strGap * 0.65f, y, textPaint);
        }

        // Colorful finger dots
        float dotR = strGap * 0.39f;
        textPaint.setTextSize(dotR * 1.18f);
        for (int s = 0; s < 6; s++) {
            int f = shape.frets[s];
            if (f < 1 || f > 4) continue;
            int finger = shape.fingers[s];
            float cx = left + s * strGap;
            float cy = top + (f - 0.5f) * fretGap;

            int color = (finger >= 1 && finger <= 4) ? FINGER_COLORS[finger] : FINGER_COLORS[1];
            paint.setColor(color);
            canvas.drawCircle(cx, cy, dotR, paint);

            strokePaint.setColor(COL_INK);
            strokePaint.setStrokeWidth(Math.max(2f, w * 0.008f));
            canvas.drawCircle(cx, cy, dotR, strokePaint);

            textPaint.setColor(Color.WHITE);
            String fText = finger > 0 ? String.valueOf(finger) : "";
            canvas.drawText(fText, cx, cy + dotR * 0.4f, textPaint);
        }
    }
}
