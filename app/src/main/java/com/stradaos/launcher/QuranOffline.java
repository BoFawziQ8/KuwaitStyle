package com.stradaos.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 1.0.43: descarga sin conexión de una sura (o pista) de un recitador concreto. Los archivos se guardan
 * en el almacenamiento privado de la app (files/quran_offline/r&lt;recitador&gt;_s&lt;sura&gt;.mp3) y se
 * reproducen sin internet. Una descarga a la vez, con progreso, cancelación y borrado.
 */
final class QuranOffline {

    private static Context app;
    private static File dir;
    private static final Object lock = new Object();
    private static int job;
    private static volatile int curRec = -1, curTrack = -1;
    private static volatile int pct;
    private static volatile boolean active;
    private static volatile boolean failed;
    private static volatile int failedRec = -1, failedTrack = -1;
    private static Handler ui;

    interface Listener { void onChanged(); }
    private static Listener listener;
    static void setListener(Listener l) { listener = l; }

    private static void fire() {
        final Listener l = listener;
        if (l == null) return;
        if (ui == null) ui = new Handler(Looper.getMainLooper());
        ui.post(new Runnable() { public void run() { if (listener == l) l.onChanged(); } });
    }

    static void init(Context c) {
        if (c == null) return;
        try {
            app = c.getApplicationContext();
            File d = new File(app.getFilesDir(), "quran_offline");
            if (!d.exists()) d.mkdirs();
            dir = d;
        } catch (Throwable ignored) { }
    }

    static void ensure(Context c) { if (dir == null) init(c); }

    private static File fileOf(int rec, int track) {
        if (dir == null) return null;
        return new File(dir, "r" + rec + "_s" + track + ".mp3");
    }

    /** Archivo local completo listo para reproducir, o null si esa sura no está descargada. */
    static File localFile(int rec, int track) {
        File f = fileOf(rec, track);
        return f != null && f.isFile() && f.length() > 0 ? f : null;
    }

    static boolean isDownloaded(int rec, int track) { return localFile(rec, track) != null; }

    static long size(int rec, int track) {
        File f = localFile(rec, track);
        return f == null ? 0 : f.length();
    }

    /** Descargada o incluida en la app: se puede escuchar sin internet. */
    static boolean isOffline(int rec, int track) {
        return isDownloaded(rec, track) || Quran.isBundled(rec, track);
    }

    static boolean isDownloading(int rec, int track) { return active && curRec == rec && curTrack == track; }
    static boolean isActive() { return active; }
    static int progress() { return pct; }
    static boolean isFailed(int rec, int track) { return failed && failedRec == rec && failedTrack == track; }

    /** Pares [recitador, sura] descargados, ordenados por recitador y luego por sura. */
    static List<int[]> downloaded(Context c) {
        ensure(c);
        List<int[]> out = new ArrayList<int[]>();
        if (dir == null || !dir.isDirectory()) return out;
        File[] fs = dir.listFiles();
        if (fs == null) return out;
        for (File f : fs) {
            String n = f.getName();
            if (!n.startsWith("r") || !n.endsWith(".mp3") || f.length() <= 0) continue;
            int p = n.indexOf("_s");
            if (p < 2) continue;
            try {
                int r = Integer.parseInt(n.substring(1, p));
                int t = Integer.parseInt(n.substring(p + 2, n.length() - 4));
                if (r < 0 || r >= Quran.count()) continue;
                if (Quran.clampTrack(r, t) != t) continue;
                out.add(new int[]{r, t});
            } catch (Throwable ignored) { }
        }
        Collections.sort(out, new Comparator<int[]>() {
            public int compare(int[] a, int[] b) {
                return a[0] != b[0] ? a[0] - b[0] : a[1] - b[1];
            }
        });
        return out;
    }

    static long totalBytes(Context c) {
        long s = 0;
        for (int[] p : downloaded(c)) s += size(p[0], p[1]);
        return s;
    }

    static String fmtSize(long b) {
        if (b >= 1048576L) return String.format(Locale.US, "%.1f MB", b / 1048576f);
        return Math.max(1, b / 1024) + " KB";
    }

