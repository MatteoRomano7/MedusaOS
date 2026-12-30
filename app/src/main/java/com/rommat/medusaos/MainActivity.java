package com.rommat.medusaos;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * MedusaOS — launcher Home per Android TV.
 * Sfondo con Medusa scura, riga di card app a scorrimento orizzontale in basso,
 * intestazione con marca a sinistra, data/ora al centro e barra impostazioni a destra.
 */
public class MainActivity extends Activity {

    private static class AppEntry {
        String pkg;
        String label;
        ComponentName cn;
        Intent launchIntent;
        android.graphics.drawable.Drawable icon;
        String cat;
    }

    private LinearLayout grid;
    private CardRow scroll;
    private StripView strip;
    private ImageView bg;
    private TextView clock;
    private TextView dateView;
    private TextView wxCity, wxTemp, wxDesc, wxFeel;
    private WeatherIconView wxIcon;
    private final TextView[] dayName = new TextView[3], dayMax = new TextView[3], dayMin = new TextView[3];
    private final WeatherIconView[] dayIcon = new WeatherIconView[3];
    private TextView sysNet, sysRam, sysDisk, resumeName, ramHint;
    private ImageView resumeIcon;
    private long lastWx;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.ITALIAN);
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE d MMM", Locale.ITALIAN);
    private String focusPkg;
    private String lastSig = "";
    private boolean introDone;
    private float density;
    private BarButtonView bOpts;
    private LinearLayout wxCardV, resumeCardV, sysRowV;
    private volatile List<AppEntry> allApps = new ArrayList<>();
    private Updater.Info pendingUpdate;
    private final Runnable refreshRun = this::refreshApps;
    private final BroadcastReceiver pkgRx = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            ui.removeCallbacks(refreshRun);
            ui.postDelayed(refreshRun, 800);
        }
    };
    private final BroadcastReceiver instRx = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, -1);
            if (st == android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent in = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (in != null) {
                    in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        startActivity(in);
                    } catch (Exception ex) {
                        Toast.makeText(MainActivity.this, "Installazione non avviabile", Toast.LENGTH_LONG).show();
                    }
                }
            } else if (st != android.content.pm.PackageInstaller.STATUS_SUCCESS) {
                Toast.makeText(MainActivity.this, "Aggiornamento non riuscito: "
                        + i.getStringExtra(android.content.pm.PackageInstaller.EXTRA_STATUS_MESSAGE), Toast.LENGTH_LONG).show();
            }
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tick();
            ui.postDelayed(this, 10000);
        }
    };

    private int dp(float v) {
        return Math.round(v * density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setClipChildren(false);

        // sfondo: Medusa scura, gia' sfumata per dare contrasto a testi e card
        bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImageResource(R.drawable.medusa_bg);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        // ================= INTESTAZIONE =================
        // sinistra: MedusaOS con la M arancione
        TextView brand = new TextView(this);
        android.text.SpannableString bs = new android.text.SpannableString("MedusaOS");
        bs.setSpan(new android.text.style.ForegroundColorSpan(0xFFE8722A), 0, 1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        bs.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, 1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        brand.setText(bs);
        brand.setTextColor(0xFFF2E8D6);
        brand.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        brand.setShadowLayer(dp(5), 0, dp(1), 0xCC000000);
        FrameLayout.LayoutParams brlp = new FrameLayout.LayoutParams(-2, -2);
        brlp.gravity = Gravity.TOP | Gravity.START;
        brlp.leftMargin = dp(34);
        brlp.topMargin = dp(22);
        root.addView(brand, brlp);

        // centro: data e ora
        LinearLayout clockCol = new LinearLayout(this);
        clockCol.setOrientation(LinearLayout.VERTICAL);
        clockCol.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams cclp = new FrameLayout.LayoutParams(-2, -2);
        cclp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        cclp.topMargin = dp(10);
        root.addView(clockCol, cclp);

        dateView = new TextView(this);
        dateView.setTextColor(0xFFC9BFAE);
        dateView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        dateView.setLetterSpacing(0.09f);
        dateView.setGravity(Gravity.CENTER);
        dateView.setShadowLayer(dp(4), 0, dp(1), 0xCC000000);
        clockCol.addView(dateView);

        clock = new TextView(this);
        clock.setTextColor(0xFFF2E8D6);
        clock.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 42);
        clock.setGravity(Gravity.CENTER);
        clock.setShadowLayer(dp(5), 0, dp(1), 0xCC000000);
        clockCol.addView(clock);

        // destra: barra impostazioni
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-2, dp(42));
        blp.gravity = Gravity.TOP | Gravity.END;
        blp.rightMargin = dp(30);
        blp.topMargin = dp(24);
        root.addView(bar, blp);

        BarButtonView bSearch = new BarButtonView(this, GlyphView.SEARCH, "Cerca");
        BarButtonView bSettings = new BarButtonView(this, GlyphView.GEAR, "Impostazioni");
        BarButtonView bBt = new BarButtonView(this, GlyphView.BLUETOOTH, "Bluetooth");
        BarButtonView bHdmi = new BarButtonView(this, GlyphView.HDMI, "HDMI");
        BarButtonView bWifi = new BarButtonView(this, GlyphView.WIFI, "Wi-Fi");
        bOpts = new BarButtonView(this, GlyphView.SLIDERS, "MedusaOS");

        bSearch.setOnClickListener(v -> openSearch());
        bSettings.setOnClickListener(v -> openIntent(new Intent(Settings.ACTION_SETTINGS)));
        bBt.setOnClickListener(v -> openBluetooth());
        bHdmi.setOnClickListener(v -> openHdmi());
        bWifi.setOnClickListener(v -> openIntent(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        bOpts.setOnClickListener(v -> openOptions());

        addBarButton(bar, bSearch, 0);
        addBarButton(bar, bSettings, dp(5));
        addBarButton(bar, bBt, dp(5));
        addBarButton(bar, bHdmi, dp(5));
        addBarButton(bar, bWifi, dp(5));
        addBarButton(bar, bOpts, dp(5));

        // ================= WIDGET RAPIDI (meteo + sistema) =================
        LinearLayout widgets = new LinearLayout(this);
        widgets.setOrientation(LinearLayout.VERTICAL);
        widgets.setClipChildren(false);
        FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(-2, -2);
        wlp.gravity = Gravity.BOTTOM | Gravity.START;
        wlp.leftMargin = dp(34);
        wlp.bottomMargin = dp(172);
        root.addView(widgets, wlp);

        // --- meteo ---
        LinearLayout wx = glassCard(dp(16));
        wx.setOrientation(LinearLayout.HORIZONTAL);
        wx.setGravity(Gravity.CENTER_VERTICAL);
        widgets.addView(wx, new LinearLayout.LayoutParams(dp(400), dp(122)));
        clickable(wx, () -> { lastWx = 0; refreshWeather(); Toast.makeText(this, "Meteo aggiornato", Toast.LENGTH_SHORT).show(); });

        LinearLayout wxNow = new LinearLayout(this);
        wxNow.setOrientation(LinearLayout.VERTICAL);
        wx.addView(wxNow, new LinearLayout.LayoutParams(dp(150), -2));
        wxCity = smallLabel("METEO");
        wxCity.setSingleLine(true);
        wxCity.setEllipsize(android.text.TextUtils.TruncateAt.END);
        wxCity.setMaxWidth(dp(230));
        wxNow.addView(wxCity);
        LinearLayout nowRow = new LinearLayout(this);
        nowRow.setGravity(Gravity.CENTER_VERTICAL);
        wxNow.addView(nowRow);
        wxIcon = new WeatherIconView(this);
        nowRow.addView(wxIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));
        wxTemp = new TextView(this);
        wxTemp.setText("--\u00B0");
        wxTemp.setTextColor(0xFFF2E8D6);
        wxTemp.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        wxTemp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(-2, -2);
        tlp2.leftMargin = dp(8);
        nowRow.addView(wxTemp, tlp2);
        wxDesc = new TextView(this);
        wxDesc.setTextColor(0xFFC9BFAE);
        wxDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        wxDesc.setSingleLine(true);
        wxNow.addView(wxDesc);
        wxFeel = new TextView(this);
        wxFeel.setTextColor(0xFF9C9284);
        wxFeel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        wxNow.addView(wxFeel);

        View sep = new View(this);
        sep.setBackgroundColor(0x22FFFFFF);
        LinearLayout.LayoutParams seplp = new LinearLayout.LayoutParams(dp(1), dp(88));
        seplp.leftMargin = dp(6);
        seplp.rightMargin = dp(14);
        wx.addView(sep, seplp);

        for (int i = 0; i < 3; i++) {
            LinearLayout day = new LinearLayout(this);
            day.setOrientation(LinearLayout.VERTICAL);
            day.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView dn = smallLabel("--");
            dn.setGravity(Gravity.CENTER);
            day.addView(dn);
            WeatherIconView di = new WeatherIconView(this);
            LinearLayout.LayoutParams dilp = new LinearLayout.LayoutParams(dp(34), dp(34));
            dilp.topMargin = dp(2);
            day.addView(di, dilp);
            TextView dt = new TextView(this);
            dt.setTextColor(0xFFF2E8D6);
            dt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            dt.setGravity(Gravity.CENTER);
            day.addView(dt);
            TextView dl = new TextView(this);
            dl.setTextColor(0xFF9C9284);
            dl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            dl.setGravity(Gravity.CENTER);
            day.addView(dl);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(58), -2);
            wx.addView(day, dlp);
            dayName[i] = dn;
            dayIcon[i] = di;
            dayMax[i] = dt;
            dayMin[i] = dl;
        }

        // --- riprendi ---
        LinearLayout resume = glassCard(dp(14));
        resume.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(400), dp(64));
        rlp.topMargin = dp(8);
        widgets.addView(resume, rlp);
        resumeIcon = new ImageView(this);
        resumeIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        resume.addView(resumeIcon, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout rcol = new LinearLayout(this);
        rcol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rclp = new LinearLayout.LayoutParams(0, -2, 1f);
        rclp.leftMargin = dp(14);
        resume.addView(rcol, rclp);
        rcol.addView(smallLabel("RIPRENDI"));
        resumeName = new TextView(this);
        resumeName.setTextColor(0xFFF2E8D6);
        resumeName.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        resumeName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        resumeName.setSingleLine(true);
        resumeName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        rcol.addView(resumeName);
        TextView play = new TextView(this);
        play.setText("\u25B6");
        play.setTextColor(0xFFF2E8D6);
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        resume.addView(play);
        clickable(resume, this::resumeLast);

        // --- riga: sistema + memoria ---
        LinearLayout row = glassCard(dp(0));
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        LinearLayout.LayoutParams rowlp = new LinearLayout.LayoutParams(dp(400), dp(88));
        rowlp.topMargin = dp(8);
        widgets.addView(row, rowlp);

        LinearLayout sysCard = plainCard(dp(14));
        sysCard.setOrientation(LinearLayout.VERTICAL);
        sysCard.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(sysCard, new LinearLayout.LayoutParams(0, -1, 1f));
        sysCard.addView(smallLabel("SISTEMA"));
        sysNet = sysRow(sysCard, "Rete");
        sysDisk = sysRow(sysCard, "Spazio");
        clickable(sysCard, () -> openIntent(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)));

        LinearLayout ramCard = plainCard(dp(14));
        ramCard.setOrientation(LinearLayout.VERTICAL);
        ramCard.setGravity(Gravity.CENTER_VERTICAL);
        View rsep = new View(this);
        rsep.setBackgroundColor(0x33F2E8D6);
        LinearLayout.LayoutParams rseplp = new LinearLayout.LayoutParams(dp(1), -1);
        rseplp.topMargin = dp(16);
        rseplp.bottomMargin = dp(16);
        row.addView(rsep, rseplp);
        row.addView(ramCard, new LinearLayout.LayoutParams(0, -1, 1f));
        ramCard.addView(smallLabel("MEMORIA"));
        sysRam = new TextView(this);
        sysRam.setTextColor(0xFFF2E8D6);
        sysRam.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        sysRam.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        sysRam.setSingleLine(true);
        ramCard.addView(sysRam);
        ramHint = new TextView(this);
        ramHint.setText("OK per liberare");
        ramHint.setTextColor(0xFFB3A896);
        ramHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        ramCard.addView(ramHint);
        clickable(ramCard, this::freeMemory);


        // ================= RIGA DI CARD (scroll orizzontale) =================
        scroll = new CardRow(this);
        scroll.setPadding(dp(26), dp(20), dp(26), dp(20));
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, dp(120));
        slp.gravity = Gravity.BOTTOM;
        slp.bottomMargin = dp(52);
        root.addView(scroll, slp);

        MeanderView meander = new MeanderView(this);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(dp(560), dp(7));
        mlp.gravity = Gravity.BOTTOM | Gravity.START;
        mlp.leftMargin = dp(34);
        mlp.bottomMargin = dp(161);
        root.addView(meander, mlp);

        strip = new StripView(this);
        FrameLayout.LayoutParams stlp = new FrameLayout.LayoutParams(-1, dp(30));
        stlp.gravity = Gravity.BOTTOM;
        stlp.leftMargin = dp(34);
        stlp.rightMargin = dp(34);
        stlp.bottomMargin = dp(14);
        root.addView(strip, stlp);

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        scroll.addView(grid, new FrameLayout.LayoutParams(-2, -1));

        wxCardV = wx;
        resumeCardV = resume;
        sysRowV = row;
        applyWidgetPrefs();

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        registerReceiver(pkgRx, pf);
        IntentFilter inf = new IntentFilter(Updater.ACTION);
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(instRx, inf, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(instRx, inf);

        setContentView(root);
        tick();
    }

    private void addBarButton(LinearLayout bar, BarButtonView b, int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = leftMargin;
        bar.addView(b, lp);
    }

    /** Rende un pannello selezionabile col telecomando: bordo arancione e leggero zoom a fuoco. */
    private void clickable(LinearLayout panel, Runnable action) {
        GradientDrawable on = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xE6382E26, 0xE61E1814, 0xF015110E});
        on.setCornerRadius(dp(20));
        on.setStroke(dp(2), 0xFFE8722A);
        android.graphics.drawable.Drawable off = panel.getBackground();
        android.graphics.drawable.StateListDrawable sl = new android.graphics.drawable.StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, on);
        sl.addState(new int[]{}, off);
        panel.setBackground(sl);
        panel.setFocusable(true);
        panel.setClickable(true);
        panel.setOnClickListener(v -> action.run());
        panel.setOnFocusChangeListener((v, has) -> {
            v.animate().cancel();
            v.animate().scaleX(has ? 1.03f : 1f).scaleY(has ? 1.03f : 1f).setDuration(160)
                    .setInterpolator(new DecelerateInterpolator()).start();
        });
    }

    private void resumeLast() {
        String pkg = getSharedPreferences("wx", MODE_PRIVATE).getString("last", "com.rommat.tv");
        try {
            Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
            if (i == null) i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) throw new Exception();
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Exception ex) {
            Toast.makeText(this, "Nessuna app da riprendere", Toast.LENGTH_SHORT).show();
        }
    }

    private void bindResume() {
        if (resumeName == null) return;
        String pkg = getSharedPreferences("wx", MODE_PRIVATE).getString("last", "com.rommat.tv");
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            resumeName.setText(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
            resumeIcon.setImageDrawable(pm.getApplicationIcon(pkg));
        } catch (Exception ex) {
            resumeName.setText("Scegli un'app");
            resumeIcon.setImageDrawable(null);
        }
    }

    private void freeMemory() {
        final android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
        final android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        final long before = mi.availMem;
        ramHint.setText("Pulizia in corso\u2026");
        io.execute(() -> {
            for (android.content.pm.ApplicationInfo ai : getPackageManager().getInstalledApplications(0)) {
                if (ai.packageName.equals(getPackageName())) continue;
                try {
                    am.killBackgroundProcesses(ai.packageName);
                } catch (Exception ignored) {
                }
            }
            try {
                Thread.sleep(1200);
            } catch (InterruptedException ignored) {
            }
            am.getMemoryInfo(mi);
            final long gain = Math.max(0, (mi.availMem - before) / 1048576L);
            ui.post(() -> {
                updateSystem();
                ramHint.setText(gain > 0 ? "Liberati " + gain + " MB" : "Gi\u00E0 al meglio");
                ui.postDelayed(() -> ramHint.setText("OK per liberare"), 4000);
            });
        });
    }

    private LinearLayout glassCard(int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(pad, pad - dp(2), pad, pad - dp(2));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x902A2622, 0x8015120F, 0xA0100E0C});
        g.setCornerRadius(dp(20));
        g.setStroke(dp(1), 0x38FFFFFF);
        l.setBackground(g);
        return l;
    }

    /** Pannello senza sfondo, per stare dentro un'altra card (rimane selezionabile). */
    private LinearLayout plainCard(int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(pad, pad - dp(2), pad, pad - dp(2));
        l.setBackground(new android.graphics.drawable.ColorDrawable(0));
        return l;
    }

    private TextView smallLabel(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextColor(0xFFB3A896);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        v.setLetterSpacing(0.18f);
        return v;
    }

    private TextView sysRow(LinearLayout parent, String name) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView n = new TextView(this);
        n.setText(name);
        n.setTextColor(0xFF9C9284);
        n.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        r.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = new TextView(this);
        v.setTextColor(0xFFF2E8D6);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setSingleLine(true);
        r.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        parent.addView(r, lp);
        return v;
    }

    // ---------------- sistema ----------------
    private void updateSystem() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            String net = "Offline";
            if (ni != null && ni.isConnected()) {
                if (ni.getType() == android.net.ConnectivityManager.TYPE_ETHERNET) net = "Ethernet";
                else if (ni.getType() == android.net.ConnectivityManager.TYPE_WIFI) {
                    android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                    int rssi = wm.getConnectionInfo().getRssi();
                    int lvl = android.net.wifi.WifiManager.calculateSignalLevel(rssi, 5);
                    net = "Wi-Fi " + (lvl >= 4 ? "ottimo" : lvl == 3 ? "buono" : lvl == 2 ? "discreto" : "debole");
                } else net = "Connesso";
            }
            sysNet.setText(net);
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            sysRam.setText(Math.round(mi.availMem / 1048576.0) + " MB");
            android.os.StatFs st = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());
            sysDisk.setText(String.format(Locale.ITALIAN, "%.1f GB liberi", st.getAvailableBytes() / 1073741824.0));
        } catch (Exception ignored) {
        }
    }

    // ---------------- meteo (Open-Meteo, posizione dall'IP, nessuna chiave) ----------------
    private void refreshWeather() {
        long now = System.currentTimeMillis();
        if (now - lastWx < 20 * 60 * 1000L) return;
        lastWx = now;
        io.execute(() -> {
            try {
                android.content.SharedPreferences sp = getSharedPreferences("wx", MODE_PRIVATE);
                double lat = Double.longBitsToDouble(sp.getLong("lat", Double.doubleToLongBits(45.4642)));
                double lon = Double.longBitsToDouble(sp.getLong("lon", Double.doubleToLongBits(9.1895)));
                String city = sp.getString("city", "Milano");
                if (!sp.getBoolean("manual", false) && now - sp.getLong("geoAt", 0) > 24 * 3600 * 1000L) {
                    try {
                        org.json.JSONObject g = new org.json.JSONObject(httpGet("https://ipwho.is/?fields=success,city,latitude,longitude"));
                        if (g.optBoolean("success", false)) {
                            lat = g.getDouble("latitude");
                            lon = g.getDouble("longitude");
                            city = g.optString("city", city);
                            sp.edit().putLong("lat", Double.doubleToLongBits(lat)).putLong("lon", Double.doubleToLongBits(lon))
                                    .putString("city", city).putLong("geoAt", now).apply();
                        }
                    } catch (Exception ignored) {
                    }
                }
                String url = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f"
                                + "&current=temperature_2m,apparent_temperature,weather_code"
                                + "&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=4"
                                + (sp.getBoolean("fahrenheit", false) ? "&temperature_unit=fahrenheit" : ""), lat, lon);
                final org.json.JSONObject j = new org.json.JSONObject(httpGet(url));
                final String cityF = city;
                ui.post(() -> bindWeather(j, cityF));
            } catch (Exception ex) {
                lastWx = 0;
                ui.post(() -> {
                    if (wxDesc != null && wxDesc.length() == 0) wxDesc.setText("Meteo non disponibile");
                });
            }
        });
    }

    private String httpGet(String u) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(8000);
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream()))) {
            StringBuilder sb = new StringBuilder();
            String ln;
            while ((ln = r.readLine()) != null) sb.append(ln);
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private void bindWeather(org.json.JSONObject j, String city) {
        try {
            org.json.JSONObject cur = j.getJSONObject("current");
            int code = cur.getInt("weather_code");
            String cn = city.equals("Milan") ? "Milano" : city.equals("Rome") ? "Roma" : city.equals("Turin") ? "Torino"
                    : city.equals("Naples") ? "Napoli" : city.equals("Florence") ? "Firenze" : city.equals("Venice") ? "Venezia"
                    : city.equals("Genoa") ? "Genova" : city;
            wxCity.setText("METEO \u00B7 " + cn.toUpperCase(Locale.ITALIAN));
            wxTemp.setText(Math.round(cur.getDouble("temperature_2m")) + "\u00B0");
            wxIcon.setType(WeatherIconView.fromCode(code));
            wxDesc.setText(WeatherIconView.describe(code));
            wxFeel.setText("Percepita " + Math.round(cur.getDouble("apparent_temperature")) + "\u00B0");
            org.json.JSONObject d = j.getJSONObject("daily");
            org.json.JSONArray t = d.getJSONArray("time"), wc = d.getJSONArray("weather_code"),
                    mx = d.getJSONArray("temperature_2m_max"), mn = d.getJSONArray("temperature_2m_min");
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            SimpleDateFormat out = new SimpleDateFormat("EEE", Locale.ITALIAN);
            for (int i = 0; i < 3; i++) {
                int k = i + 1;
                String nm = out.format(in.parse(t.getString(k))).toUpperCase(Locale.ITALIAN);
                dayName[i].setText(nm);
                dayIcon[i].setType(WeatherIconView.fromCode(wc.getInt(k)));
                dayMax[i].setText(Math.round(mx.getDouble(k)) + "\u00B0");
                dayMin[i].setText(Math.round(mn.getDouble(k)) + "\u00B0");
            }
        } catch (Exception ignored) {
        }
    }

    private void openIntent(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ex) {
            Toast.makeText(this, "Non disponibile", Toast.LENGTH_SHORT).show();
        }
    }

    private void openBluetooth() {
        // TCL / Google TV: "Telecomandi e accessori" (il classico BLUETOOTH_SETTINGS non esiste)
        String[] actions = {"com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES",
                "tcl.sys.intent.action.BT_PAIR_REQUEST"};
        for (String a : actions) {
            Intent i = new Intent(a);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(getPackageManager()) != null) {
                try {
                    startActivity(i);
                    return;
                } catch (Exception ignored) {
                }
            }
        }
        Intent std = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
        if (std.resolveActivity(getPackageManager()) != null) {
            openIntent(std);
            return;
        }
        openIntent(new Intent(Settings.ACTION_SETTINGS));
    }

    private void openHdmi() {
        // selettore ingressi Android TV / TCL (Input · AirPlay · TV · App)
        Intent i = new Intent("com.android.tv.action.VIEW_INPUTS");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (i.resolveActivity(getPackageManager()) != null) {
            try {
                startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        try {
            Intent cec = new Intent();
            cec.setComponent(new ComponentName("com.android.tv.settings",
                    "com.tcl.settings.channel.InputControlActivity"));
            cec.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(cec);
            return;
        } catch (Exception ignored) {
        }
        openIntent(new Intent(Settings.ACTION_SETTINGS));
    }

    private void tick() {
        Date now = new Date();
        if (clock != null) clock.setText(timeFmt.format(now));
        updateSystem();
        if (dateView != null) {
            String d = dateFmt.format(now);
            if (!d.isEmpty()) d = Character.toUpperCase(d.charAt(0)) + d.substring(1);
            dateView.setText(d);
        }
    }

    private void refreshApps() {
        final PackageManager pm = getPackageManager();
        io.execute(() -> {
            final List<AppEntry> list = new ArrayList<>();
            final Set<String> seen = new HashSet<>();
            Intent[] queries = {
                    new Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER),
                    new Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            };
            for (Intent q : queries) {
                List<ResolveInfo> ris = pm.queryIntentActivities(q, 0);
                for (ResolveInfo ri : ris) {
                    if (ri.activityInfo == null) continue;
                    String pkg = ri.activityInfo.packageName;
                    if (pkg == null) continue;
                    if (pkg.equals(getPackageName())) continue;
                    if (!seen.add(pkg)) continue;

                    AppEntry e = new AppEntry();
                    e.pkg = pkg;
                    e.cn = new ComponentName(pkg, ri.activityInfo.name);
                    e.launchIntent = new Intent(q).setComponent(e.cn);
                    CharSequence lbl;
                    try {
                        lbl = ri.loadLabel(pm);
                    } catch (Exception ex) {
                        lbl = pkg;
                    }
                    e.label = lbl == null ? pkg : lbl.toString().trim();
                    if (e.label.isEmpty()) e.label = pkg;
                    try {
                        e.icon = ri.loadIcon(pm);
                    } catch (Exception ex) {
                        e.icon = null;
                    }
                    e.cat = categoryOf(pkg, ri.activityInfo.applicationInfo);
                    list.add(e);
                }
            }
            final List<String> pins = pins();
            final Set<String> hidden = hiddenSet();
            Collections.sort(list, new Comparator<AppEntry>() {
                @Override
                public int compare(AppEntry a, AppEntry b) {
                    int ai = pins.indexOf(a.pkg), bi = pins.indexOf(b.pkg);
                    if ((ai >= 0) != (bi >= 0)) return ai >= 0 ? -1 : 1;
                    if (ai >= 0) return Integer.compare(ai, bi);
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
            allApps = new ArrayList<>(list);
            final List<AppEntry> shown = new ArrayList<>();
            for (AppEntry e : list) if (!hidden.contains(e.pkg)) shown.add(e);
            ui.post(() -> bindApps(shown));
        });
    }

    private void bindApps(List<AppEntry> list) {
        StringBuilder sig = new StringBuilder();
        for (AppEntry e : list) sig.append(e.pkg).append('|').append(e.label).append(';');
        boolean same = sig.toString().equals(lastSig) && grid.getChildCount() > 0;
        lastSig = sig.toString();

        if (same) {
            if (grid.findFocus() == null) focusFirst();
            return;
        }

        final boolean animateIn = !introDone;
        introDone = true;
        grid.removeAllViews();
        AppCardView first = null;
        AppCardView target = null;
        for (int idx = 0; idx < list.size(); idx++) {
            final AppEntry e = list.get(idx);
            AppCardView card = new AppCardView(this, dp(52), 14f);
            card.setApp(e.label, e.cat, e.icon);
            card.setContentDescription(e.label);
            card.setOnClickListener(v -> launch(e));
            card.setOnLongClickListener(v -> {
                openAppMenu(e);
                return true;
            });
            final int pos = idx, total = list.size();
            card.setOnKeyListener((v, keyCode, ev) -> {
                if (ev.getAction() != android.view.KeyEvent.ACTION_DOWN) return false;
                if (keyCode == android.view.KeyEvent.KEYCODE_MENU) {
                    openAppMenu(e);
                    return true;
                }
                boolean edgeR = keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT && pos == total - 1;
                boolean edgeL = keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT && pos == 0;
                if (!edgeR && !edgeL) return false;
                // piccolo rimbalzo: il bordo c'e', il focus resta qui
                v.animate().cancel();
                v.animate().translationX(edgeR ? dp(10) : -dp(10)).setDuration(80)
                        .withEndAction(() -> v.animate().translationX(0).setDuration(140)
                                .setInterpolator(new DecelerateInterpolator(2f)).start()).start();
                return true;
            });
            card.setOnFocusChangeListener((v, has) -> {
                if (has) {
                    focusPkg = e.pkg;
                    scroll.centerOn(v);
                    if (strip != null) strip.setPosition(pos, total);
                }
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(dp(212), dp(70));
            tlp.leftMargin = dp(8);
            tlp.rightMargin = dp(8);
            tlp.gravity = Gravity.CENTER_VERTICAL;
            grid.addView(card, tlp);
            if (animateIn) {
                card.setAlpha(0f);
                card.setTranslationY(dp(26));
                long delay = 120L + Math.min(idx, 8) * 55L;
                android.animation.ObjectAnimator a1 = android.animation.ObjectAnimator.ofFloat(card, View.ALPHA, 0f, 1f);
                android.animation.ObjectAnimator a2 = android.animation.ObjectAnimator.ofFloat(card, View.TRANSLATION_Y, dp(26), 0f);
                android.animation.AnimatorSet set = new android.animation.AnimatorSet();
                set.playTogether(a1, a2);
                set.setStartDelay(delay);
                set.setDuration(420);
                set.setInterpolator(new DecelerateInterpolator(2f));
                set.start();
            }
            if (first == null) first = card;
            if (e.pkg.equals(focusPkg)) target = card;
        }
        View tail = new View(this);
        grid.addView(tail, new LinearLayout.LayoutParams(dp(40), 1));
        if (first == null) {
            TextView tv = new TextView(this);
            tv.setText("Nessuna app trovata");
            tv.setTextColor(0xFF8A8A8A);
            grid.addView(tv);
            return;
        }
        final AppCardView toFocus = target != null ? target : first;
        toFocus.post(() -> {
            if (!toFocus.isFocused()) toFocus.requestFocus();
        });
    }

    private String categoryOf(String pkg, android.content.pm.ApplicationInfo ai) {
        String p = pkg.toLowerCase(Locale.ROOT);
        String[] stream = {"netflix", "youtube", "disney", "primevideo", "amazon.avod", "dazn", "raiplay", "mediaset", "plex", "kodi",
                "twitch", "hbo", "max.", "paramount", "tvnz", "skygo", "now.tv", "nowtv", "crunchyroll", "rommat", "medusa", "iptv"};
        for (String k : stream) if (p.contains(k)) return "Streaming";
        if (p.contains("spotify") || p.contains("music") || p.contains("radio") || p.contains("podcast")) return "Musica";
        if (p.contains("browser") || p.contains("chrome") || p.contains("firefox") || p.contains("puffin")) return "Web";
        if (p.contains("file") || p.contains("explorer")) return "File";
        if (p.equals("com.android.vending") || p.contains("store") || p.contains("aptoide")) return "Negozio";
        if (android.os.Build.VERSION.SDK_INT >= 26 && ai != null) {
            switch (ai.category) {
                case android.content.pm.ApplicationInfo.CATEGORY_GAME: return "Giochi";
                case android.content.pm.ApplicationInfo.CATEGORY_AUDIO: return "Musica";
                case android.content.pm.ApplicationInfo.CATEGORY_VIDEO: return "Streaming";
                case android.content.pm.ApplicationInfo.CATEGORY_IMAGE: return "Foto";
                case android.content.pm.ApplicationInfo.CATEGORY_SOCIAL: return "Social";
                case android.content.pm.ApplicationInfo.CATEGORY_NEWS: return "Notizie";
                case android.content.pm.ApplicationInfo.CATEGORY_MAPS: return "Mappe";
                case android.content.pm.ApplicationInfo.CATEGORY_PRODUCTIVITY: return "Utilità";
                default: break;
            }
        }
        if (ai != null && (ai.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0) return "Sistema";
        return "App";
    }

    private void focusFirst() {
        if (grid == null || grid.getChildCount() == 0) return;
        grid.getChildAt(0).requestFocus();
    }

    private void launch(AppEntry e) {
        getSharedPreferences("wx", MODE_PRIVATE).edit().putString("last", e.pkg).apply();
        try {
            Intent i = new Intent(e.launchIntent);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Exception ex) {
            try {
                Intent alt = getPackageManager().getLaunchIntentForPackage(e.pkg);
                if (alt != null) {
                    alt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    startActivity(alt);
                    return;
                }
            } catch (Exception ignored) {
            }
            Toast.makeText(this, "Impossibile aprire " + e.label, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------- preferenze ----------------
    private SharedPreferences prefs() {
        return getSharedPreferences("wx", MODE_PRIVATE);
    }

    private List<String> pins() {
        String raw = prefs().getString("pins", "com.rommat.tv");
        List<String> r = new ArrayList<>();
        for (String x : raw.split(",")) if (!x.isEmpty()) r.add(x);
        return r;
    }

    private void savePins(List<String> p) {
        StringBuilder sb = new StringBuilder();
        for (String x : p) sb.append(x).append(',');
        prefs().edit().putString("pins", sb.toString()).apply();
    }

    private Set<String> hiddenSet() {
        return new HashSet<>(prefs().getStringSet("hidden", new HashSet<String>()));
    }

    private void applyWidgetPrefs() {
        SharedPreferences sp = prefs();
        wxCardV.setVisibility(sp.getBoolean("showWx", true) ? View.VISIBLE : View.GONE);
        resumeCardV.setVisibility(sp.getBoolean("showResume", true) ? View.VISIBLE : View.GONE);
        sysRowV.setVisibility(sp.getBoolean("showSys", true) ? View.VISIBLE : View.GONE);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    // ---------------- menu di una app ----------------
    private void openAppMenu(final AppEntry e) {
        final MenuDialog m = new MenuDialog(this, e.label, false);
        final boolean pinned = pins().contains(e.pkg);
        m.add("Apri", "", r -> launch(e), true);
        m.add(pinned ? "Togli dai fissati" : "Fissa in testa", "", r -> {
            List<String> p = pins();
            p.remove(e.pkg);
            if (!pinned) p.add(0, e.pkg);
            savePins(p);
            refreshApps();
        }, true);
        m.add("Nascondi dalla Home", "", r -> {
            Set<String> h = hiddenSet();
            h.add(e.pkg);
            prefs().edit().putStringSet("hidden", h).apply();
            Toast.makeText(this, e.label + " nascosta (Cerca o MedusaOS per ripristinarla)", Toast.LENGTH_LONG).show();
            refreshApps();
        }, true);
        m.add("Info app", "", r -> openInfo(e), true);
        boolean system = false;
        try {
            system = (getPackageManager().getApplicationInfo(e.pkg, 0).flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0;
        } catch (Exception ignored) {
        }
        if (!system) {
            m.add("Disinstalla", "", r -> openIntent(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + e.pkg))), true);
        }
        m.show();
    }

    // ---------------- ricerca ----------------
    private EditText inputField(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(0xFF8F8576);
        et.setTextColor(0xFFF2E8D6);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        et.setSingleLine(true);
        et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor(0x33000000);
        g.setStroke(dp(2), 0xFFE8722A);
        et.setBackground(g);
        et.setPadding(dp(16), dp(10), dp(16), dp(10));
        return et;
    }

    private void openSearch() {
        final MenuDialog m = new MenuDialog(this, "Cerca", true);
        final EditText et = inputField("Nome di un'app\u2026");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
        lp.bottomMargin = dp(8);
        m.header(et);
        et.setLayoutParams(lp);
        final Runnable fill = () -> {
            String q = et.getText().toString().trim().toLowerCase(Locale.ITALIAN);
            m.clear();
            int n = 0;
            Set<String> hidden = hiddenSet();
            for (final AppEntry e : allApps) {
                if (!q.isEmpty() && !e.label.toLowerCase(Locale.ITALIAN).contains(q)) continue;
                if (q.isEmpty() && hidden.contains(e.pkg)) continue;
                if (++n > 6) break;
                m.addApp(e.icon, e.label + (hidden.contains(e.pkg) ? "  (nascosta)" : ""), r -> launch(e));
            }
            m.add("Cerca con la voce", "", r -> openVoice(), true);
        };
        et.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) {
            }

            public void onTextChanged(CharSequence a, int b, int c, int d) {
            }

            public void afterTextChanged(android.text.Editable x) {
                fill.run();
            }
        });
        et.setOnEditorActionListener((v, id, ev) -> {
            if (m.count() > 0) {
                m.focusFirst();
            }
            return true;
        });
        fill.run();
        m.show();
        et.requestFocus();
    }

    private void openVoice() {
        String[] acts = {Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST, "android.speech.action.WEB_SEARCH"};
        for (String a : acts) {
            Intent i = new Intent(a);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(getPackageManager()) != null) {
                try {
                    startActivity(i);
                    return;
                } catch (Exception ignored) {
                }
            }
        }
        Toast.makeText(this, "Assistente vocale non disponibile", Toast.LENGTH_SHORT).show();
    }

    // ---------------- opzioni MedusaOS ----------------
    private void openOptions() {
        final SharedPreferences sp = prefs();
        final MenuDialog m = new MenuDialog(this, "MedusaOS \u00B7 " + versionName(), false);
        final MenuDialog.Row city = m.add("Citt\u00E0 del meteo",
                sp.getBoolean("manual", false) ? sp.getString("city", "") : "Automatica", r -> openCityPicker(), false);
        m.add("Temperatura", sp.getBoolean("fahrenheit", false) ? "\u00B0F" : "\u00B0C", r -> {
            boolean f = !sp.getBoolean("fahrenheit", false);
            sp.edit().putBoolean("fahrenheit", f).apply();
            r.setValue(f ? "\u00B0F" : "\u00B0C");
            lastWx = 0;
            refreshWeather();
        }, false);
        toggleRow(m, "Widget Meteo", "showWx");
        toggleRow(m, "Widget Riprendi", "showResume");
        toggleRow(m, "Widget Sistema e Memoria", "showSys");
        int nh = hiddenSet().size();
        m.add("App nascoste", nh == 0 ? "nessuna" : nh + " \u00B7 mostra tutte", r -> {
            if (hiddenSet().isEmpty()) return;
            sp.edit().remove("hidden").apply();
            r.setValue("nessuna");
            refreshApps();
        }, false);
        Intent dream = new Intent(Settings.ACTION_DREAM_SETTINGS);
        if (dream.resolveActivity(getPackageManager()) != null) {
            m.add("Salvaschermo", "", r -> openIntent(new Intent(Settings.ACTION_DREAM_SETTINGS)), true);
        }
        m.add("Controlla aggiornamenti", pendingUpdate != null ? "disponibile " + pendingUpdate.tag : "", r -> checkUpdate(false), true);
        m.show();
    }

    private void toggleRow(MenuDialog m, String label, final String key) {
        final SharedPreferences sp = prefs();
        m.add(label, sp.getBoolean(key, true) ? "S\u00EC" : "No", r -> {
            boolean on = !sp.getBoolean(key, true);
            sp.edit().putBoolean(key, on).apply();
            r.setValue(on ? "S\u00EC" : "No");
            applyWidgetPrefs();
        }, false);
    }

    private void openCityPicker() {
        final MenuDialog m = new MenuDialog(this, "Citt\u00E0 del meteo", true);
        final EditText et = inputField("Scrivi una citt\u00E0 e premi Invio");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
        lp.bottomMargin = dp(8);
        m.header(et);
        et.setLayoutParams(lp);
        m.add("Automatica (dalla tua rete)", "", r -> {
            prefs().edit().putBoolean("manual", false).putLong("geoAt", 0).apply();
            lastWx = 0;
            refreshWeather();
            Toast.makeText(this, "Citt\u00E0 automatica", Toast.LENGTH_SHORT).show();
        }, true);
        et.setOnEditorActionListener((v, id, ev) -> {
            final String q = et.getText().toString().trim();
            if (q.isEmpty()) return true;
            io.execute(() -> {
                try {
                    String u = "https://geocoding-api.open-meteo.com/v1/search?count=5&language=it&name="
                            + java.net.URLEncoder.encode(q, "UTF-8");
                    final org.json.JSONArray res = new org.json.JSONObject(httpGet(u)).optJSONArray("results");
                    ui.post(() -> {
                        m.clear();
                        if (res == null || res.length() == 0) {
                            m.add("Nessun risultato", "", null, false);
                            return;
                        }
                        for (int k = 0; k < res.length(); k++) {
                            try {
                                final org.json.JSONObject o = res.getJSONObject(k);
                                final String nm = o.getString("name");
                                String sub = o.optString("admin1", "");
                                String cc = o.optString("country", "");
                                m.add(nm + (sub.isEmpty() ? "" : ", " + sub), cc, r -> {
                                    try {
                                        prefs().edit().putBoolean("manual", true).putString("city", nm)
                                                .putLong("lat", Double.doubleToLongBits(o.getDouble("latitude")))
                                                .putLong("lon", Double.doubleToLongBits(o.getDouble("longitude"))).apply();
                                    } catch (Exception ignored) {
                                    }
                                    lastWx = 0;
                                    refreshWeather();
                                }, true);
                            } catch (Exception ignored) {
                            }
                        }
                        m.focusFirst();
                    });
                } catch (Exception ex) {
                    ui.post(() -> Toast.makeText(this, "Ricerca non riuscita", Toast.LENGTH_SHORT).show());
                }
            });
            return true;
        });
        m.show();
        et.requestFocus();
    }

    // ---------------- aggiornamenti da GitHub ----------------
    private void autoCheckUpdate() {
        long now = System.currentTimeMillis();
        if (now - prefs().getLong("updAt", 0) < 6 * 3600 * 1000L) return;
        prefs().edit().putLong("updAt", now).apply();
        io.execute(() -> {
            try {
                final Updater.Info i = Updater.latest();
                if (i != null && Updater.newer(i.tag, versionName())) {
                    pendingUpdate = i;
                    ui.post(() -> {
                        bOpts.setBadge(true);
                        Toast.makeText(this, "Aggiornamento " + i.tag + " disponibile: apri MedusaOS in alto a destra", Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void checkUpdate(final boolean silent) {
        Toast.makeText(this, "Controllo aggiornamenti\u2026", Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            try {
                final Updater.Info i = Updater.latest();
                ui.post(() -> {
                    if (i == null) {
                        Toast.makeText(this, "Nessuna release trovata su GitHub", Toast.LENGTH_LONG).show();
                    } else if (!Updater.newer(i.tag, versionName())) {
                        pendingUpdate = null;
                        bOpts.setBadge(false);
                        Toast.makeText(this, "MedusaOS \u00E8 aggiornato (" + versionName() + ")", Toast.LENGTH_LONG).show();
                    } else {
                        pendingUpdate = i;
                        bOpts.setBadge(true);
                        showUpdate(i);
                    }
                });
            } catch (Exception ex) {
                ui.post(() -> Toast.makeText(this, "Controllo non riuscito: rete o GitHub non raggiungibili", Toast.LENGTH_LONG).show());
            }
        });
    }

    private void showUpdate(final Updater.Info info) {
        final MenuDialog m = new MenuDialog(this, "Nuova versione " + info.tag, false);
        String notes = info.notes.length() > 420 ? info.notes.substring(0, 420) + "\u2026" : info.notes;
        m.setMessage("Hai la " + versionName() + ". " + (notes.isEmpty() ? "" : "\n\n" + notes));
        final boolean[] busy = {false};
        m.add("Scarica e installa", info.size > 0 ? Math.round(info.size / 1048576.0) + " MB" : "", r -> {
            if (busy[0]) return;
            busy[0] = true;
            r.setValue("0%");
            io.execute(() -> {
                try {
                    Updater.install(MainActivity.this, info, pct -> ui.post(() -> r.setValue(pct + "%")));
                    ui.post(() -> r.setValue("pronto"));
                } catch (Exception ex) {
                    busy[0] = false;
                    ui.post(() -> {
                        r.setValue("");
                        Toast.makeText(this, "Download non riuscito", Toast.LENGTH_LONG).show();
                    });
                }
            });
        }, false);
        m.add("Pi\u00F9 tardi", "", null, true);
        m.show();
    }

    private void openInfo(AppEntry e) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + e.pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ex) {
            Toast.makeText(this, "Info non disponibili", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshApps();
        refreshWeather();
        bindResume();
        autoCheckUpdate();
        ui.removeCallbacks(ticker);
        ui.postDelayed(ticker, 10000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(ticker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacks(ticker);
        try {
            unregisterReceiver(pkgRx);
            unregisterReceiver(instRx);
        } catch (Exception ignored) {
        }
        io.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        // dalla Home non si esce con BACK
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && grid != null && grid.findFocus() == null) {
            focusFirst();
        }
    }
}
