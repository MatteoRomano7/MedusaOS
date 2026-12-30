package com.rommat.medusaos;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Pannello a vetro scuro con righe selezionabili col telecomando (menu app, opzioni, ricerca, aggiornamenti). */
public class MenuDialog {

    public interface Action {
        void run(Row row);
    }

    public static class Row {
        public LinearLayout view;
        public TextView label;
        public TextView value;

        public void setValue(String v) {
            value.setText(v);
        }
    }

    private final Activity act;
    private final Dialog dialog;
    private final LinearLayout panel;
    private final LinearLayout list;
    private final TextView title;
    private final TextView message;
    private final float density;

    private int dp(float v) {
        return Math.round(v * density);
    }

    public MenuDialog(Activity a, String titleText, boolean top) {
        act = a;
        density = a.getResources().getDisplayMetrics().density;
        dialog = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0xC20A0807));
        w.setLayout(-1, -1);
        w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (top) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);

        FrameLayout root = new FrameLayout(a);
        panel = new LinearLayout(a);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(26), dp(22), dp(26), dp(18));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF02A2622, 0xF0171310, 0xF20F0D0B});
        g.setCornerRadius(dp(24));
        g.setStroke(dp(1), 0x55FFFFFF);
        panel.setBackground(g);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(580), -2);
        plp.gravity = top ? (Gravity.TOP | Gravity.CENTER_HORIZONTAL) : Gravity.CENTER;
        if (top) plp.topMargin = dp(60);
        root.addView(panel, plp);

        title = new TextView(a);
        title.setText(titleText);
        title.setTextColor(0xFFF2E8D6);
        title.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        panel.addView(title);

        View bar = new View(a);
        bar.setBackgroundColor(0xFFE8722A);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(34), dp(2));
        blp.topMargin = dp(8);
        blp.bottomMargin = dp(10);
        panel.addView(bar, blp);

        message = new TextView(a);
        message.setTextColor(0xFFC9BFAE);
        message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        message.setVisibility(View.GONE);
        message.setLineSpacing(0, 1.12f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.bottomMargin = dp(8);
        panel.addView(message, mlp);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list, new FrameLayout.LayoutParams(-1, -2));
        panel.addView(sv, new LinearLayout.LayoutParams(-1, -2));

        dialog.setContentView(root);
    }

    public void setMessage(String m) {
        message.setText(m);
        message.setVisibility(m == null || m.isEmpty() ? View.GONE : View.VISIBLE);
    }

    public void setTitle(String t) {
        title.setText(t);
    }

    public void header(View v) {
        panel.addView(v, 3, new LinearLayout.LayoutParams(-1, -2));
    }

    public void clear() {
        list.removeAllViews();
    }

    public void focusFirst() {
        View f = list.getChildAt(0);
        if (f != null) f.requestFocus();
    }

    public int count() {
        return list.getChildCount();
    }

    public void setOnDismiss(Runnable r) {
        dialog.setOnDismissListener(d -> r.run());
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }

    public void show() {
        dialog.show();
        View f = list.getChildAt(0);
        if (f != null && f.isFocusable()) f.requestFocus();
    }

    public void dismiss() {
        try {
            dialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    public Row add(String text, String valueText, Action action, boolean closes) {
        return addRow(null, text, valueText, action, closes);
    }

    public Row addApp(Drawable icon, String text, Action action) {
        return addRow(icon, text, null, action, true);
    }

    private Row addRow(Drawable icon, String text, String valueText, final Action action, final boolean closes) {
        final Row r = new Row();
        LinearLayout l = new LinearLayout(act);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(16), 0, dp(16), 0);
        GradientDrawable on = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xE6382E26, 0xE61E1814});
        on.setCornerRadius(dp(14));
        on.setStroke(dp(2), 0xFFE8722A);
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, on);
        sl.addState(new int[]{}, new ColorDrawable(0));
        l.setBackground(sl);
        l.setFocusable(true);
        l.setClickable(true);
        if (icon != null) {
            ImageView iv = new ImageView(act);
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(30), dp(30));
            ilp.rightMargin = dp(14);
            l.addView(iv, ilp);
        }
        r.label = new TextView(act);
        r.label.setText(text);
        r.label.setTextColor(0xFFF2E8D6);
        r.label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        r.label.setSingleLine(true);
        r.label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        l.addView(r.label, new LinearLayout.LayoutParams(0, -2, 1f));
        r.value = new TextView(act);
        r.value.setText(valueText == null ? "" : valueText);
        r.value.setTextColor(0xFFE8722A);
        r.value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        r.value.setSingleLine(true);
        l.addView(r.value);
        r.view = l;
        l.setOnClickListener(v -> {
            if (closes) dismiss();
            if (action != null) action.run(r);
        });
        list.addView(l, new LinearLayout.LayoutParams(-1, dp(52)));
        return r;
    }
}
