package com.rommat.medusaos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Icone meteo disegnate a mano (nessuna risorsa, nessun emoji). */
public class WeatherIconView extends View {
    public static final int SUN = 0, PARTLY = 1, CLOUD = 2, FOG = 3, RAIN = 4, SNOW = 5, STORM = 6;
    private int type = CLOUD;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public WeatherIconView(Context c) {
        super(c);
    }

    public void setType(int t) {
        type = t;
        invalidate();
    }

    public static int fromCode(int c) {
        if (c == 0 || c == 1) return SUN;
        if (c == 2) return PARTLY;
        if (c == 3) return CLOUD;
        if (c == 45 || c == 48) return FOG;
        if ((c >= 51 && c <= 67) || (c >= 80 && c <= 82)) return RAIN;
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return SNOW;
        if (c >= 95) return STORM;
        return CLOUD;
    }

    public static String describe(int c) {
        if (c == 0) return "Sereno";
        if (c == 1) return "Quasi sereno";
        if (c == 2) return "Poco nuvoloso";
        if (c == 3) return "Coperto";
        if (c == 45 || c == 48) return "Nebbia";
        if (c >= 51 && c <= 57) return "Pioggerella";
        if (c >= 61 && c <= 67) return "Pioggia";
        if (c >= 71 && c <= 77) return "Neve";
        if (c >= 80 && c <= 82) return "Rovesci";
        if (c == 85 || c == 86) return "Neve a tratti";
        if (c >= 95) return "Temporale";
        return "Variabile";
    }

    private void cloud(Canvas cv, float cx, float cy, float s, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        cv.drawCircle(cx - 0.55f * s, cy + 0.12f * s, 0.38f * s, p);
        cv.drawCircle(cx - 0.05f * s, cy - 0.12f * s, 0.52f * s, p);
        cv.drawCircle(cx + 0.55f * s, cy + 0.1f * s, 0.4f * s, p);
        cv.drawRoundRect(cx - 0.93f * s, cy + 0.1f * s, cx + 0.95f * s, cy + 0.5f * s, 0.2f * s, 0.2f * s, p);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float u = Math.min(w, h);
        float cx = w / 2f, cy = h / 2f;
        final int cream = 0xFFE9DEC9, orange = 0xFFE8722A, blue = 0xFF8FB4D9;
        switch (type) {
            case SUN:
                drawSun(cv, cx, cy, u * 0.2f, u, orange);
                break;
            case PARTLY:
                drawSun(cv, cx - u * 0.12f, cy - u * 0.14f, u * 0.14f, u * 0.8f, orange);
                cloud(cv, cx + u * 0.05f, cy + u * 0.12f, u * 0.3f, cream);
                break;
            case CLOUD:
                cloud(cv, cx, cy, u * 0.34f, cream);
                break;
            case FOG:
                cloud(cv, cx, cy - u * 0.12f, u * 0.28f, 0xFFB9AE9B);
                p.setColor(cream);
                p.setStrokeWidth(u * 0.06f);
                p.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 2; i++) {
                    float y = cy + u * (0.22f + i * 0.13f);
                    cv.drawLine(cx - u * 0.3f, y, cx + u * 0.3f, y, p);
                }
                break;
            case RAIN:
            case STORM:
                cloud(cv, cx, cy - u * 0.14f, u * 0.28f, type == STORM ? 0xFFB9AE9B : cream);
                if (type == STORM) {
                    path.reset();
                    path.moveTo(cx + u * 0.04f, cy + u * 0.06f);
                    path.lineTo(cx - u * 0.1f, cy + u * 0.3f);
                    path.lineTo(cx, cy + u * 0.3f);
                    path.lineTo(cx - u * 0.06f, cy + u * 0.5f);
                    path.lineTo(cx + u * 0.14f, cy + u * 0.22f);
                    path.lineTo(cx + u * 0.04f, cy + u * 0.22f);
                    path.close();
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(orange);
                    cv.drawPath(path, p);
                } else {
                    p.setColor(blue);
                    p.setStrokeWidth(u * 0.055f);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    for (int i = -1; i <= 1; i++) {
                        float x = cx + i * u * 0.22f;
                        cv.drawLine(x + u * 0.03f, cy + u * 0.2f, x - u * 0.03f, cy + u * 0.34f, p);
                    }
                }
                break;
            case SNOW:
                cloud(cv, cx, cy - u * 0.14f, u * 0.28f, cream);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                for (int i = -1; i <= 1; i++) {
                    cv.drawCircle(cx + i * u * 0.22f, cy + u * 0.3f + (i == 0 ? u * 0.06f : 0), u * 0.045f, p);
                }
                break;
        }
    }

    private void drawSun(Canvas cv, float cx, float cy, float r, float u, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        cv.drawCircle(cx, cy, r, p);
        p.setStrokeWidth(u * 0.045f);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            cv.drawLine(cx + c * r * 1.55f, cy + s * r * 1.55f, cx + c * r * 2.0f, cy + s * r * 2.0f, p);
        }
    }
}
