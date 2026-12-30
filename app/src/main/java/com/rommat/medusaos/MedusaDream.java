package com.rommat.medusaos;

import android.animation.ObjectAnimator;
import android.graphics.Typeface;
import android.service.dreams.DreamService;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Salvaschermo: Medusa che respira lentamente con l'ora, che cambia posizione ogni minuto. */
public class MedusaDream extends DreamService {

    private TextView clock;
    private ObjectAnimator zoom;
    private final android.os.Handler h = new android.os.Handler();
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.ITALIAN);
    private int step;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            clock.setText(fmt.format(new Date()));
            float d = getResources().getDisplayMetrics().density;
            int[][] spots = {{60, 60}, {60, 560}, {120, 330}, {40, 450}};
            int[] s = spots[step++ % spots.length];
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) clock.getLayoutParams();
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.leftMargin = Math.round(s[0] * d);
            lp.topMargin = Math.round(s[1] * d * 0.6f);
            clock.setLayoutParams(lp);
            h.postDelayed(this, 60000);
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0E0C0B);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setImageResource(R.drawable.medusa_bg);
        root.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        clock = new TextView(this);
        clock.setTextColor(0xFFF2E8D6);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64);
        clock.setShadowLayer(12, 0, 2, 0xCC000000);
        root.addView(clock, new FrameLayout.LayoutParams(-2, -2));
        setContentView(root);
        zoom = ObjectAnimator.ofFloat(iv, "scaleX", 1f, 1.07f);
        zoom.setDuration(40000);
        zoom.setRepeatMode(ObjectAnimator.REVERSE);
        zoom.setRepeatCount(ObjectAnimator.INFINITE);
        zoom.setInterpolator(new LinearInterpolator());
        ObjectAnimator zy = ObjectAnimator.ofFloat(iv, "scaleY", 1f, 1.07f);
        zy.setDuration(40000);
        zy.setRepeatMode(ObjectAnimator.REVERSE);
        zy.setRepeatCount(ObjectAnimator.INFINITE);
        zy.setInterpolator(new LinearInterpolator());
        zoom.start();
        zy.start();
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        h.post(tick);
    }

    @Override
    public void onDreamingStopped() {
        super.onDreamingStopped();
        h.removeCallbacks(tick);
        if (zoom != null) zoom.cancel();
    }
}
