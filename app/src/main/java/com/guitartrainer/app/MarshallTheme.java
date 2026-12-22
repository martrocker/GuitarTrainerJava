package com.guitartrainer.app;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;

import java.util.Random;

/**
 * Procedural Marshall JCM/Plexi amplifier textures and styling drawables:
 * - Black Levant Tolex leatherette cabinet texture
 * - Vintage salt-and-pepper basketweave grille cloth texture
 * - Brushed metallic gold Plexi control faceplate
 * - Gold piping borders and glowing red power jewel indicator
 */
public final class MarshallTheme {

    public static final int COL_TOLEX_BASE = Color.parseColor("#131314");
    public static final int COL_CHASSIS = Color.parseColor("#1A1816");
    public static final int COL_CHASSIS_DEEP = Color.parseColor("#11100E");
    public static final int COL_LINE = Color.parseColor("#3B3325");
    public static final int COL_GOLD = Color.parseColor("#D4AF37");
    public static final int COL_GOLD_BRIGHT = Color.parseColor("#F0D278");
    public static final int COL_GOLD_DARK = Color.parseColor("#8F6F22");
    public static final int COL_CREAM = Color.parseColor("#F2EBD9");
    public static final int COL_MUTED = Color.parseColor("#B5A78C");
    public static final int COL_JEWEL_RED = Color.parseColor("#E82929");
    public static final int COL_JEWEL_DARK = Color.parseColor("#541212");
    public static final int COL_OK = Color.parseColor("#5FD38D");
    public static final int COL_WARN = Color.parseColor("#F2B84B");
    public static final int COL_ERR = Color.parseColor("#FF5252");
    public static final int COL_STEEL = Color.parseColor("#B8C0C8");
    public static final int COL_INK = Color.parseColor("#12110F");

    // Modern Studio / Dark Minimalist palette (default — ultra-lightweight, zero bitmap tiling)
    public static final int MOD_BG = Color.parseColor("#0F1115");
    public static final int MOD_CARD = Color.parseColor("#171A21");
    public static final int MOD_DEEP = Color.parseColor("#12151B");
    public static final int MOD_BORDER = Color.parseColor("#252A35");
    public static final int MOD_ACCENT = Color.parseColor("#FF8A2B");
    public static final int MOD_ACCENT_BRIGHT = Color.parseColor("#FFA657");
    public static final int MOD_MINT = Color.parseColor("#4CE0B3");
    public static final int MOD_TEXT = Color.parseColor("#F1F4F9");
    public static final int MOD_MUTED = Color.parseColor("#9BA3B4");
    public static final int MOD_INK = Color.parseColor("#0E1014");

    public static Drawable createModernCard(Context ctx, int radiusDp) {
        return roundedBox(ctx, MOD_CARD, MOD_BORDER, radiusDp, 1);
    }

    public static Drawable createModernPrimaryButton(Context ctx, int radiusDp) {
        return roundedBox(ctx, MOD_ACCENT, MOD_ACCENT_BRIGHT, radiusDp, 1);
    }

    public static Drawable createModernHeader(Context ctx) {
        return roundedBox(ctx, MOD_CARD, MOD_BORDER, 12, 1);
    }

    public static Drawable createModernKnobButton(Context ctx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(MOD_DEEP);
        d.setStroke(dp(ctx, 1), MOD_BORDER);
        return d;
    }

    private static Bitmap tolexTile;
    private static Bitmap grilleTile;

