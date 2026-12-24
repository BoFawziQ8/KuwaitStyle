package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Kuwait Finder 3 vector map: the PACI style sheets (day, night, Arabic/English labels) and sprite
 * bundled in assets/kf, drawn with Canvas from the PACI PACIKFBasemap vector tiles.
 */
final class KfVectorMap {
    static final String TILE_URL = "https://tiles.arcgis.com/tiles/2zwTmDUxTzTVBytU/arcgis/rest/services/PACIKFBasemap/VectorTileServer/tile/{z}/{y}/{x}.pbf";
    private static final int TILE_PX = 512;
    private static final float F = 2f;          // 1 CSS px of the style = 2 px in the 512 bitmap (1 dp on screen)
    private static final int LAND_DAY = 0xFFF7F7F7, LAND_NIGHT = 0xFF232227;

    private KfVectorMap() { }

    static boolean arabic() { return "ar".equals(I18n.lang); }

    static String tileUrl(int z, int x, int y) {
        return TILE_URL.replace("{z}", String.valueOf(z)).replace("{y}", String.valueOf(y)).replace("{x}", String.valueOf(x));
    }

    /** Fondo de las teselas (color de la tierra): la vista lo usa para rellenar las que aún no han llegado. */
    static int land(boolean light) { return light ? LAND_DAY : LAND_NIGHT; }

    static boolean available(Context ctx) {
        try { return sprite(ctx) != null; } catch (Throwable t) { return false; }
    }

    // ── styles and sprite ──

    private static final class Lay {
        char t; String src; int z0, z1; JSONArray fl;
        int c, oc; boolean hasOc; float o = 1f;
        float w; float[] ws; float wb = 1f;
        Paint.Cap cap = Paint.Cap.BUTT; Paint.Join join = Paint.Join.MITER;
        String ic, tx; float ts = 16f; float[] tss; float tsb = 1f; Typeface tf;
        int tc, hc; float hw;
        String ta = "center", tj = "center";
        boolean hasTo; float tox, toy; float ttx, tty;
        boolean tr, ov, io, line, iconMap, textMap;
        float sp; float itx, ity;
    }

    private static final class Style { List<Lay> layers = new ArrayList<Lay>(); }

    private static final HashMap<String, Style> STYLES = new HashMap<String, Style>();
    private static Bitmap SPRITE;
    private static HashMap<String, float[]> SPRITES;   // name → {x, y, w, h, pixelRatio}

