package com.rommat.medusaos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Fascia in basso: posizione "03 / 24", barra di avanzamento e suggerimento. */
public class StripView extends View {
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint h = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint k = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float d;
    private int pos = 0, total = 0;
    private float shown = 0f;

    public StripView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setFocusable(false);
        t.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        t.setTextSize(20 * d);
        t.setColor(0xFFF2E8D6);
        t.setShadowLayer(4 * d, 0, d, 0xCC000000);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setTextSize(11 * d);
        h.setLetterSpacing(0.12f);
        h.setColor(0xFF9C9284);
        k.setStyle(Paint.Style.FILL);
    }

    public void setPosition(int p, int n) {
        pos = p;
        total = n;
        float target = n <= 1 ? 1f : p / (float) (n - 1);
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(shown, target);
        a.setDuration(220);
        a.addUpdateListener(v -> {
            shown = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), ht = getHeight();
        if (total <= 0) return;
        float cy = ht / 2f;
        String num = String.format("%02d", pos + 1);
        String all = " / " + String.format("%02d", total);
        float x = 0;
        c.drawText(num, x, cy + 7 * d, t);
        x += t.measureText(num);
        t.setColor(0xFF9C9284);
        c.drawText(all, x, cy + 7 * d, t);
        t.setColor(0xFFF2E8D6);
        x += t.measureText(all) + 22 * d;

        String hint = "MENU   OPZIONI APP";
        float hw = h.measureText(hint);
        c.drawText(hint, w - hw, cy + 4 * d, h);

        float x1 = w - hw - 22 * d;
        float tw = x1 - x;
        if (tw < 40 * d) return;
        k.setColor(0x33F2E8D6);
        r.set(x, cy - d, x1, cy + d);
        c.drawRoundRect(r, d, d, k);
        float seg = Math.max(34 * d, tw / Math.max(total, 1));
        float sx = x + (tw - seg) * shown;
        k.setColor(0xFFE8722A);
        r.set(sx, cy - 1.5f * d, sx + seg, cy + 1.5f * d);
        c.drawRoundRect(r, 2 * d, 2 * d, k);
    }
}