    /** Empieza (o reinicia) la descarga de un par recitador/sura; si hay otra en curso la cancela. */
    static void download(Context c, int rec, int track) {
        ensure(c);
        if (dir == null) return;
        final int r = Math.max(0, Math.min(Quran.count() - 1, rec));
        final int t = Quran.clampTrack(r, track);
        if (Quran.isBundled(r, t) || isDownloaded(r, t)) return;
        final int myJob;
        synchronized (lock) {
            if (active && curRec == r && curTrack == t) return;
            if (active) {
                job++;
                cleanupPart(curRec, curTrack);
            }
            job++;
            myJob = job;
            active = true;
            curRec = r; curTrack = t; pct = 0;
            failed = false;
        }
        fire();
        Thread th = new Thread(new Runnable() {
            public void run() { work(myJob, r, t); }
        }, "quran-offline");
        th.setDaemon(true);
        th.start();
    }

    /** Detiene la descarga en curso y borra su archivo parcial. */
    static void cancel(Context c) {
        ensure(c);
        synchronized (lock) {
            if (!active) return;
            job++;
            cleanupPart(curRec, curTrack);
            active = false; pct = 0; curRec = -1; curTrack = -1;
        }
        fire();
    }

    /** Borra la copia descargada (y la cancela si estaba bajando). */
    static void delete(Context c, int rec, int track) {
        ensure(c);
        synchronized (lock) {
            if (active && curRec == rec && curTrack == track) {
                job++;
                active = false; curRec = -1; curTrack = -1; pct = 0;
            }
            if (failed && failedRec == rec && failedTrack == track) failed = false;
            cleanupPart(rec, track);
        }
        File f = fileOf(rec, track);
        if (f != null && f.exists()) f.delete();
        fire();
    }

    private static File partFile(int rec, int track) {
        if (dir == null) return null;
        return new File(dir, "r" + rec + "_s" + track + ".part");
    }

    private static void cleanupPart(int rec, int track) {
        try { File p = partFile(rec, track); if (p != null && p.exists()) p.delete(); } catch (Throwable ignored) { }
    }

    private static boolean isCurrent(int myJob) {
        synchronized (lock) { return job == myJob; }
    }

    private static void work(int myJob, int rec, int track) {
        boolean ok = false;
        File part = partFile(rec, track);
        try {
            if (part != null) {
                ok = fetch(myJob, rec, track, 0, part);
                if (!ok && isCurrent(myJob)) {
                    cleanupPart(rec, track);
                    ok = fetch(myJob, rec, track, 1, part);
                }
                if (ok && isCurrent(myJob)) {
                    File dst = fileOf(rec, track);
                    if (dst != null && part.renameTo(dst)) {
                        ok = true;
                    } else {
                        ok = false;
                    }
                } else {
                    ok = false;
                }
            }
        } catch (Throwable ignored) { ok = false; }
        synchronized (lock) {
            try { if (part != null && part.exists()) part.delete(); } catch (Throwable ignored) { }
            if (myJob == job) {
                active = false; pct = 0;
                failed = !ok;
                failedRec = rec; failedTrack = track;
                curRec = -1; curTrack = -1;
            }
        }
        fire();
    }

    private static boolean fetch(int myJob, int rec, int track, int which, File out) {
        String u = Quran.urlFor(rec, track, which);
        if (u == null || u.length() == 0 || u.startsWith("asset:")) return false;
        HttpURLConnection con = null;
        InputStream in = null;
        FileOutputStream fo = null;
        try {
            URL url = new URL(u);
            con = (HttpURLConnection) url.openConnection();
            con.setConnectTimeout(15000);
            con.setReadTimeout(30000);
            con.setInstanceFollowRedirects(true);
            con.setRequestProperty("User-Agent", "KuwaitStyle");
            int code = con.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) return false;
            String ct = con.getContentType();
            if (ct != null && ct.toLowerCase(Locale.US).startsWith("text/")) return false;
            long total = con.getContentLength();
            in = con.getInputStream();
            fo = new FileOutputStream(out, false);
            byte[] buf = new byte[16384];
            long done = 0;
            int r;
            while ((r = in.read(buf)) >= 0) {
                if (!isCurrent(myJob)) return false;
                if (r > 0) { fo.write(buf, 0, r); done += r; }
                if (total > 0) {
                    int p = (int) Math.min(99, done * 100 / total);
                    if (p != pct) { pct = p; fire(); }
                }
            }
            fo.close(); fo = null;
            in.close(); in = null;
            if (done < 50000L) return false;
            if (total > 0 && done != total) return false;
            pct = 100;
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            try { if (fo != null) fo.close(); } catch (Throwable ignored) { }
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            if (con != null) try { con.disconnect(); } catch (Throwable ignored) { }
        }
    }
}
