package com.polemarxos.whatgoesaround;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Self update: downloads the new APK from the game's own GitHub releases and hands it to Android's installer, which checks the signature and asks the player. */
public class Updater extends BroadcastReceiver {
    interface Say { void now(String state, int n); }

    static final String FROM = "https://github.com/polemarxos/Android-What-Goes-Around/releases/download/";
    private static volatile boolean busy;
    private static volatile Say say;

    static long code(PackageInfo p) { return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode; }

    static long installed(Context c) {
        try { return code(c.getPackageManager().getPackageInfo(c.getPackageName(), 0)); } catch (PackageManager.NameNotFoundException e) { return 0; }
    }

    /** the version inside a downloaded file, or 0 if it is not a whole APK of this game */
    static long inside(Context c, File f) {
        if (!f.exists()) return 0;
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
        return p != null && c.getPackageName().equals(p.packageName) ? code(p) : 0;
    }

    static void start(Context c, String url, Say to) {
        say = to;
        if (busy) return;
        if (url == null || !url.startsWith(FROM)) { to.now("err", 0); return; }
        busy = true;
        new Thread(() -> {
            File f = new File(c.getCacheDir(), "update.apk");
            try {
                if (inside(c, f) <= installed(c)) download(url, f);
                if (inside(c, f) <= installed(c)) { f.delete(); throw new IOException("not a newer version"); }
                if (!c.getPackageManager().canRequestPackageInstalls()) {       // the player allows it once; the file waits
                    tell("allow", 0);
                    c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                tell("install", 0);
                install(c, f);
            } catch (Exception e) {
                android.util.Log.w("WhatGoesAroundUpdate", e);
                tell("err", 0);
            } finally { busy = false; }
        }).start();
    }

    private static void tell(String s, int n) { Say t = say; if (t != null) t.now(s, n); }

    private static void download(String url, File f) throws IOException {
        File part = new File(f.getPath() + ".part");
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(30000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("answer " + h.getResponseCode());
            long all = h.getContentLengthLong(), got = 0;
            int last = -1;
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    got += n;
                    int pc = all > 0 ? (int) (got * 100 / all) : 0;
                    if (pc != last) tell("get", last = pc);
                }
            }
            if (all > 0 && got != all) throw new IOException("cut off at " + got + " of " + all);
            if (!part.renameTo(f)) throw new IOException("rename");
        } finally { h.disconnect(); part.delete(); }
    }

    private static void install(Context c, File f) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo s : pi.getMySessions()) try { pi.abandonSession(s.getSessionId()); } catch (Exception ignored) { }
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        p.setSize(f.length());
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream out = s.openWrite("game.apk", 0, f.length())) {
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                s.fsync(out);
            }
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Updater.class), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        }
    }

    /** the installer answers here: first "ask the player", then how it went */
    @Override public void onReceive(Context c, Intent in) {
        int st = in.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = in.getParcelableExtra(Intent.EXTRA_INTENT);
            if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (st == PackageInstaller.STATUS_FAILURE_ABORTED) tell("no", 0);
        else if (st != PackageInstaller.STATUS_SUCCESS) {
            android.util.Log.w("WhatGoesAroundUpdate", "install: " + st + " " + in.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            new File(c.getCacheDir(), "update.apk").delete();
            tell("err", st);
        }
    }

    /** called at start: a file that is already installed goes away */
    static void tidy(Context c) {
        File f = new File(c.getCacheDir(), "update.apk");
        if (f.exists() && inside(c, f) <= installed(c)) f.delete();
    }
}
