package com.guitartrainer.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;

import androidx.core.content.ContextCompat;

/**
 * Lightweight theme helper with ZERO procedural bitmap generation in Java.
 * Loads real Nano Banana textures from res/drawable-nodpi/ (tex_tolex, tex_grille, tex_rosewood)
 * when present, or falls back cleanly to XML vector/gradient drawables.
 */
public final class MarshallTheme {

    // Solid obsidian color for phone notch / status bar / navigation bar
    public static final int COL_SYSTEM_BAR = Color.parseColor("#0D0E12");

    // Marshall Plexi Vintage palette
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

    // Modern Studio / Dark Minimalist palette (default — ultra-lightweight)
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

    private static Bitmap tolexTile;
    private static Bitmap grilleTile;
    private static Bitmap rosewoodTile;

    private static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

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

    /**
     * Loads tex_tolex image resource (Nano Banana) when present, otherwise XML bg_tolex.
     */
    public static Drawable createTolexBackground(Context ctx) {
        if (tolexTile == null) {
            int resId = ctx.getResources().getIdentifier("tex_tolex", "drawable", ctx.getPackageName());
            if (resId != 0) {
                Bitmap loaded = BitmapFactory.decodeResource(ctx.getResources(), resId);
                if (loaded != null) {
                    tolexTile = Bitmap.createScaledBitmap(loaded, 384, 384, true);
                }
            }
        }
        if (tolexTile != null) {
            BitmapDrawable d = new BitmapDrawable(ctx.getResources(), tolexTile);
            d.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            return d;
        }
        Drawable xmlBg = ContextCompat.getDrawable(ctx, R.drawable.bg_tolex);
        return xmlBg != null ? xmlBg : roundedBox(ctx, COL_TOLEX_BASE, 0, 0, 0);
    }

    /**
     * Loads tex_grille image resource (Nano Banana) when present, otherwise XML bg_grille.
     */
    public static Drawable createGrilleCard(Context ctx, int radiusDp) {
        if (grilleTile == null) {
            int resId = ctx.getResources().getIdentifier("tex_grille", "drawable", ctx.getPackageName());
            if (resId != 0) {
                Bitmap loaded = BitmapFactory.decodeResource(ctx.getResources(), resId);
                if (loaded != null) {
                    grilleTile = Bitmap.createScaledBitmap(loaded, 256, 256, true);
                }
            }
        }
        if (grilleTile != null) {
            BitmapDrawable cloth = new BitmapDrawable(ctx.getResources(), grilleTile);
            cloth.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);

            GradientDrawable frame = new GradientDrawable();
            frame.setColor(Color.TRANSPARENT);
            frame.setCornerRadius(dp(ctx, radiusDp));
            frame.setStroke(dp(ctx, 2), COL_GOLD);

            GradientDrawable inner = new GradientDrawable();
            inner.setColor(Color.argb(95, 16, 14, 12));
            inner.setCornerRadius(dp(ctx, radiusDp));
            inner.setStroke(dp(ctx, 1), Color.argb(120, 242, 235, 217));

            LayerDrawable layer = new LayerDrawable(new Drawable[]{cloth, inner, frame});
            int ins = dp(ctx, 2);
            layer.setLayerInset(1, ins, ins, ins, ins);
            return layer;
        }
        Drawable xmlGrille = ContextCompat.getDrawable(ctx, R.drawable.bg_grille);
        return xmlGrille != null ? xmlGrille : roundedBox(ctx, COL_CHASSIS, COL_GOLD, radiusDp, 2);
    }

    /**
     * Loads tex_rosewood image resource (Nano Banana) when present, otherwise null (uses gradient XML/wood color).
     */
    public static Bitmap getRosewoodTexture(Context ctx) {
        if (rosewoodTile == null) {
            int resId = ctx.getResources().getIdentifier("tex_rosewood", "drawable", ctx.getPackageName());
            if (resId != 0) {
                Bitmap loaded = BitmapFactory.decodeResource(ctx.getResources(), resId);
                if (loaded != null) {
                    rosewoodTile = Bitmap.createScaledBitmap(loaded, 640, 224, true);
                }
            }
        }
        return rosewoodTile;
    }

    public static Drawable createPlexiGoldPanel(Context ctx, int radiusDp) {
        Drawable xml = ContextCompat.getDrawable(ctx, R.drawable.bg_plexi_gold);
        return xml != null ? xml : roundedBox(ctx, COL_GOLD, COL_GOLD_DARK, radiusDp, 1);
    }

    public static Drawable createChassisPanel(Context ctx, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#211E1A"), Color.parseColor("#161412")}
        );
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(dp(ctx, 1), COL_GOLD_DARK);
        return d;
    }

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

    public static Drawable createKnobButton(Context ctx) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#2B2825"), Color.parseColor("#11100F")}
        );
        d.setShape(GradientDrawable.OVAL);
        d.setStroke(dp(ctx, 2), COL_GOLD);
        return d;
    }

    public static Drawable createJewelLamp(Context ctx, int coreColor, int ringColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(coreColor);
        d.setStroke(dp(ctx, 2), ringColor);
        return d;
    }

    public static Drawable createUnderlineTab(Context ctx, boolean active, boolean modern) {
        if (!active) {
            GradientDrawable bottomLine = new GradientDrawable();
            bottomLine.setColor(modern ? MOD_BORDER : COL_LINE);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.TRANSPARENT);
            LayerDrawable ld = new LayerDrawable(new Drawable[]{bg, bottomLine});
            ld.setLayerInset(1, 0, dp(ctx, 40), 0, 0);
            return ld;
        }
        GradientDrawable underline = new GradientDrawable();
        underline.setColor(modern ? MOD_ACCENT : COL_GOLD_BRIGHT);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.TRANSPARENT);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{bg, underline});
        ld.setLayerInset(1, dp(ctx, 8), dp(ctx, 39), dp(ctx, 8), 0);
        return ld;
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

    private MarshallTheme() {}
}
