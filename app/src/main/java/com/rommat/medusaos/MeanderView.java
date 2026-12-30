package com.rommat.medusaos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.view.View;

/** Greca greca sottile, disegnata una sola volta in una bitmap: costo zero durante lo scroll. */
public class MeanderView extends View {
    private Bitmap bmp;
    private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);

    public MeanderView(Context c) {
        super(c);
        setFocusable(false);
        setWillNotDraw(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w <= 0 || h <= 0) return;
        if (bmp != null) bmp.recycle();
        bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, h / 11f));
        p.setStrokeJoin(Paint.Join.MITER);
        p.setColor(0xFFE8722A);
        float u = h;           // un modulo di greca = altezza
        float y0 = h * 0.08f, y1 = h * 0.92f;
        Path path = new Path();
        for (float x = 0; x < w; x += u * 1.35f) {
            float a = x, s = u * 0.22f;
            path.moveTo(a, y1);
            path.lineTo(a, y0);
            path.lineTo(a + u * 0.88f, y0);
            path.lineTo(a + u * 0.88f, y1 - s * 1.3f);
            path.lineTo(a + s * 1.6f, y1 - s * 1.3f);
            path.lineTo(a + s * 1.6f, y0 + s * 1.6f);
            path.lineTo(a + u * 0.88f - s * 1.5f, y0 + s * 1.6f);
            path.lineTo(a + u * 0.88f - s * 1.5f, y1);
            path.lineTo(a + u * 1.35f, y1);
        }
        c.drawPath(path, p);
        // dissolvenza ai due lati e verso destra (non pesa sul viso di Medusa)
        Paint m = new Paint();
        m.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        m.setShader(new LinearGradient(0, 0, w, 0,
                new int[]{0x00000000, 0xFF000000, 0xAA000000, 0x00000000},
                new float[]{0f, 0.10f, 0.45f, 0.92f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, m);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (bmp != null) {
            bp.setAlpha(110);
            canvas.drawBitmap(bmp, 0, 0, bp);
        }
    }
}