    private static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    /**
     * Seamless black Levant Tolex pebbled leatherette tile for the amp body background.
     */
    public static Drawable createTolexBackground(Context ctx) {
        if (tolexTile == null) {
            int resId = ctx.getResources().getIdentifier("tex_tolex", "drawable", ctx.getPackageName());
            if (resId != 0) {
                Bitmap loaded = android.graphics.BitmapFactory.decodeResource(ctx.getResources(), resId);
                if (loaded != null) {
                    tolexTile = Bitmap.createScaledBitmap(loaded, 384, 384, true);
                }
            }
        }
        if (tolexTile == null) {
            int size = 128;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.drawColor(COL_TOLEX_BASE);

            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            Random rnd = new Random(1962);

            // Subtle organic leatherette pebbles + diagonal grain highlights
            for (int y = 0; y < size; y += 4) {
                for (int x = 0; x < size; x += 4) {
                    int jitterX = rnd.nextInt(3) - 1;
                    int jitterY = rnd.nextInt(3) - 1;
                    int shade = 15 + rnd.nextInt(14);
                    p.setColor(Color.rgb(shade, shade, shade + 1));
                    float rx = x + jitterX;
                    float ry = y + jitterY;
                    float rad = 1.6f + rnd.nextFloat() * 1.4f;
                    c.drawCircle(rx, ry, rad, p);

                    // Tiny top-left specular grain highlight
                    int hi = shade + 10 + rnd.nextInt(8);
                    p.setColor(Color.rgb(hi, hi, hi));
                    c.drawCircle(rx - 0.6f, ry - 0.6f, 0.75f, p);
                }
            }

            // Fine leather crease lines
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.9f);
            p.setColor(Color.argb(42, 0, 0, 0));
            for (int i = 0; i < 40; i++) {
                float sx = rnd.nextInt(size);
                float sy = rnd.nextInt(size);
                c.drawLine(sx, sy, sx + (rnd.nextInt(18) - 9), sy + (rnd.nextInt(10) - 5), p);
            }

            tolexTile = bmp;
        }
        BitmapDrawable d = new BitmapDrawable(ctx.getResources(), tolexTile);
        d.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return d;
    }

    /**
     * Vintage Marshall basketweave speaker grille cloth texture with gold piping border.
     */
    public static Drawable createGrilleCard(Context ctx, int radiusDp) {
        if (grilleTile == null) {
            int resId = ctx.getResources().getIdentifier("tex_grille", "drawable", ctx.getPackageName());
            if (resId != 0) {
                Bitmap loaded = android.graphics.BitmapFactory.decodeResource(ctx.getResources(), resId);
                if (loaded != null) {
                    grilleTile = Bitmap.createScaledBitmap(loaded, 256, 256, true);
                }
            }
        }
        if (grilleTile == null) {
            int size = 24;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.drawColor(Color.parseColor("#181614"));

            Paint p = new Paint();
            // Horizontal dark/gold woven threads
            for (int y = 0; y < size; y += 4) {
                p.setColor((y % 8 == 0) ? Color.parseColor("#25211B") : Color.parseColor("#1F1C18"));
                c.drawRect(0, y, size, y + 2, p);
            }
            // Vertical basketweave cross threads
            for (int x = 0; x < size; x += 6) {
                for (int y = 0; y < size; y += 6) {
                    boolean alt = ((x / 6) + (y / 6)) % 2 == 0;
                    p.setColor(alt ? Color.argb(45, 212, 175, 55) : Color.argb(38, 240, 232, 214));
                    c.drawRect(x, y, x + 3, y + 2, p);
                }
            }
            grilleTile = bmp;
        }

        BitmapDrawable cloth = new BitmapDrawable(ctx.getResources(), grilleTile);
        cloth.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);

        GradientDrawable frame = new GradientDrawable();
        frame.setColor(Color.TRANSPARENT);
        frame.setCornerRadius(dp(ctx, radiusDp));
        frame.setStroke(dp(ctx, 2), COL_GOLD);

        GradientDrawable innerTrim = new GradientDrawable();
        innerTrim.setColor(Color.argb(115, 16, 14, 12));
        innerTrim.setCornerRadius(dp(ctx, radiusDp));
        innerTrim.setStroke(dp(ctx, 1), Color.argb(120, 242, 235, 217));

        LayerDrawable layer = new LayerDrawable(new Drawable[]{cloth, innerTrim, frame});
        int inset = dp(ctx, 2);
        layer.setLayerInset(1, inset, inset, inset, inset);
        return layer;
    }

    /**
     * Brushed metallic gold Plexi faceplate strip (signature Marshall control panel look).
     */
    public static Drawable createPlexiGoldPanel(Context ctx, int radiusDp) {
        GradientDrawable gold = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{
                        Color.parseColor("#C29B3F"),
                        Color.parseColor("#E6C873"),
                        Color.parseColor("#CCA444"),
                        Color.parseColor("#E9CE7C"),
                        Color.parseColor("#B58D32")
                }
        );
        gold.setCornerRadius(dp(ctx, radiusDp));
        gold.setStroke(dp(ctx, 1), Color.parseColor("#6E541A"));
        return gold;
    }

    /**
     * Dark anodized chassis panel framed with Marshall antique gold piping.
     */
    public static Drawable createChassisPanel(Context ctx, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#211E1A"), Color.parseColor("#161412")}
        );
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(dp(ctx, 1), COL_GOLD_DARK);
        return d;
    }

    /**
     * Nameplate header: deep Tolex bezel with white vintage piping and brushed gold inner line.
     */
    public static Drawable createNameplateHeader(Context ctx) {
        GradientDrawable outer = new GradientDrawable();
        outer.setColor(Color.parseColor("#121110"));
        outer.setCornerRadius(dp(ctx, 10));
        outer.setStroke(dp(ctx, 2), COL_GOLD);

        GradientDrawable inner = new GradientDrawable();
        inner.setColor(Color.TRANSPARENT);
        inner.setCornerRadius(dp(ctx, 8));
        inner.setStroke(dp(ctx, 1), Color.argb(140, 242, 235, 217));

        LayerDrawable ld = new LayerDrawable(new Drawable[]{outer, inner});
        int ins = dp(ctx, 3);
        ld.setLayerInset(1, ins, ins, ins, ins);
        return ld;
    }

    /**
     * Classic black & gold Marshall rotary-style square button (for BPM - / +).
     */
    public static Drawable createKnobButton(Context ctx) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#2B2825"), Color.parseColor("#11100F")}
        );
        d.setShape(GradientDrawable.OVAL);
        d.setStroke(dp(ctx, 2), COL_GOLD);
        return d;
    }

    /**
     * Glowing Marshall red/gold pilot jewel lamp.
     */
    public static Drawable createJewelLamp(Context ctx, int coreColor, int ringColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(coreColor);
        d.setStroke(dp(ctx, 2), ringColor);
        return d;
    }

    public static GradientDrawable roundedBox(Context ctx, int fill, int stroke, int radiusDp, int strokeWidthDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeWidthDp > 0) {
            d.setStroke(dp(ctx, strokeWidthDp), stroke);
        }
        return d;
    }

    public static Drawable createGoldPrimaryButton(Context ctx, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#E8CA74"), Color.parseColor("#C79E3B")}
        );
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(dp(ctx, 1), Color.parseColor("#F5DF9B"));
        return d;
    }

    public static Drawable createActiveTabButton(Context ctx, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#E3C268"), Color.parseColor("#BA9030")}
        );
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(dp(ctx, 1), COL_GOLD_BRIGHT);
        return d;
    }

    private static Bitmap rosewoodTile;

    public static Bitmap getRosewoodTexture(Context ctx) {
        if (rosewoodTile == null) {
            int resId = ctx.getResources().getIdentifier("tex_rosewood", "drawable", ctx.getPackageName());
            if (resId != 0) {
                Bitmap loaded = android.graphics.BitmapFactory.decodeResource(ctx.getResources(), resId);
                if (loaded != null) {
                    rosewoodTile = Bitmap.createScaledBitmap(loaded, 640, 224, true);
                }
            }
        }
        return rosewoodTile;
    }

    private MarshallTheme() {}
}
