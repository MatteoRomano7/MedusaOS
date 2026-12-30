package com.rommat.medusaos;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Card app bassa e lunga con effetto "vetro liquido" (senza blur, che sulla TV
 * costerebbe troppo): corpo traslucido, riflesso speculare in alto, bordo
 * luminoso sfumato. A fuoco: scala, bordo arancione e un riflesso che attraversa la card.
 */
public class AppCardView extends LinearLayout {

    private static final int R = 16;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint key = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path keyPath = new Path();
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final Matrix m = new Matrix();
    private LinearGradient fillIdle, fillSel, rimIdle, sheenShader;
    private final ImageView icon;
    private final TextView label;
    private final TextView sub;
    private final float density;
    private float sheenPos = 2f; // >1 = fuori, a riposo
    private ValueAnimator sheenAnim;
    private int lastW, lastH;

    public AppCardView(Context c, int iconPx, float labelSp) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(false);
        setPadding(dp(14), dp(8), dp(16), dp(8));

        rim.setStyle(Paint.Style.STROKE);
        glow.setStyle(Paint.Style.STROKE);

        icon = new ImageView(c);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // targhetta uniforme: tutte le icone sembrano della stessa famiglia
        GradientDrawable plate = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF26211C, 0xFF14110E});
        plate.setCornerRadius(dp(12));
        plate.setStroke(Math.max(1, dp(1)), 0x66F2E8D6);
        icon.setBackground(plate);
        icon.setPadding(dp(6), dp(6), dp(6), dp(6));
        key.setStyle(Paint.Style.STROKE);
        key.setStrokeJoin(Paint.Join.MITER);
        key.setStrokeCap(Paint.Cap.SQUARE);
        key.setStrokeWidth(Math.max(1.5f, dp(1.6f)));
        key.setColor(0xDDF2E8D6);
        float a = dp(2.4f);
        keyPath.moveTo(0, a * 5.5f); keyPath.lineTo(0, 0); keyPath.lineTo(a * 5.5f, 0);
        keyPath.moveTo(a * 2.2f, a * 4f); keyPath.lineTo(a * 2.2f, a * 2.2f); keyPath.lineTo(a * 4f, a * 2.2f);
        addView(icon, new LayoutParams(iconPx, iconPx));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = dp(12);
        addView(col, clp);

        label = new TextView(c);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER_VERTICAL);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp);
        label.setTextColor(0xFFC9BFAE);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setShadowLayer(dp(3), 0, dp(1), 0xAA000000);
        col.addView(label, new LayoutParams(-1, -2));

        sub = new TextView(c);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
        sub.setLetterSpacing(0.14f);
        sub.setTextColor(0xFF9C9284);
        sub.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LayoutParams slp = new LayoutParams(-1, -2);
        slp.topMargin = dp(1);
        col.addView(sub, slp);
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    public void setApp(String name, String category, Drawable d) {
        icon.setImageDrawable(d);
        label.setText(name);
        sub.setText(category == null ? "" : category.toUpperCase(java.util.Locale.ITALIAN));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        // corpo vetro: schiarito in alto, quasi trasparente in basso
        fillIdle = new LinearGradient(0, 0, 0, h,
                new int[]{0x40FFF4E2, 0x14FFF4E2, 0x2A000000}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        fillSel = new LinearGradient(0, 0, 0, h,
                new int[]{0x66FFE6C4, 0x30FFC890, 0x40E8722A}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        // bordo: luce forte in alto a sinistra, quasi niente in basso
        rimIdle = new LinearGradient(0, 0, w * 0.6f, h,
                new int[]{0xAAFFFFFF, 0x22FFFFFF, 0x55FFFFFF}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        // fascia diagonale del riflesso
        sheenShader = new LinearGradient(0, 0, dp(90), 0,
                new int[]{0x00FFFFFF, 0x55FFF1DC, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        float r = dp(R);
        clip.reset();
        clip.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW);
    }

    @Override
    public void setSelected(boolean selected) {
        super.setSelected(selected);
        animate().cancel();
        animate()
                .scaleX(selected ? 1.08f : 1f)
                .scaleY(selected ? 1.08f : 1f)
                .setDuration(200)
                .setInterpolator(new DecelerateInterpolator(2.4f))
                .start();
        label.setTextColor(selected ? 0xFFFFF4E2 : 0xFFC9BFAE);
        sub.setTextColor(selected ? 0xFFE8722A : 0xFF9C9284);
        if (sheenAnim != null) sheenAnim.cancel();
        if (selected) {
            sheenAnim = ValueAnimator.ofFloat(-0.3f, 1.2f);
            sheenAnim.setDuration(650);
            sheenAnim.setStartDelay(60);
            sheenAnim.setInterpolator(new DecelerateInterpolator(1.4f));
            sheenAnim.addUpdateListener(a -> {
                sheenPos = (float) a.getAnimatedValue();
                invalidate();
            });
            sheenAnim.start();
        } else {
            sheenPos = 2f;
        }
        invalidate();
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        setSelected(gainFocus);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        final int w = getWidth(), h = getHeight();
        final boolean sel = isSelected() || isFocused();
        final float r = dp(R);

        // base scura leggera: il vetro lascia vedere Medusa dietro
        fill.setShader(null);
        fill.setColor(sel ? 0x66140F0C : 0x55100C0A);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, r, r, fill);
        // corpo vetro
        fill.setShader(sel ? fillSel : fillIdle);
        canvas.drawRoundRect(rect, r, r, fill);
        fill.setShader(null);

        // riflesso speculare sul bordo alto
        fill.setColor(sel ? 0x55FFFFFF : 0x33FFFFFF);
        rect.set(r, dp(1.5f), w - r, dp(3));
        canvas.drawRoundRect(rect, dp(1), dp(1), fill);

        // alone arancione a fuoco
        if (sel) {
            rect.set(dp(1), dp(1), w - dp(1), h - dp(1));
            glow.setColor(0x33E8722A);
            glow.setStrokeWidth(dp(7));
            canvas.drawRoundRect(rect, r + dp(2), r + dp(2), glow);
        }

        // bordo
        rect.set(dp(0.75f), dp(0.75f), w - dp(0.75f), h - dp(0.75f));
        if (sel) {
            rim.setShader(null);
            rim.setColor(0xFFE8722A);
            rim.setStrokeWidth(dp(2));
        } else {
            rim.setShader(rimIdle);
            rim.setStrokeWidth(dp(1));
        }
        canvas.drawRoundRect(rect, r, r, rim);

        super.dispatchDraw(canvas);

        // angoli a greca sulla card a fuoco (disegnati con un solo path)
        if (sel) {
            int sv = canvas.save();
            canvas.translate(dp(6), dp(6));
            canvas.drawPath(keyPath, key);
            canvas.restoreToCount(sv);
            sv = canvas.save();
            canvas.rotate(180, w / 2f, h / 2f);
            canvas.translate(dp(6), dp(6));
            canvas.drawPath(keyPath, key);
            canvas.restoreToCount(sv);
        }

        // riflesso che attraversa la card (solo durante l'animazione)
        if (sel && sheenPos > -0.25f && sheenPos < 1.15f && sheenShader != null) {
            int save = canvas.save();
            canvas.clipPath(clip);
            m.setTranslate(sheenPos * (w + dp(90)) - dp(90), 0);
            m.postSkew(-0.35f, 0, w / 2f, h / 2f);
            sheenShader.setLocalMatrix(m);
            sheen.setShader(sheenShader);
            canvas.drawRect(0, 0, w, h, sheen);
            canvas.restoreToCount(save);
        }
    }
}
