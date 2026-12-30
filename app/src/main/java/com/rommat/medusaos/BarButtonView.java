package com.rommat.medusaos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Pulsante della barra in alto a destra (stile centro di controllo Apple TV):
 * pillola scura con icona + etichetta; a fuoco diventa bianca con testo nero.
 */
public class BarButtonView extends LinearLayout {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final GlyphView glyph;
    private final TextView label;
    private final float density;
    private boolean badge;

    public BarButtonView(Context c, int glyphType, String text) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);
        setWillNotDraw(false);
        setClipChildren(false);
        setPadding(dp(13), dp(8), dp(13), dp(8));

        fill.setStyle(Paint.Style.FILL);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(dp(1));

        glyph = new GlyphView(c, glyphType);
        LayoutParams glp = new LayoutParams(dp(15), dp(15));
        addView(glyph, glp);

        label = new TextView(c);
        label.setText(text);
        label.setTextSize(11.5f);
        label.setSingleLine(true);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setTextColor(0xFFE8DECC);
        label.setVisibility(GONE);
        addView(label, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    public void setBadge(boolean b) {
        badge = b;
        invalidate();
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        animate().cancel();
        animate()
                .scaleX(gainFocus ? 1.07f : 1f)
                .scaleY(gainFocus ? 1.07f : 1f)
                .setDuration(160)
                .setInterpolator(new DecelerateInterpolator(2.2f))
                .start();
        int fg = gainFocus ? 0xFF000000 : 0xFFE8DECC;
        label.setTextColor(fg);
        label.setVisibility(gainFocus ? VISIBLE : GONE);
        ((LayoutParams) glyph.getLayoutParams()).rightMargin = gainFocus ? dp(6) : 0;
        glyph.requestLayout();
        glyph.setGlyphColor(fg);
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        rect.set(0, 0, getWidth(), getHeight());
        float r = getHeight() / 2f;
        if (isFocused()) {
            fill.setColor(0xFFECE0CC);
            canvas.drawRoundRect(rect, r, r, fill);
        } else {
            fill.setColor(0xE6141210);
            canvas.drawRoundRect(rect, r, r, fill);
            edge.setColor(0x26FFFFFF);
            canvas.drawRoundRect(rect, r, r, edge);
        }
        super.dispatchDraw(canvas);
        if (badge) {
            fill.setColor(0xFFE8722A);
            canvas.drawCircle(getWidth() - dp(5), dp(5), dp(5), fill);
        }
    }
}
