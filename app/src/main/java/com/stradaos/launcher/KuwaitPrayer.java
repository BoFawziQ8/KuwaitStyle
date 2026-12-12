package com.stradaos.launcher;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/**
 * Horarios oficiales de Kuwait (Ministerio de Awqaf), importados de la tabla que usa la aplicación
 * «مساجد الكويت». Son minutos desde la medianoche de Kuwait (UTC+3). Si falta el día, NaN.
 */
public class KuwaitPrayer {

    private static final int TZ_MIN = 180;
    private static int[][][] table;   // [mes 0..11][día 0..30][oración]
    private static boolean failed;

    static synchronized boolean load(Context c) {
        if (table != null) return true;
        if (failed || c == null) return false;
        try {
            int[][][] t = new int[12][31][];
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("prayer_kuwait.csv"), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.length() == 0 || line.startsWith("#") || line.startsWith("month,")) continue;
                String[] p = line.split(",");
                if (p.length < 4) continue;
                int mo = Integer.parseInt(p[0].trim());
                int da = Integer.parseInt(p[1].trim());
                int hm = Integer.parseInt(p[2].trim());
                int pr = Integer.parseInt(p[3].trim());
                if (mo < 0 || mo > 11 || da < 0 || da > 30 || pr < 0 || pr > 5) continue;
                if (t[mo][da] == null) {
                    t[mo][da] = new int[6];
                    for (int i = 0; i < 6; i++) t[mo][da][i] = -1;
                }
                t[mo][da][pr] = (hm / 100) * 60 + hm % 100;
            }
            r.close();
            table = t;
            return true;
        } catch (Throwable e) {
            failed = true;
            return false;
        }
    }

    /** Minutos locales de Kuwait para esa fecha, en el orden de Prayer.NAMES. */
    static double[] times(Date when) {
        int[][][] t = table;
        if (t == null) return null;
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTime(when);
        c.add(Calendar.MINUTE, TZ_MIN);
        int mo = c.get(Calendar.MONTH), da = c.get(Calendar.DAY_OF_MONTH) - 1;
        int[] v = mo >= 0 && mo < 12 && da >= 0 && da < 31 ? t[mo][da] : null;
        if (v == null) return null;
        double[] out = new double[6];
        boolean any = false;
        for (int i = 0; i < 6; i++) {
            out[i] = v[i] < 0 ? Double.NaN : v[i];
            if (v[i] >= 0) any = true;
        }
        return any ? out : null;
    }

    static boolean ready() { return table != null; }
}
