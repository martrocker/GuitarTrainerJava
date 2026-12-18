package com.guitartrainer.app;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * Lightweight wrapping ViewGroup for note strips, chord chips, and 14-day calendar badges.
 */
public final class FlowLayout extends ViewGroup {

    private final int hGap;
    private final int vGap;

    public FlowLayout(Context context, int hGapPx, int vGapPx) {
        super(context);
        this.hGap = hGapPx;
        this.vGap = vGapPx;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int maxWidth = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
                ? Integer.MAX_VALUE
                : MeasureSpec.getSize(widthMeasureSpec);
        int avail = Math.max(0, maxWidth - getPaddingLeft() - getPaddingRight());

        int x = 0;
        int y = getPaddingTop();
        int rowHeight = 0;

        int childWidthSpec = MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST);
        int childHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            child.measure(childWidthSpec, childHeightSpec);
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            if (x > 0 && x + cw > avail) {
                x = 0;
                y += rowHeight + vGap;
                rowHeight = 0;
            }
            x += cw + hGap;
            if (ch > rowHeight) rowHeight = ch;
        }

        int totalHeight = y + rowHeight + getPaddingBottom();
        setMeasuredDimension(resolveSize(maxWidth, widthMeasureSpec), resolveSize(totalHeight, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int avail = (r - l) - getPaddingLeft() - getPaddingRight();
        int x = getPaddingLeft();
        int y = getPaddingTop();
        int rowHeight = 0;

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            if (x > getPaddingLeft() && (x - getPaddingLeft()) + cw > avail) {
                x = getPaddingLeft();
                y += rowHeight + vGap;
                rowHeight = 0;
            }
            child.layout(x, y, x + cw, y + ch);
            x += cw + hGap;
            if (ch > rowHeight) rowHeight = ch;
        }
    }
}
