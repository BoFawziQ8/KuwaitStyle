package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.Locale;

/**
 * 1.0.8: nombre del área para la ubicación de las oraciones (السالمية، الجابرية…), que es como se
 * nombran las direcciones en Kuwait. OSM (Nominatim) devuelve «suburb»/«neighbourhood»; se guarda
 * por zona de ~1 km y en el idioma pedido (1.0.9: el del cuadro de oraciones), y se vuelve a preguntar
 * cuando el lugar o el idioma cambian.
 */
final class AreaName {
    private AreaName() { }

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static volatile boolean busy;
    private static volatile long failAt;

    /** Área guardada para esa zona, o null si aún no se sabe. */
    static String cached(Context c, double lat, double lon, String lang) {
        SharedPreferences p = c.getSharedPreferences("launcher", 0);
        return key(lat, lon, lang).equals(p.getString("area_key", "")) ? p.getString("area_name", null) : null;
    }

    /** Pide el área si falta; al llegar, llama a done en el hilo de la interfaz. */
    static void ensure(final Context c, final double lat, final double lon, final String lang, final Runnable done) {
        if (busy || !Nav.hasNetwork(c)) return;
        final SharedPreferences p = c.getSharedPreferences("launcher", 0);
        final String k = key(lat, lon, lang);
        if (k.equals(p.getString("area_key", ""))) return;
        if (System.currentTimeMillis() - failAt < 10 * 60000L) return;
        busy = true;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { public void run() {
            String name = null;
            try {
                name = lookup(app, lat, lon, lang);
            } catch (Throwable e) {
                android.util.Log.w("StradaMapa", "área: " + e);
            }
            final String fn = name;
            if (fn == null) failAt = System.currentTimeMillis();
            else p.edit().putString("area_key", k).putString("area_name", fn).apply();
            UI.post(new Runnable() { public void run() {
                busy = false;
                if (fn != null && done != null) done.run();
            }});
        }}, "StradaArea").start();
    }

    private static String lookup(Context c, double lat, double lon, String lang) throws Exception {
        String url = String.format(Locale.US,
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.5f&lon=%.5f&zoom=16&addressdetails=1&accept-language=%s",
            lat, lon, "ar".equals(lang) ? "ar" : "en");
        JSONObject a = new JSONObject(new String(Nav.navGet(c, url, 8000), "UTF-8")).optJSONObject("address");
        if (a == null) return null;
        String[] keys = {"suburb", "quarter", "neighbourhood", "city_district", "county", "town", "village", "city"};
        for (String key : keys) {
            String v = a.optString(key, "").trim();
            int cut = v.indexOf(" - ");   // «السالمية - قطعة 5»: solo el área
            if (cut > 0) v = v.substring(0, cut).trim();
            if (v.length() > 0) return v;
        }
        return null;
    }

    private static String key(double lat, double lon, String lang) {
        return String.format(Locale.US, "%.2f,%.2f|%s", lat, lon, lang);
    }
}