    private static synchronized Style style(Context ctx, String name, boolean nightLabels) {
        String key = name + (nightLabels ? "@n" : "@d");
        Style st = STYLES.get(key);
        if (st != null) return st;
        try {
            InputStream in = ctx.getAssets().open("kf/" + name + ".json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONArray ls = new JSONObject(new String(bo.toByteArray(), "UTF-8")).getJSONArray("layers");
            st = new Style();
            boolean labels = name.startsWith("labels_");
            for (int i = 0; i < ls.length(); i++) {
                JSONObject o = ls.getJSONObject(i);
                Lay l = new Lay();
                String t = o.getString("t");
                l.t = t.charAt(0);
                l.src = o.getString("src");
                l.z0 = o.optInt("z0", 0);
                l.z1 = o.optInt("z1", 99);
                if (o.has("fl")) l.fl = o.getJSONArray("fl");
                if (l.t == 'f') {
                    l.c = col(o.getString("c"));
                    if (o.has("oc")) { l.hasOc = true; l.oc = col(o.getString("oc")); }
                    l.o = (float) o.optDouble("o", 1.0);
                } else if (l.t == 'l') {
                    l.c = col(o.getString("c"));
                    if (o.has("w")) { JSONArray a = o.optJSONArray("w"); if (a != null) { l.wb = (float) a.optDouble(0, 1.0); l.ws = stops(a.getJSONArray(1)); l.w = l.ws[1]; } else l.w = (float) o.getDouble("w"); }
                    else l.w = 1f;
                    l.o = (float) o.optDouble("o", 1.0);
                    String cap = o.optString("cap", "butt");
                    l.cap = "round".equals(cap) ? Paint.Cap.ROUND : "square".equals(cap) ? Paint.Cap.SQUARE : Paint.Cap.BUTT;
                    String join = o.optString("join", "miter");
                    l.join = "round".equals(join) ? Paint.Join.ROUND : "bevel".equals(join) ? Paint.Join.BEVEL : Paint.Join.MITER;
                } else {
                    if (o.has("ic")) l.ic = o.optString("ic", null);
                    if (o.has("tx")) l.tx = o.optString("tx", null);
                    if (o.has("ts")) { JSONArray a = o.optJSONArray("ts"); if (a != null) { l.tsb = (float) a.optDouble(0, 1.0); l.tss = stops(a.getJSONArray(1)); l.ts = l.tss[1]; } else l.ts = (float) o.getDouble("ts"); }
                    l.tf = typeface(o.has("fn") ? o.getJSONArray("fn").toString() : "");
                    if (o.has("tc")) l.tc = col(o.getString("tc"));
                    if (o.has("hc")) l.hc = col(o.getString("hc"));
                    l.hw = (float) o.optDouble("hw", 0.0);
                    if (o.has("ta")) l.ta = o.getString("ta");
                    if (o.has("tj")) l.tj = o.getString("tj");
                    if (o.opt("to") instanceof JSONArray) { l.hasTo = true; JSONArray a = o.getJSONArray("to"); l.tox = (float) a.optDouble(0); l.toy = (float) a.optDouble(1); }
                    if (o.opt("tt") instanceof JSONArray) { JSONArray a = o.getJSONArray("tt"); l.ttx = (float) a.optDouble(0); l.tty = (float) a.optDouble(1); }
                    if (o.opt("it") instanceof JSONArray) { JSONArray a = o.getJSONArray("it"); l.itx = (float) a.optDouble(0); l.ity = (float) a.optDouble(1); }
                    l.tr = o.optInt("tr", 0) == 1;
                    l.ov = o.optInt("ov", 0) == 1;
                    l.io = o.optInt("io", 0) == 1;
                    l.line = "line".equals(o.optString("pl", "point"));
                    l.sp = (float) o.optDouble("sp", 0.0);
                    l.iconMap = "map".equals(o.optString("ia", ""));
                    l.textMap = l.line && !"viewport".equals(o.optString("tra", ""));
                    if (labels && nightLabels && l.ic == null && l.tx != null) {
                        l.tc = nightTxt(l.tc);
                        if (o.has("hc")) l.hc = nightHalo(l.hc);
                    }
                }
                st.layers.add(l);
            }
        } catch (Throwable t) {
            android.util.Log.e("KfVectorMap", "style " + key, t);
            st = null;
        }
        if (st != null) STYLES.put(key, st);
        return st;
    }

    private static float[] stops(JSONArray a) throws Exception {
        float[] s = new float[a.length() * 2];
        for (int i = 0; i < a.length(); i++) {
            JSONArray p = a.getJSONArray(i);
            s[i * 2] = (float) p.getDouble(0);
            s[i * 2 + 1] = (float) p.getDouble(1);
        }
        return s;
    }

    private static int col(String hex) {
        return (int) Long.parseLong(hex.substring(1), 16);
    }

    private static int nightTxt(int c) {
        int a = c >>> 24, r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        r = Math.min(255, (int) (r * 0.38f + 158)); g = Math.min(255, (int) (g * 0.38f + 158)); b = Math.min(255, (int) (b * 0.38f + 158));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int nightHalo(int c) {
        int a = c >>> 24, r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        r = (int) (r * 0.16f + 20); g = (int) (g * 0.16f + 21); b = (int) (b * 0.16f + 25);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static Typeface typeface(String stack) {
        String s = stack.toLowerCase(Locale.US);
        boolean cond = s.contains("condensed");
        int style = Typeface.NORMAL;
        if (s.contains("bold") && s.contains("italic")) style = Typeface.BOLD_ITALIC;
        else if (s.contains("bold") || s.contains("black")) style = Typeface.BOLD;
        else if (s.contains("italic")) style = Typeface.ITALIC;
        String fam = s.contains("black") ? "sans-serif-black"
                : cond ? "sans-serif-condensed"
                : s.contains("medium") ? "sans-serif-medium" : "sans-serif";
        try { return Typeface.create(fam, style); } catch (Throwable t) { return Typeface.create(Typeface.SANS_SERIF, style); }
    }

    private static synchronized Bitmap sprite(Context ctx) {
        if (SPRITE != null) return SPRITE;
        try {
            InputStream in = ctx.getAssets().open("kf/sprite.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject j = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            HashMap<String, float[]> m = new HashMap<String, float[]>();
            java.util.Iterator<String> it = j.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONObject e = j.getJSONObject(k);
                m.put(k, new float[]{e.optInt("x", 0), e.optInt("y", 0), e.optInt("width", 0), e.optInt("height", 0), (float) e.optDouble("pixelRatio", 1.0)});
            }
            in = ctx.getAssets().open("kf/sprite.png");
            Bitmap b = BitmapFactory.decodeStream(in);
            in.close();
            if (b == null) return null;
            SPRITES = m;
            SPRITE = b;
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    // ── MVT ──

    private static final class F {
        int type;
        Map<String, Object> props;
        float[] pts;     // px pairs already scaled to the 512 bitmap
        int[] parts;     // start vertex of every point/line/ring
    }

    private static final class Pb {
        byte[] b; int p, e;
        Pb(byte[] b, int p, int e) { this.b = b; this.p = p; this.e = e; }
        int u32() {
            int r = 0, s = 0;
            while (p < e) { int c = b[p++] & 255; r |= (c & 127) << s; if (c < 128) return r; s += 7; }
            return r;
        }
        long u64() {
            long r = 0; int s = 0;
            while (p < e) { int c = b[p++] & 255; r |= (long) (c & 127) << s; if (c < 128) return r; s += 7; }
            return r;
        }
        int f32() {
            int v = (b[p] & 255) | ((b[p + 1] & 255) << 8) | ((b[p + 2] & 255) << 16) | ((b[p + 3] & 255) << 24);
            p += 4; return v;
        }
        long f64() {
            long v = 0;
            for (int i = 0; i < 8; i++) v |= ((long) (b[p + i] & 255)) << (8 * i);
            p += 8; return v;
        }
        void skip(int w) {
            if (w == 0) u32(); else if (w == 1) p += 8; else if (w == 2) { int l = u32(); p += l; } else if (w == 5) p += 4;
        }
        String str(int len) throws Exception { String s = new String(b, p, len, "UTF-8"); p += len; return s; }
    }

    private static Map<String, List<F>> decodeTile(byte[] raw) throws Exception {
        byte[] d = raw;
        if (raw.length > 2 && (raw[0] & 255) == 0x1f && (raw[1] & 255) == 0x8b) {
            GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(raw));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int n;
            while ((n = gz.read(buf)) > 0) bo.write(buf, 0, n);
            gz.close();
            d = bo.toByteArray();
        }
        Map<String, List<F>> map = new HashMap<String, List<F>>();
        Pb t = new Pb(d, 0, d.length);
        while (t.p < t.e) {
            int k = t.u32(); int f = k >> 3, w = k & 7;
            if (f == 3 && w == 2) {
                int len = t.u32(); int end = t.p + len;
                decodeLayer(d, t.p, end, map);
                t.p = end;
            } else t.skip(w);
        }
        return map;
    }

    private static void decodeLayer(byte[] b, int start, int end, Map<String, List<F>> map) {
        String name = null; int extent = 4096;
        List<String> keys = new ArrayList<String>();
        List<Object> vals = new ArrayList<Object>();
        List<int[]> fs = new ArrayList<int[]>();
        Pb l = new Pb(b, start, end);
        while (l.p < l.e) {
            int k = l.u32(); int f = k >> 3, w = k & 7;
            if (f == 1 && w == 2) { int n = l.u32(); try { name = l.str(n); } catch (Exception ex) { return; } }
            else if (f == 2 && w == 2) { int n = l.u32(); fs.add(new int[]{l.p, n}); l.p += n; }
            else if (f == 3 && w == 2) { int n = l.u32(); try { keys.add(l.str(n)); } catch (Exception ex) { return; } }
            else if (f == 4 && w == 2) { int n = l.u32(); vals.add(decodeVal(b, l.p, l.p + n)); l.p += n; }
            else if (f == 5 && w == 0) extent = l.u32();
            else l.skip(w);
        }
        if (name == null || fs.isEmpty()) return;
        float kpx = TILE_PX / (float) Math.max(1, extent);
        List<F> list = new ArrayList<F>(fs.size());
        for (int i = 0; i < fs.size(); i++) {
            int[] s = fs.get(i);
            F ft = decodeFeature(b, s[0], s[0] + s[1], keys, vals, kpx);
            if (ft != null) list.add(ft);
        }
        if (!list.isEmpty()) map.put(name, list);
    }

    private static Object decodeVal(byte[] b, int p, int e) {
        Pb v = new Pb(b, p, e); Object out = null;
        while (v.p < v.e) {
            int k = v.u32(); int f = k >> 3, w = k & 7;
            if (f == 1 && w == 2) { int n = v.u32(); try { out = v.str(n); } catch (Exception ex) { out = ""; } }
            else if (f == 2 && w == 5) out = Float.intBitsToFloat(v.f32());
            else if (f == 3 && w == 1) out = Double.longBitsToDouble(v.f64());
            else if (f == 4 && w == 0) out = (int) v.u64();
            else if (f == 5 && w == 0) out = v.u64();
            else if (f == 6 && w == 0) { long n = v.u64(); out = (int) ((n >>> 1) ^ -(n & 1)); }
            else if (f == 7 && w == 0) out = v.u32() != 0;
            else if (f == 8 && w == 0) out = v.u64();
            else v.skip(w);
        }
        return out;
    }

    private static int[] packed(Pb r) {
        int len = r.u32(); int end = r.p + len;
        int[] tmp = new int[16]; int n = 0;
        while (r.p < end) {
            if (n == tmp.length) tmp = java.util.Arrays.copyOf(tmp, n * 2);
            tmp[n++] = r.u32();
        }
        r.p = end;
        return java.util.Arrays.copyOf(tmp, n);
    }

    private static F decodeFeature(byte[] b, int p, int e, List<String> keys, List<Object> vals, float kpx) {
        Pb r = new Pb(b, p, e);
        int type = 0; int[] tags = null, geom = null;
        while (r.p < r.e) {
            int k = r.u32(); int f = k >> 3, w = k & 7;
            if (f == 2 && w == 2) tags = packed(r);
            else if (f == 4 && w == 2) geom = packed(r);
            else if (f == 3 && w == 0) type = r.u32();
            else r.skip(w);
        }
        if (geom == null || type < 1 || type > 3) return null;
        Map<String, Object> props = new HashMap<String, Object>();
        if (tags != null) {
            for (int i = 0; i + 1 < tags.length; i += 2) {
                if (tags[i] >= 0 && tags[i] < keys.size() && tags[i + 1] >= 0 && tags[i + 1] < vals.size()) {
                    props.put(keys.get(tags[i]), vals.get(tags[i + 1]));
                }
            }
        }
        float[] pts = new float[Math.max(16, geom.length)];
        int np = 0;
        int[] parts = new int[8]; int nparts = 0;
        int px = 0, py = 0, i = 0;
        while (i < geom.length) {
            int cmd = geom[i++]; int op = cmd & 7, cnt = cmd >> 3;
            if (op == 1) {
                for (int c = 0; c < cnt; c++) {
                    if (i + 1 >= geom.length) break;
                    int dx = geom[i++], dy = geom[i++];
                    px += (dx >>> 1) ^ -(dx & 1); py += (dy >>> 1) ^ -(dy & 1);
                    if (np + 2 > pts.length) pts = java.util.Arrays.copyOf(pts, pts.length * 2);
                    pts[np++] = px * kpx; pts[np++] = py * kpx;
                    if (nparts == parts.length) parts = java.util.Arrays.copyOf(parts, nparts * 2);
                    parts[nparts++] = (np - 2) / 2;
                }
            } else if (op == 2) {
                for (int c = 0; c < cnt; c++) {
                    if (i + 1 >= geom.length) break;
                    int dx = geom[i++], dy = geom[i++];
                    px += (dx >>> 1) ^ -(dx & 1); py += (dy >>> 1) ^ -(dy & 1);
                    if (np + 2 > pts.length) pts = java.util.Arrays.copyOf(pts, pts.length * 2);
                    pts[np++] = px * kpx; pts[np++] = py * kpx;
                }
            }
        }
        if (np == 0 || nparts == 0) return null;
        F f = new F();
        f.type = type; f.props = props;
        f.pts = java.util.Arrays.copyOf(pts, np);
        f.parts = java.util.Arrays.copyOf(parts, nparts);
        return f;
    }

    // ── filters ──

    private static boolean match(JSONArray fl, F f) {
        if (fl == null) return true;
        try {
            String op = fl.getString(0);
            if ("all".equals(op)) {
                for (int i = 1; i < fl.length(); i++) if (!match(fl.getJSONArray(i), f)) return false;
                return true;
            }
            if ("any".equals(op)) {
                for (int i = 1; i < fl.length(); i++) if (match(fl.getJSONArray(i), f)) return true;
                return false;
            }
            Object pv = prop(f, fl.getString(1));
            if ("==".equals(op)) return eq(pv, fl.get(2));
            if ("!=".equals(op)) return !eq(pv, fl.get(2));
            if ("!in".equals(op)) {
                for (int i = 2; i < fl.length(); i++) if (eq(pv, fl.get(i))) return false;
                return true;
            }
            if ("in".equals(op)) {
                for (int i = 2; i < fl.length(); i++) if (eq(pv, fl.get(i))) return true;
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static Object prop(F f, String name) {
        if ("$type".equals(name)) return f.type == 1 ? "Point" : f.type == 2 ? "LineString" : "Polygon";
        return f.props.get(name);
    }

    private static boolean eq(Object pv, Object fv) {
        if (pv == null || fv == null) return pv == null && fv == null;
        if (pv instanceof Number && fv instanceof Number) return ((Number) pv).doubleValue() == ((Number) fv).doubleValue();
        if (pv instanceof Number) { try { return ((Number) pv).doubleValue() == Double.parseDouble(fv.toString()); } catch (Exception e) { } }
        if (fv instanceof Number) { try { return Double.parseDouble(pv.toString()) == ((Number) fv).doubleValue(); } catch (Exception e) { } }
        return pv.toString().equals(fv.toString());
    }

    private static String strProp(F f, String name) {
        Object v = "".equals(name) ? null : f.props.get(name);
        return v == null ? null : v.toString();
    }

    private static String subst(String tpl, F f) {
        int i = tpl.indexOf('{');
        if (i < 0) return tpl;
        StringBuilder sb = new StringBuilder();
        int last = 0;
        while (i >= 0) {
            int j = tpl.indexOf('}', i + 1);
            if (j < 0) break;
            String v = strProp(f, tpl.substring(i + 1, j));
            if (v == null) return null;
            sb.append(tpl, last, i).append(v);
            last = j + 1;
            i = tpl.indexOf('{', last);
        }
        sb.append(tpl, last, tpl.length());
        return sb.toString();
    }

    // ── render ──

    static Bitmap render(Context ctx, int z, int x, int y, byte[] pbf, boolean light, boolean ar) {
        try {
            if (sprite(ctx) == null) return null;
            Style base = style(ctx, light ? "light" : "dark", false);
            Style lab = style(ctx, ar ? "labels_ar" : "labels_en", !light);
            if (base == null || lab == null) return null;
            Map<String, List<F>> data = decodeTile(pbf);
            Bitmap bmp = Bitmap.createBitmap(TILE_PX, TILE_PX, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.drawColor(light ? LAND_DAY : LAND_NIGHT);
            R r = new R(c);
            r.drawStyle(base, data, z);
            r.drawStyle(lab, data, z);
            return bmp;
        } catch (Throwable t) {
            android.util.Log.e("KfVectorMap", "render " + ar + " " + light, t);
            return null;
        }
    }

    private static float stopVal(float v, float[] s, float b, int z) {
        if (s == null) return v;
        if (z <= s[0]) return s[1];
        if (z >= s[s.length - 2]) return s[s.length - 1];
        for (int i = 0; i + 3 < s.length; i += 2) {
            if (z <= s[i + 2]) {
                float z0 = s[i], z1 = s[i + 2], v0 = s[i + 1], v1 = s[i + 3];
                float t = (z - z0) / (z1 - z0);
                if (b != 1f && b > 0f) t = ((float) Math.pow(b, z - z0) - 1f) / ((float) Math.pow(b, z1 - z0) - 1f);
                return v0 + (v1 - v0) * t;
            }
        }
        return s[s.length - 1];
    }

    private static int withAlpha(int c, float o) {
        int a = c >>> 24;
        if (o < 1f) a = Math.max(0, Math.min(255, Math.round(a * o)));
        return (c & 0x00FFFFFF) | (a << 24);
    }

    private static final class LabelBox {
        String[] lines; float[] widths;
        float left, top, boxW, boxH, base0, lh;
    }

    private static final class R {
        final Canvas c;
        final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint lineP = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint haloP = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint iconP = new Paint(Paint.FILTER_BITMAP_FLAG);
        final Path path = new Path();
        final Rect srcR = new Rect(), dstR = new Rect();
        final ArrayList<RectF> placed = new ArrayList<RectF>();

        R(Canvas c) {
            this.c = c;
            lineP.setStyle(Paint.Style.STROKE);
            haloP.setStyle(Paint.Style.STROKE);
            haloP.setStrokeJoin(Paint.Join.ROUND);
            haloP.setStrokeCap(Paint.Cap.ROUND);
            textP.setStyle(Paint.Style.FILL);
            fillP.setStyle(Paint.Style.FILL);
        }

        void drawStyle(Style st, Map<String, List<F>> data, int z) {
            for (int li = 0; li < st.layers.size(); li++) {
                Lay l = st.layers.get(li);
                if (z < l.z0 || z >= l.z1) continue;
                List<F> fs = data.get(l.src);
                if (fs == null || fs.isEmpty()) continue;
                if (l.t == 'f') drawFills(l, fs);
                else if (l.t == 'l') drawLines(l, fs, z);
                else drawSymbols(l, fs, z);
            }
        }

        void drawFills(Lay l, List<F> fs) {
            path.reset();
            path.setFillType(Path.FillType.EVEN_ODD);
            boolean any = false;
            for (int i = 0; i < fs.size(); i++) {
                F f = fs.get(i);
                if (f.type != 3 || !match(l.fl, f)) continue;
                int nv = f.pts.length / 2;
                float[] p = f.pts;
                for (int k = 0; k < f.parts.length; k++) {
                    int s = f.parts[k], e = k + 1 < f.parts.length ? f.parts[k + 1] : nv;
                    if (e - s < 3) continue;
                    path.moveTo(p[s * 2], p[s * 2 + 1]);
                    for (int v = s + 1; v < e; v++) path.lineTo(p[v * 2], p[v * 2 + 1]);
                    path.close();
                    any = true;
                }
            }
            if (!any) return;
            fillP.setColor(withAlpha(l.c, l.o));
            c.drawPath(path, fillP);
            if (l.hasOc && (l.oc >>> 24) != 0) {
                lineP.setColor(l.oc);
                lineP.setStrokeWidth(F);
                lineP.setStrokeJoin(Paint.Join.ROUND);
                lineP.setStrokeCap(Paint.Cap.ROUND);
                c.drawPath(path, lineP);
            }
        }

        void drawLines(Lay l, List<F> fs, int z) {
            path.reset();
            boolean any = false;
            for (int i = 0; i < fs.size(); i++) {
                F f = fs.get(i);
                if (f.type != 2 || !match(l.fl, f)) continue;
                int nv = f.pts.length / 2;
                float[] p = f.pts;
                for (int k = 0; k < f.parts.length; k++) {
                    int s = f.parts[k], e = k + 1 < f.parts.length ? f.parts[k + 1] : nv;
                    if (e - s < 2) continue;
                    path.moveTo(p[s * 2], p[s * 2 + 1]);
                    for (int v = s + 1; v < e; v++) path.lineTo(p[v * 2], p[v * 2 + 1]);
                    any = true;
                }
            }
            if (!any) return;
            float w = stopVal(l.w, l.ws, l.wb, z);
            if (w <= 0f) return;
            lineP.setColor(withAlpha(l.c, l.o));
            lineP.setStrokeWidth(w * F);
            lineP.setStrokeCap(l.cap);
            lineP.setStrokeJoin(l.join);
            c.drawPath(path, lineP);
        }

        void drawSymbols(Lay l, List<F> fs, int z) {
            textP.setTypeface(l.tf);
            haloP.setTypeface(l.tf);
            float size = stopVal(l.ts, l.tss, l.tsb, z) * F;
            textP.setTextSize(size);
            haloP.setTextSize(size);
            textP.setColor(l.tc);
            haloP.setColor(l.hc);
            haloP.setStrokeWidth(l.hw * F * 2f);
            for (int i = 0; i < fs.size(); i++) {
                F f = fs.get(i);
                if (!match(l.fl, f)) continue;
                String iconName = l.ic != null ? subst(l.ic, f) : null;
                float[] se = iconName != null && SPRITES != null ? SPRITES.get(iconName) : null;
                String text = l.tx != null ? subst(l.tx, f) : null;
                if (text != null && text.length() == 0) text = null;
                if (se == null && text == null) continue;
                if (l.line) {
                    if (f.type != 2) continue;
                    placeLine(l, f, se, text, size);
                } else {
                    if (f.type != 1) continue;
                    int nv = f.pts.length / 2;
                    for (int k = 0; k < f.parts.length; k++) {
                        int v = f.parts[k];
                        if (v >= nv) continue;
                        placePoint(l, f, f.pts[v * 2], f.pts[v * 2 + 1], se, text, size);
                    }
                }
            }
        }

        void drawIcon(Lay l, float[] se, float px, float py, float ang, boolean rotate) {
            Bitmap sp = SPRITE;
            if (sp == null || se == null) return;
            float ix = px + l.itx * F, iy = py + l.ity * F;
            float pr = se[4] > 0 ? se[4] : 1f;
            float dw = se[2] * F / pr, dh = se[3] * F / pr;
            srcR.set((int) se[0], (int) se[1], (int) (se[0] + se[2]), (int) (se[1] + se[3]));
            dstR.set(Math.round(ix - dw / 2f), Math.round(iy - dh / 2f), Math.round(ix + dw / 2f), Math.round(iy + dh / 2f));
            if (rotate && ang != 0f) {
                c.save();
                c.rotate(ang, ix, iy);
                c.drawBitmap(sp, srcR, dstR, iconP);
                c.restore();
            } else c.drawBitmap(sp, srcR, dstR, iconP);
        }

        void placePoint(Lay l, F f, float px, float py, float[] se, String text, float size) {
            float ang = 0f;
            if (text != null) {
                if (l.tr) {
                    Object a = f.props.get("_label_angle");
                    if (a instanceof Number) ang = ((Number) a).floatValue();
                    else if (a != null) { try { ang = Float.parseFloat(a.toString()); } catch (Exception ignored) { } }
                }
            } else if (se == null) return;
            LabelBox b = text != null ? layout(l, text, size) : null;
            float dx = (l.hasTo ? l.tox * size : 0f) + l.ttx * F;
            float dy = (l.hasTo ? l.toy * size : 0f) + l.tty * F;
            boolean allow = b == null ? l.io : l.ov;
            if (!allow) {
                RectF r = b != null ? bounds(px + dx, py + dy, b, ang) : null;
                if (se != null) {
                    float pr = se[4] > 0 ? se[4] : 1f;
                    float hw = se[2] * F / pr / 2f, hh = se[3] * F / pr / 2f;
                    float ix = px + l.itx * F, iy = py + l.ity * F;
                    RectF ir = new RectF(ix - hw, iy - hh, ix + hw, iy + hh);
                    if (r == null) r = ir;
                    else r = new RectF(Math.min(r.left, ir.left), Math.min(r.top, ir.top), Math.max(r.right, ir.right), Math.max(r.bottom, ir.bottom));
                }
                if (r != null) {
                    if (collides(r)) return;
                    placed.add(r);
                }
            }
            if (se != null) drawIcon(l, se, px, py, 0f, false);
            if (b != null) drawLabel(l, px, py, dx, dy, ang, b);
        }

        void placeLine(Lay l, F f, float[] se, String text, float size) {
            float[] p = f.pts;
            int nv = p.length / 2;
            if (l.sp > 0f && se != null) {
                float step = l.sp * F;
                for (int k = 0; k < f.parts.length; k++) {
                    int s = f.parts[k], e = k + 1 < f.parts.length ? f.parts[k + 1] : nv;
                    float len = partLen(p, s, e);
                    if (len <= 0f) continue;
                    for (float d = step * 0.5f; d < len; d += step) {
                        float[] pa = pointAt(p, s, e, d);
                        if (text != null) {
                            LabelBox b = layout(l, text, size);
                            float dx = (l.hasTo ? l.tox * size : 0f) + l.ttx * F;
                            float dy = (l.hasTo ? l.toy * size : 0f) + l.tty * F;
                            float ang = l.textMap ? upright(pa[2]) : 0f;
                            if (!l.ov) {
                                RectF r = bounds(pa[0] + dx, pa[1] + dy, b, ang);
                                RectF ir = iconRect(l, se, pa[0], pa[1]);
                                if (ir != null) r = new RectF(Math.min(r.left, ir.left), Math.min(r.top, ir.top), Math.max(r.right, ir.right), Math.max(r.bottom, ir.bottom));
                                if (collides(r)) continue;
                                placed.add(r);
                            }
                            drawIcon(l, se, pa[0], pa[1], pa[2], l.iconMap);
                            drawLabel(l, pa[0], pa[1], dx, dy, ang, b);
                        } else {
                            if (!l.io) {
                                RectF ir = iconRect(l, se, pa[0], pa[1]);
                                if (ir != null) { if (collides(ir)) continue; placed.add(ir); }
                            }
                            drawIcon(l, se, pa[0], pa[1], pa[2], l.iconMap);
                        }
                    }
                }
                return;
            }
            int bs = -1, be = -1; float bl = 0f;
            for (int k = 0; k < f.parts.length; k++) {
                int s = f.parts[k], e = k + 1 < f.parts.length ? f.parts[k + 1] : nv;
                float len = partLen(p, s, e);
                if (len > bl) { bl = len; bs = s; be = e; }
            }
            if (bs < 0 || bl < 1f) return;
            if (text == null) {
                float[] pa = pointAt(p, bs, be, bl * 0.5f);
                if (!l.io) {
                    RectF ir = iconRect(l, se, pa[0], pa[1]);
                    if (ir != null) { if (collides(ir)) return; placed.add(ir); }
                }
                drawIcon(l, se, pa[0], pa[1], pa[2], l.iconMap);
                return;
            }
            LabelBox b = layout(l, text, size);
            float[] fr = {0.5f, 0.4f, 0.6f, 0.3f, 0.7f, 0.2f, 0.8f};
            float[] chosen = null; float cang = 0f; RectF cr = null;
            for (int i = 0; i < fr.length; i++) {
                float[] pa = pointAt(p, bs, be, bl * fr[i]);
                float ang = upright(pa[2]);
                RectF r = bounds(pa[0], pa[1], b, ang);
                if (r.left < 1 || r.top < 1 || r.right > TILE_PX - 1 || r.bottom > TILE_PX - 1) continue;
                if (se != null) {
                    RectF ir = iconRect(l, se, pa[0], pa[1]);
                    if (ir != null) r = new RectF(Math.min(r.left, ir.left), Math.min(r.top, ir.top), Math.max(r.right, ir.right), Math.max(r.bottom, ir.bottom));
                }
                if (!l.ov && collides(r)) continue;
                chosen = pa; cang = ang; cr = r;
                break;
            }
            if (chosen == null) return;
            if (!l.ov && cr != null) placed.add(cr);
            float dx = (l.hasTo ? l.tox * size : 0f) + l.ttx * F;
            float dy = (l.hasTo ? l.toy * size : 0f) + l.tty * F;
            drawLabel(l, chosen[0], chosen[1], dx, dy, cang, b);
            if (se != null) drawIcon(l, se, chosen[0], chosen[1], 0f, false);
        }

        RectF iconRect(Lay l, float[] se, float px, float py) {
            if (se == null) return null;
            float pr = se[4] > 0 ? se[4] : 1f;
            float hw = se[2] * F / pr / 2f, hh = se[3] * F / pr / 2f;
            float ix = px + l.itx * F, iy = py + l.ity * F;
            return new RectF(ix - hw, iy - hh, ix + hw, iy + hh);
        }

        LabelBox layout(Lay l, String text, float size) {
            LabelBox b = new LabelBox();
            b.lines = text.split("\n", -1);
            b.widths = new float[b.lines.length];
            float maxW = 0f;
            for (int i = 0; i < b.lines.length; i++) {
                float w = textP.measureText(b.lines[i]);
                b.widths[i] = w;
                if (w > maxW) maxW = w;
            }
            Paint.FontMetrics fm = textP.getFontMetrics();
            b.lh = (fm.descent - fm.ascent) * 1.12f;
            b.boxW = maxW;
            b.boxH = b.lh * b.lines.length;
            String a = l.ta;
            b.left = a.contains("left") ? 0f : a.contains("right") ? -b.boxW : -b.boxW / 2f;
            b.top = a.startsWith("top") ? 0f : a.startsWith("bottom") ? -b.boxH : -b.boxH / 2f;
            b.base0 = -fm.ascent + (b.lh - (fm.descent - fm.ascent)) / 2f;
            return b;
        }

        void drawLabel(Lay l, float px, float py, float dx, float dy, float ang, LabelBox b) {
            if ((l.tc >>> 24) == 0) return;
            boolean halo = l.hw > 0f && (l.hc >>> 24) != 0;
            c.save();
            c.translate(px + dx, py + dy);
            if (ang != 0f) c.rotate(ang);
            for (int i = 0; i < b.lines.length; i++) {
                float lx = b.left;
                if ("right".equals(l.tj)) lx = b.left + b.boxW - b.widths[i];
                else if (!"left".equals(l.tj)) lx = b.left + (b.boxW - b.widths[i]) / 2f;
                float by = b.top + b.base0 + i * b.lh;
                if (halo) c.drawText(b.lines[i], lx, by, haloP);
                c.drawText(b.lines[i], lx, by, textP);
            }
            c.restore();
        }

        RectF bounds(float ax, float ay, LabelBox b, float ang) {
            float x0 = b.left, x1 = b.left + b.boxW, y0 = b.top, y1 = b.top + b.boxH;
            if (ang == 0f) return new RectF(ax + x0, ay + y0, ax + x1, ay + y1);
            double rad = Math.toRadians(ang);
            float cs = (float) Math.cos(rad), sn = (float) Math.sin(rad);
            float minx = Float.MAX_VALUE, miny = Float.MAX_VALUE, maxx = -Float.MAX_VALUE, maxy = -Float.MAX_VALUE;
            float[] cx = {x0, x1, x1, x0}, cy = {y0, y0, y1, y1};
            for (int i = 0; i < 4; i++) {
                float rx = ax + cx[i] * cs - cy[i] * sn, ry = ay + cx[i] * sn + cy[i] * cs;
                if (rx < minx) minx = rx; if (rx > maxx) maxx = rx;
                if (ry < miny) miny = ry; if (ry > maxy) maxy = ry;
            }
            return new RectF(minx, miny, maxx, maxy);
        }

        boolean collides(RectF r) {
            float l = r.left - 2, t = r.top - 2, rr = r.right + 2, b = r.bottom + 2;
            for (int i = 0; i < placed.size(); i++) {
                RectF q = placed.get(i);
                if (l < q.right + 2 && rr > q.left - 2 && t < q.bottom + 2 && b > q.top - 2) return true;
            }
            return false;
        }
    }

    private static float partLen(float[] p, int s, int e) {
        float len = 0f;
        for (int v = s + 1; v < e; v++) {
            float dx = p[v * 2] - p[(v - 1) * 2], dy = p[v * 2 + 1] - p[(v - 1) * 2 + 1];
            len += (float) Math.sqrt(dx * dx + dy * dy);
        }
        return len;
    }

    private static float[] pointAt(float[] p, int s, int e, float d) {
        float acc = 0f;
        for (int v = s + 1; v < e; v++) {
            float x0 = p[(v - 1) * 2], y0 = p[(v - 1) * 2 + 1], x1 = p[v * 2], y1 = p[v * 2 + 1];
            float dx = x1 - x0, dy = y1 - y0;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 0.01f) continue;
            if (d <= acc + len || v == e - 1) {
                float t = Math.max(0f, Math.min(1f, (d - acc) / len));
                return new float[]{x0 + dx * t, y0 + dy * t, (float) Math.toDegrees(Math.atan2(dy, dx))};
            }
            acc += len;
        }
        return new float[]{p[s * 2], p[s * 2 + 1], 0f};
    }

    private static float upright(float a) {
        while (a > 90f) a -= 180f;
        while (a < -90f) a += 180f;
        return a;
    }
}
