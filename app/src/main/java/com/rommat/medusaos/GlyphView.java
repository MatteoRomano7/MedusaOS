package com.rommat.medusaos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Icone vettoriali per la barra impostazioni: ingranaggio, Bluetooth, HDMI, Wi-Fi. */
public class GlyphView extends View {

    public static final int GEAR = 0;
    public static final int BLUETOOTH = 1;
    public static final int HDMI = 2;
    public static final int WIFI = 3;
    public static final int SEARCH = 4;
    public static final int SLIDERS = 5;

    private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fl = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int type = GEAR;
    private int color = 0xFFE8E8E8;

    public GlyphView(Context c, int type) {
        super(c);
        this.type = type;
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeCap(Paint.Cap.ROUND);
        st.setStrokeJoin(Paint.Join.ROUND);
        fl.setStyle(Paint.Style.FILL);
    }

    public void setGlyphColor(int c) {
        if (color != c) {
            color = c;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int s = Math.min(MeasureSpec.getSize(wSpec), MeasureSpec.getSize(hSpec));
        if (s == 0) s = 40;
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float s = Math.min(getWidth(), getHeight());
        if (s <= 0) return;
        float ox = (getWidth() - s) / 2f;
        float oy = (getHeight() - s) / 2f;
        st.setColor(color);
        fl.setColor(color);
        switch (type) {
            case GEAR:
                drawGear(canvas, ox, oy, s);
                break;
            case BLUETOOTH:
                drawBluetooth(canvas, ox, oy, s);
                break;
            case HDMI:
                drawHdmi(canvas, ox, oy, s);
                break;
            case WIFI:
                drawWifi(canvas, ox, oy, s);
                break;
            case SEARCH:
                drawSearch(canvas, ox, oy, s);
                break;
            case SLIDERS:
                drawSliders(canvas, ox, oy, s);
                break;
        }
    }

    private void drawGear(Canvas canvas, float ox, float oy, float s) {
        float cx = ox + s * 0.5f;
        float cy = oy + s * 0.5f;
        st.setStrokeWidth(s * 0.095f);
        // corpo dell'ingranaggio
        canvas.drawCircle(cx, cy, s * 0.245f, st);
        canvas.drawCircle(cx, cy, s * 0.065f, fl);
        // 8 denti
        float r0 = s * 0.30f;
        float r1 = s * 0.44f;
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45);
            float dx = (float) Math.cos(a);
            float dy = (float) Math.sin(a);
            canvas.drawLine(cx + dx * r0, cy + dy * r0, cx + dx * r1, cy + dy * r1, st);
        }
    }

    private void drawBluetooth(Canvas canvas, float ox, float oy, float s) {
        st.setStrokeWidth(s * 0.09f);
        float u = s / 24f;
        path.reset();
        path.moveTo(ox + 7 * u, oy + 7 * u);
        path.lineTo(ox + 17 * u, oy + 17 * u);
        path.lineTo(ox + 12 * u, oy + 22 * u);
        path.lineTo(ox + 12 * u, oy + 2 * u);
        path.lineTo(ox + 17 * u, oy + 7 * u);
        path.lineTo(ox + 7 * u, oy + 17 * u);
        canvas.drawPath(path, st);
    }

    private void drawHdmi(Canvas canvas, float ox, float oy, float s) {
        float u = s / 24f;
        st.setStrokeWidth(s * 0.085f);
        path.reset();
        // presa trapezoidale
        path.moveTo(ox + 2.6f * u, oy + 7.5f * u);
        path.lineTo(ox + 21.4f * u, oy + 7.5f * u);
        path.lineTo(ox + 21.4f * u, oy + 13.6f * u);
        path.lineTo(ox + 18.6f * u, oy + 16.5f * u);
        path.lineTo(ox + 5.4f * u, oy + 16.5f * u);
        path.lineTo(ox + 2.6f * u, oy + 13.6f * u);
        path.close();
        canvas.drawPath(path, st);
        // contatti
        rect.set(ox + 6.4f * u, oy + 10.8f * u, ox + 17.6f * u, oy + 12.6f * u);
        canvas.drawRoundRect(rect, 0.6f * u, 0.6f * u, fl);
    }

    private void drawWifi(Canvas canvas, float ox, float oy, float s) {
        float cx = ox + s * 0.5f;
        float cy = oy + s * 0.80f;
        st.setStrokeWidth(s * 0.088f);
        float[] radii = {s * 0.42f, s * 0.27f, s * 0.13f};
        for (float r : radii) {
            rect.set(cx - r, cy - r, cx + r, cy + r);
            canvas.drawArc(rect, 225f, 90f, false, st);
        }
        canvas.drawCircle(cx, cy, s * 0.055f, fl);
    }

    private void drawSearch(Canvas canvas, float ox, float oy, float s) {
        st.setStrokeWidth(s * 0.10f);
        canvas.drawCircle(ox + s * 0.43f, oy + s * 0.43f, s * 0.27f, st);
        canvas.drawLine(ox + s * 0.63f, oy + s * 0.63f, ox + s * 0.88f, oy + s * 0.88f, st);
    }

    private void drawSliders(Canvas canvas, float ox, float oy, float s) {
        st.setStrokeWidth(s * 0.085f);
        float[] ys = {0.25f, 0.5f, 0.75f};
        float[] ks = {0.65f, 0.32f, 0.58f};
        for (int i = 0; i < 3; i++) {
            float y = oy + s * ys[i];
            canvas.drawLine(ox + s * 0.1f, y, ox + s * 0.9f, y, st);
            fl.setColor(color);
            canvas.drawCircle(ox + s * ks[i], y, s * 0.115f, fl);
        }
    }
}
