package com.stradaos.launcher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;

/**
 * País bajo la posición del coche, para el saludo con la bandera al salir de Kuwait.
 * Primero busca en los polígonos incluidos (sin internet: toda la región alcanzable por carretera);
 * si el punto queda lejos, pregunta a BigDataCloud (el mismo servicio inverso del clima).
 */
final class Countries {
    static final class Info {
        final String iso, en, ar;
        Info(String iso, String en, String ar) { this.iso = iso; this.en = en; this.ar = ar; }
        String name(boolean arabic) {
            if (arabic && ar != null && ar.length() > 0) return ar;
            if (en != null && en.length() > 0) return en;
            return iso.toUpperCase(Locale.US);
        }
    }

    private static final class Ring {
        Info info;
        float[] xs, ys;
        float minX = 180, minY = 90, maxX = -180, maxY = -90;
    }

    private static ArrayList<Ring> rings;
    private static HashMap<String, Info> table;

    private static synchronized void load(Context c) {
        if (table != null) return;
        HashMap<String, Info> t = new HashMap<String, Info>();
        ArrayList<Ring> rs = new ArrayList<Ring>();
        try {
            InputStream in = c.getAssets().open("countries.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONArray a = new JSONObject(new String(bo.toByteArray(), "UTF-8")).optJSONArray("countries");
            if (a != null) for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String iso = o.optString("i", "");
                if (iso.length() == 0) continue;
                Info info = new Info(iso, o.optString("e", ""), o.optString("a", ""));
                t.put(iso, info);
                JSONArray ps = o.optJSONArray("p");
                if (ps == null) continue;
                for (int k = 0; k < ps.length(); k++) {
                    JSONArray r = ps.getJSONArray(k);
                    int m = r.length() / 2;
                    if (m < 3) continue;
                    Ring g = new Ring();
                    g.info = info;
                    g.xs = new float[m];
                    g.ys = new float[m];
                    for (int p = 0; p < m; p++) {
                        float x = (float) r.getDouble(p * 2), y = (float) r.getDouble(p * 2 + 1);
                        g.xs[p] = x;
                        g.ys[p] = y;
                        if (x < g.minX) g.minX = x;
                        if (x > g.maxX) g.maxX = x;
                        if (y < g.minY) g.minY = y;
                        if (y > g.maxY) g.maxY = y;
                    }
                    rs.add(g);
                }
            }
        } catch (Throwable ignored) { }
        table = t;
        rings = rs;
    }

    private static boolean inside(Ring g, double lat, double lon) {
        if (lon < g.minX || lon > g.maxX || lat < g.minY || lat > g.maxY) return false;
        boolean in = false;
        float[] xs = g.xs, ys = g.ys;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            float xi = xs[i], yi = ys[i], xj = xs[j], yj = ys[j];
            if (((yi > lat) != (yj > lat)) && (lon < (xj - xi) * (lat - yi) / (yj - yi) + xi)) in = !in;
        }
        return in;
    }

    /** Distancia (en grados) al polígono más cercano, como mucho maxDeg: cubre los huecos mínimos de la simplificación. */
    private static Info nearest(double lat, double lon, double maxDeg) {
        double best = maxDeg * maxDeg;
        Info hit = null;
        for (Ring g : rings) {
            double ax = lon < g.minX ? g.minX - lon : lon > g.maxX ? lon - g.maxX : 0;
            double ay = lat < g.minY ? g.minY - lat : lat > g.maxY ? lat - g.maxY : 0;
            if (ax * ax + ay * ay > best) continue;
            float[] xs = g.xs, ys = g.ys;
            for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
                double dx = xs[i] - xs[j], dy = ys[i] - ys[j];
                double l2 = dx * dx + dy * dy;
                double t = l2 == 0 ? 0 : ((lon - xs[j]) * dx + (lat - ys[j]) * dy) / l2;
                if (t < 0) t = 0; else if (t > 1) t = 1;
                double px = xs[j] + t * dx - lon, py = ys[j] + t * dy - lat;
                double d = px * px + py * py;
                if (d < best) { best = d; hit = g.info; }
            }
        }
        return hit;
    }

    /** Búsqueda sin internet en los polígonos incluidos (null si el punto queda fuera de la zona). */
    static Info offline(Context c, double lat, double lon) {
        load(c);
        for (Ring g : rings) if (inside(g, lat, lon)) return g.info;
        return nearest(lat, lon, 0.75);
    }

    /** Consulta inversa por internet (BigDataCloud), para puntos fuera de los polígonos incluidos. */
    static Info online(Context c, double lat, double lon, boolean arabic) {
        load(c);
        for (String scheme : Canal.PLAY ? new String[]{"https://"} : new String[]{"https://", "http://"}) {
            boolean plain = scheme.startsWith("http:");
            String q = String.format(Locale.US,
                    "api.bigdatacloud.net/data/reverse-geocode-client?latitude=%s&longitude=%s&localityLanguage=%s",
                    Weather.coord(lat, plain), Weather.coord(lon, plain), arabic ? "ar" : "en");
            try {
                JSONObject o = new JSONObject(new String(Net.get(scheme + q, 8000), "UTF-8"));
                String cc = o.optString("countryCode", "").trim().toLowerCase(Locale.US);
                if (cc.length() != 2) continue;
                Info known = table.get(cc);
                if (known != null) return known;
                String nm = o.optString("countryName", "").trim();
                if (nm.length() == 0) nm = cc.toUpperCase(Locale.US);
                return new Info(cc, nm, nm);
            } catch (Throwable ignored) { }
        }
        return null;
    }

    /** País de la posición: primero sin internet, después por internet. */
    static Info locate(Context c, double lat, double lon, boolean arabic) {
        Info i = offline(c, lat, lon);
        return i != null ? i : online(c, lat, lon, arabic);
    }

    static Info byIso(Context c, String iso) {
        load(c);
        return iso == null ? null : table.get(iso.trim().toLowerCase(Locale.US));
    }
}
