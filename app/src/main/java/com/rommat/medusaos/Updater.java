package com.rommat.medusaos;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Aggiornamento automatico: legge l'ultima release su GitHub, scarica l'APK e lo installa col PackageInstaller. */
final class Updater {

    static final String REPO = "MatteoRomano7/MedusaOS";
    static final String ACTION = "com.rommat.medusaos.INSTALL_STATUS";

    static class Info {
        String tag;
        String notes;
        String url;
        long size;
    }

    interface Progress {
        void onPercent(int pct);
    }

    private Updater() {
    }

    private static HttpURLConnection open(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "MedusaOS-Updater");
        c.setRequestProperty("Accept", "application/vnd.github+json");
        return c;
    }

    /** Ultima release con un APK allegato; null se non c'e' nessuna release pubblicata. */
    static Info latest() throws Exception {
        HttpURLConnection c = open("https://api.github.com/repos/" + REPO + "/releases/latest");
        try {
            int code = c.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new Exception("HTTP " + code);
            StringBuilder sb = new StringBuilder();
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream(), "UTF-8"))) {
                String ln;
                while ((ln = r.readLine()) != null) sb.append(ln).append('\n');
            }
            org.json.JSONObject j = new org.json.JSONObject(sb.toString());
            org.json.JSONArray as = j.getJSONArray("assets");
            Info i = new Info();
            i.tag = j.getString("tag_name");
            i.notes = j.optString("body", "").trim();
            for (int k = 0; k < as.length(); k++) {
                org.json.JSONObject a = as.getJSONObject(k);
                if (a.getString("name").toLowerCase().endsWith(".apk")) {
                    i.url = a.getString("browser_download_url");
                    i.size = a.optLong("size", -1);
                    break;
                }
            }
            return i.url == null ? null : i;
        } finally {
            c.disconnect();
        }
    }

    /** true se la versione del tag (es. "v1.8.0") e' piu' recente di quella installata. */
    static boolean newer(String tag, String current) {
        int[] a = parts(tag), b = parts(current);
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    private static int[] parts(String v) {
        String[] p = v.replaceAll("[^0-9.]", "").split("\\.");
        int[] r = new int[p.length];
        for (int i = 0; i < p.length; i++) {
            try {
                r[i] = p[i].isEmpty() ? 0 : Integer.parseInt(p[i]);
            } catch (NumberFormatException e) {
                r[i] = 0;
            }
        }
        return r;
    }

    /** Scarica l'APK direttamente dentro una sessione del PackageInstaller e la conferma. Da chiamare fuori dal thread UI. */
    static void install(Context ctx, Info info, Progress cb) throws Exception {
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(ctx.getPackageName());
        if (info.size > 0) sp.setSize(info.size);
        int id = pi.createSession(sp);
        PackageInstaller.Session s = pi.openSession(id);
        HttpURLConnection c = null;
        try {
            c = open(info.url);
            c.setRequestProperty("Accept", "application/octet-stream");
            long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : info.size;
            try (InputStream in = c.getInputStream(); OutputStream out = s.openWrite("update.apk", 0, total > 0 ? total : -1)) {
                byte[] buf = new byte[64 * 1024];
                long done = 0;
                int last = -1, n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    done += n;
                    int pct = total > 0 ? (int) (done * 100 / total) : 0;
                    if (pct != last) {
                        last = pct;
                        cb.onPercent(pct);
                    }
                }
                s.fsync(out);
            }
            Intent i = new Intent(ACTION).setPackage(ctx.getPackageName());
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent pend = PendingIntent.getBroadcast(ctx, id, i, flags);
            s.commit(pend.getIntentSender());
        } catch (Exception e) {
            s.abandon();
            throw e;
        } finally {
            s.close();
            if (c != null) c.disconnect();
        }
    }
}
