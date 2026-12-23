package com.stradaos.launcher;

import android.app.Activity;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1.0.38: opciones de ruta y tráfico de la página pública de Google Maps (direcciones), leída en un WebView
 * fuera de la pantalla. No usa cuenta ni clave: es la misma página que se abre en el navegador.
 * Obtiene, por cada opción: duración, distancia, «por dónde va» (via / عبر) y la nota de tráfico.
 */
final class GoogleTraffic {
    static final String TAG = "KSGT";
    private static final int POLL_MS = 1300, TIMEOUT_MS = 28000;
    // con UA de móvil Google da una sola ruta y cambia el orden de los textos; con UA de escritorio lista todas las opciones
    private static final String UA_DESKTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    static class Option {
        public int durSec, distM;            // duración y distancia que da Google Maps
        public String via = "", note = "";    // calles principales y nota de tráfico
        public String[] keys = new String[0]; // palabras de «via» normalizadas para emparejar calles
    }

    interface Cb { void onOptions(List<Option> opts, String error); }

    private static Handler handler;
    private static WebView web;
    private static Cb cb;
    private static long startedAt;
    private static boolean done;

    private static final Pattern EN_H = Pattern.compile("^(\\d+)\\s*(?:h|hr|hrs|hour|hours)\\s*(?:(\\d+)\\s*(?:m|min|mins|minute|minutes))?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern EN_M = Pattern.compile("^(\\d+)\\s*(?:m|min|mins|minute|minutes)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern AR_H = Pattern.compile("^(?:(\\d+)\\s*)?(?:ساعة|ساعات|ساعتان|ساعتين|ساعة واحدة)\\s*(?:و\\s*)?(?:(\\d+)\\s*(?:دقيقة|دقائق|دقيقتان|دقيقتين))?$");
    private static final Pattern AR_M = Pattern.compile("^(\\d+)\\s*(?:دقيقة|دقائق|دقيقتان|دقيقتين)$");
    private static final Pattern DIST = Pattern.compile("^([0-9]+(?:[.,][0-9]+)?)\\s*(km|kms|كلم|كم|m|متر|أمتار|م)$", Pattern.CASE_INSENSITIVE);

    private static final List<String> UI_LABELS = Arrays.asList(
            "details", "preview", "best", "view more", "copy link", "leave now", "options", "add destination",
            "التفاصيل", "معاينة", "الأفضل", "عرض المزيد", "نسخ الرابط", "المغادرة الآن", "الخيارات", "إضافة وجهة");

    private static final List<String> STOP = Arrays.asList(
            // inglés
            "via", "and", "the", "to", "of", "on", "in", "at", "st", "street", "road", "rd", "route", "way",
            "ave", "avenue", "blvd", "boulevard", "hwy", "highway", "dr", "drive", "ln", "lane", "toward",
            // árabe (normalizado: sin «ال» ni tashkeel y con alef/ya/ha unificadas)
            "عبر", "و", "في", "من", "علي", "الي", "شارع", "طريق", "مسار", "جاده", "دوار", "تقاطع", "بن",
            "ابن", "باتجاه", "امتداد", "ناحيه", "قبل", "بعد", "حتي", "مع");

    // ───────────────────────── lectura de la página ─────────────────────────

    static void fetch(Activity act, double oLat, double oLon, double dLat, double dLon, final Cb callback) {
        cancel();
        cb = callback;
        handler = new Handler(Looper.getMainLooper());
        String lang = "ar".equals(I18n.lang) ? "ar" : "en";
        final String url = String.format(Locale.US,
                "https://www.google.com/maps/dir/?api=1&origin=%.6f,%.6f&destination=%.6f,%.6f&travelmode=driving&hl=%s&gl=kw",
                oLat, oLon, dLat, dLon, lang);
        try {
            final WebView w = new WebView(act);
            web = w;
            w.setBackgroundColor(0);
            WebSettings ws = w.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setUserAgentString(UA_DESKTOP);
            ws.setDomStorageEnabled(true);
            ws.setGeolocationEnabled(false);
            ws.setSaveFormData(false);
            ws.setSupportZoom(false);
            ws.setBuiltInZoomControls(false);
            ws.setDisplayZoomControls(false);
            if (Build.VERSION.SDK_INT >= 21) ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
            w.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView v, String u) {
                    if (u == null) return true;
                    String l = u.toLowerCase(Locale.US);
                    return !(l.startsWith("https://www.google.com/") || l.startsWith("https://google.com/")
                            || l.startsWith("https://maps.google.com/") || l.startsWith("https://consent."));
                }
                @Override public void onPageFinished(WebView v, String u) {
                    Log.i(TAG, "finished " + u);
                }
            });
            w.setWebChromeClient(new WebChromeClient() {
                @Override public boolean onJsAlert(WebView v, String u, String msg, JsResult r) { r.cancel(); return true; }
                @Override public boolean onJsConfirm(WebView v, String u, String msg, JsResult r) { r.cancel(); return true; }
            });
            ViewGroup root = (ViewGroup) act.findViewById(android.R.id.content);
            int ww = Math.max(360, root.getWidth()), hh = Math.max(360, root.getHeight());
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ww, hh);
            lp.leftMargin = -ww;   // fuera de la pantalla: no se ve ni recibe toques
            root.addView(w, lp);
            startedAt = SystemClock.elapsedRealtime();
            done = false;
            w.loadUrl(url);
            Log.i(TAG, "load " + url);
            handler.postDelayed(poll, POLL_MS);
        } catch (Throwable e) {
            finish(null, String.valueOf(e));
        }
    }

    static void cancel() {
        done = true;
        if (handler != null) { handler.removeCallbacks(poll); handler = null; }
        destroyWeb();
        cb = null;
    }

    private static void destroyWeb() {
        WebView w = web;
        web = null;
        if (w == null) return;
        try { w.stopLoading(); } catch (Throwable ignored) { }
        try {
            ViewGroup p = (ViewGroup) w.getParent();
            if (p != null) p.removeView(w);
        } catch (Throwable ignored) { }
        try { w.destroy(); } catch (Throwable ignored) { }
    }

    private static void finish(List<Option> opts, String error) {
        if (done) return;
        done = true;
        if (handler != null) handler.removeCallbacks(poll);
        destroyWeb();
        Cb c = cb;
        cb = null;
        if (c != null) c.onOptions(opts, error);
    }

    /** Todos los textos visibles, uno por línea (nodos de texto), para leer las tarjetas de ruta sin depender del diseño. */
    private static final String JS_DUMP =
            "(function(){var o=[];var it=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);var n;while(n=it.nextNode()){"
            + "var t=(n.nodeValue||'').replace(/\\s+/g,' ').trim();if(!t)continue;var p=n.parentElement;if(!p)continue;"
            + "var s=getComputedStyle(p);if(s.display==='none'||s.visibility==='hidden')continue;o.push(t);}return o.join('\\n');})()";

    private static final Runnable poll = new Runnable() {
        @Override public void run() {
            if (done || web == null) return;
            final WebView w = web;
            w.evaluateJavascript(JS_DUMP, new ValueCallback<String>() {
                @Override public void onReceiveValue(String val) {
                    if (done || w != web) return;
                    String text = decodeJson(val);
                    List<Option> opts = parse(text);
                    long el = SystemClock.elapsedRealtime() - startedAt;
                    if (!opts.isEmpty()) {
                        Option bestOpt = opts.get(0);
                        for (Option o : opts) if (o.durSec < bestOpt.durSec) bestOpt = o;
                        boolean notePending = bestOpt.note == null || bestOpt.note.length() == 0;
                        if (notePending && el < 4200) {   // la nota de tráfico puede pintarse en la siguiente lectura
                            if (handler != null) handler.postDelayed(poll, POLL_MS);
                            return;
                        }
                        Log.i(TAG, "got " + opts.size() + " in " + el + "ms :: " + describe(opts));
                        logText(text);
                        finish(opts, null);
                        return;
                    }
                    if (el >= TIMEOUT_MS) {
                        Log.i(TAG, "timeout in " + el + "ms len=" + text.length());
                        logText(text);
                        finish(null, "timeout");
                        return;
                    }
                    if (handler != null) handler.postDelayed(poll, POLL_MS);
                }
            });
        }
    };

    private static String decodeJson(String v) {
        if (v == null || v.length() == 0) return "";
        try {
            Object o = new JSONTokener(v).nextValue();
            return o instanceof String ? (String) o : "";
        } catch (Throwable e) {
            return "";
        }
    }

    /** Vuelca el texto leído en trozos que quepan en una línea de logcat. */
    private static void logText(String text) {
        String t = text.replace('\n', '|');
        for (int i = 0; i < t.length(); i += 1200) {
            Log.i(TAG, "text[" + i + "] " + t.substring(i, Math.min(t.length(), i + 1200)));
        }
    }

    private static String describe(List<Option> opts) {
        StringBuilder b = new StringBuilder();
        for (Option o : opts) {
            if (b.length() > 0) b.append(" || ");
            b.append(o.durSec / 60).append("m/").append(o.distM / 1000).append("km via=").append(o.via).append(" note=").append(o.note);
        }
        return b.toString();
    }

    // ───────────────────────── análisis del texto ─────────────────────────

    static List<Option> parse(String text) {
        List<Option> out = new ArrayList<Option>();
        if (text == null || text.length() == 0) return out;
        String[] raw = text.split("\n");
        List<String> lines = new ArrayList<String>(raw.length);
        for (String l : raw) {
            String c = clean(l);
            if (c.length() > 0) lines.add(c);
        }
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i);
            int dur = parseDur(l);
            if (dur <= 0) continue;
            if (i + 1 >= lines.size()) break;
            int dist = parseDist(lines.get(i + 1));
            if (dist < 0) continue;
            Option o = new Option();
            o.durSec = dur;
            o.distM = dist;
            int j = i + 2;
            if (j < lines.size()) {
                String v = lines.get(j);
                String low = v.toLowerCase(Locale.US);
                // «via» / «عبر» puede venir en la misma línea que las calles o en su propia línea justo antes
                if (low.equals("via") || low.equals("عبر")) {
                    if (j + 1 < lines.size() && parseDur(lines.get(j + 1)) <= 0 && !isUiLabel(lines.get(j + 1))) {
                        o.via = lines.get(j + 1).trim();
                        j += 2;
                    } else {
                        j++;
                    }
                } else if (low.startsWith("via ")) { o.via = v.substring(4).trim(); j++; }
                else if (v.startsWith("عبر ")) { o.via = v.substring(4).trim(); j++; }
            }
            if (j < lines.size()) {
                String n = lines.get(j);
                if (parseDur(n) <= 0 && !isUiLabel(n) && isTrafficNote(n)) o.note = dedupeNote(n);
            }
            o.keys = tokens(o.via);
            out.add(o);
            i = j - 1;   // si j cae sobre la duración de la siguiente opción, no se salta
        }
        return out;
    }

    /** La nota de tráfico es la frase que habla de «traffic» / «حركة المرور»; otras líneas (lugares cercanos…) no son nota. */
    private static boolean isTrafficNote(String s) {
        String low = s.toLowerCase(Locale.US);
        return low.contains("traffic") || s.contains("مرور") || s.contains("زحام") || s.contains("ازدحام");
    }

    private static boolean isUiLabel(String s) {
        return UI_LABELS.contains(s.toLowerCase(Locale.US));
    }

    /** La nota de tráfico a veces llega dos veces pegada («… …»): se queda con una copia. */
    private static String dedupeNote(String s) {
        String t = s.trim();
        int n = t.length();
        if (n < 8) return t;
        int mid = n / 2;
        for (int cut = mid - 2; cut <= mid + 2; cut++) {
            if (cut < 4 || cut > n - 4) continue;
            String a = t.substring(0, cut).trim(), b = t.substring(cut).trim();
            if (a.length() >= 4 && a.equals(b)) return a;
        }
        return t;
    }

    static String clean(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            boolean drop = ch < 0x20 || (ch >= 0xE000 && ch <= 0xF8FF) || ch == 0x200E || ch == 0x200F || ch == 0xFEFF || ch == 0x202A
                    || (ch >= 0x202B && ch <= 0x202E) || ch == 0x2066 || ch == 0x2067 || ch == 0x2068 || ch == 0x2069;
            if (drop) {
                if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
            } else if (ch == '\u00A0') {
                b.append(' ');
            } else {
                b.append(ch);
            }
        }
        return b.toString().replaceAll("\\s+", " ").trim();
    }

    private static int parseDur(String l) {
        try {
            Matcher m = EN_H.matcher(l);
            if (m.matches()) return Integer.parseInt(m.group(1)) * 3600 + (m.group(2) != null ? Integer.parseInt(m.group(2)) * 60 : 0);
            m = EN_M.matcher(l);
            if (m.matches()) return Integer.parseInt(m.group(1)) * 60;
            m = AR_H.matcher(l);
            if (m.matches()) {
                int h = m.group(1) != null ? Integer.parseInt(m.group(1)) : 1;
                return h * 3600 + (m.group(2) != null ? Integer.parseInt(m.group(2)) * 60 : 0);
            }
            m = AR_M.matcher(l);
            if (m.matches()) return Integer.parseInt(m.group(1)) * 60;
        } catch (Throwable ignored) { }
        return 0;
    }

    private static int parseDist(String l) {
        Matcher m = DIST.matcher(l);
        if (!m.matches()) return -1;
        double v;
        try { v = Double.parseDouble(m.group(1).replace(',', '.')); } catch (Throwable e) { return -1; }
        String u = m.group(2).toLowerCase(Locale.US);
        boolean km = u.equals("km") || u.equals("kms") || u.equals("كم") || u.equals("كلم");
        return (int) Math.round(km ? v * 1000.0 : v);
    }

    // ───────────────────────── emparejar calles (árabe / inglés) ─────────────────────────

    static String normalizeWord(String w) {
        if (w == null) return "";
        StringBuilder b = new StringBuilder(w.length());
        for (int i = 0; i < w.length(); i++) {
            char ch = w.charAt(i);
            if (ch >= 0x064B && ch <= 0x0652) continue;   // tashkeel
            if (ch == 0x0670 || ch == 0x0640) continue;   // alef wasla / tatweel
            if (ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ') ch = 'ا';
            else if (ch == 'ى') ch = 'ي';
            else if (ch == 'ة') ch = 'ه';
            else if (ch == 'ؤ') ch = 'و';
            else if (ch == 'ئ') ch = 'ي';
            b.append(ch);
        }
        String s = b.toString().toLowerCase(Locale.US);
        if (s.length() > 3 && s.startsWith("ال")) s = s.substring(2);
        return s;
    }

    /** Palabras significativas del nombre de una calle o de la línea «via»: números y palabras largas, sin genéricos. */
    static String[] tokens(String text) {
        if (text == null) return new String[0];
        HashSet<String> out = new HashSet<String>();
        int n = text.length();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i <= n; i++) {
            char ch = i < n ? text.charAt(i) : ' ';
            boolean keep = i < n && Character.isLetterOrDigit(ch);
            if (keep) {
                cur.append(ch);
            } else if (cur.length() > 0) {
                String w = normalizeWord(cur.toString());
                cur.setLength(0);
                if (w.length() == 0) continue;
                boolean digits = true;
                for (int k = 0; k < w.length(); k++) if (!Character.isDigit(w.charAt(k))) { digits = false; break; }
                if (digits) { out.add(w); continue; }
                if (w.length() < 3) continue;
                if (STOP.contains(w)) continue;
                out.add(w);
            }
        }
        return out.toArray(new String[0]);
    }

    /** Fracción (0..1) de las palabras de «via» que aparecen entre las calles de la ruta. */
    static double overlap(String[] viaKeys, Collection<String> routeKeys) {
        if (viaKeys == null || viaKeys.length == 0 || routeKeys == null || routeKeys.isEmpty()) return 0;
        int hit = 0;
        for (String k : viaKeys) if (routeKeys.contains(k)) hit++;
        return (double) hit / (double) viaKeys.length;
    }
}
