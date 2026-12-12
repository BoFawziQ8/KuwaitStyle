package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Date;
import java.util.TimeZone;

/**
 * Datos de oración para los avisos que funcionan sin la pantalla encendida (AdhanReceiver/AdhanService):
 * la tabla oficial de Awqaf dentro de Kuwait y el cálculo astronómico fuera, con la misma zona horaria y
 * las mismas preferencias que la pantalla de ajustes.
 */
public class PrayerData {

    static final double LAT_DEF = 29.3759, LON_DEF = 47.9774;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("launcher", 0);
    }

    static float lat(Context c) {
        try {
            String v = prefs(c).getString("prayer_lat", "");
            if (v.length() > 0) return Float.parseFloat(v);
        } catch (Throwable ignored) { }
        return (float) LAT_DEF;
    }

    static float lon(Context c) {
        try {
            String v = prefs(c).getString("prayer_lon", "");
            if (v.length() > 0) return Float.parseFloat(v);
        } catch (Throwable ignored) { }
        return (float) LON_DEF;
    }

    static boolean inKuwait(Context c) {
        float la = lat(c), lo = lon(c);
        return la >= 28.3f && la <= 30.3f && lo >= 46.3f && lo <= 48.8f;
    }

    /** Zona horaria de las oraciones, en minutos. */
    static int offset(Context c) {
        SharedPreferences p = prefs(c);
        String tz = p.getString("prayer_tz", "");
        if ("device".equals(tz)) return TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
        if ("kuwait".equals(tz)) return 180;
        return inKuwait(c) ? 180 : TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
    }

    static double[] times(Context c, Date d) {
        SharedPreferences p = prefs(c);
        if (p.getBoolean("prayer_official", true) && inKuwait(c)) {
            KuwaitPrayer.load(c);
            double[] k = KuwaitPrayer.times(d);
            if (k != null) return k;
        }
        return Prayer.times(lat(c), lon(c), p.getInt("prayer_method", 0),
                p.getInt("prayer_asr", 0) == 1, d, offset(c));
    }
}
