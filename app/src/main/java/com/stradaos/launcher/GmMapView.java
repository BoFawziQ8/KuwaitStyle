package com.stradaos.launcher;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Outline;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.Locale;

/**
 * Mapa de Google Maps en la ventana del tema, como una app abierta: la web real de Google Maps dentro de un WebView
 * (buscar, arrastrar, ampliar, sitios, indicaciones…), con la posición del coche en vivo por geolocalización. El botón
 * «tu ubicación» de Google deja el mapa siguiéndolo; si el coche sale de lo que se ve se vuelve a pulsar sin recargar.
 */
final class GmMapView extends FrameLayout {
    static final String TAG = "KSGM";
    interface Listener { void onLink(String url); }

    private static final double FOLLOW_M = 250.0;
    private static final double HOME_LAT = 29.3759, HOME_LON = 47.9774;
    private static final int Z_FOLLOW = 16, Z_HOME = 11, Z_MIN = 3, Z_MAX = 20;
    // Las letras de Google Maps se dibujan en un lienzo CSS más estrecho que la vista (meta viewport), como en 1.0.38:
    // ZOOM_BASE = unidades de diseño (lienzo de 1024) por píxel CSS del mapa; crece con el tamaño de letra del tema.
    private static final float ZOOM_BASE = 1.4f;
    private static final int VW_MIN = 240;
    private static final String UA_DESKTOP = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
    private static final long POLL_MS = 1500, LOCATE_GAP_MS = 2500, RELOAD_GAP_MS = 7000;

    private static final String JS_STATUS = "(function(){"
            + "var b=document.querySelector('button[jsaction*=\"mylocation\"]');"
            + "var p=b?(b.getAttribute('aria-pressed')||''):'';"
            + "var m=location.href.match(/@([-0-9.]+),([-0-9.]+),([0-9.]+)z/);"
            + "return JSON.stringify({w:innerWidth,p:p,la:m?m[1]:'',lo:m?m[2]:'',z:m?m[3]:''});})()";
    private static final String JS_LOCATE = "(function(){var b=document.querySelector('button[jsaction*=\"mylocation\"]');if(!b)return 0;b.click();return 1;})()";
    private static final String JS_ZOOM_IN = "(function(){var b=document.querySelector('button[jsaction*=\"zoom.onZoomInClick\"]');if(!b)return 0;b.click();return 1;})()";
    private static final String JS_ZOOM_OUT = "(function(){var b=document.querySelector('button[jsaction*=\"zoom.onZoomOutClick\"]');if(!b)return 0;b.click();return 1;})()";
    // Google esconde el raíl de controles (ubicación, zoom, capas) en ventanas bajas; se deja visible para que el mapa se maneje como la app.
    private static final String JS_SHOW_CTRL = "(function(){var n=0;"
            + "var ks=['zoom.onZoomInClick','mylocation'];"
            + "for(var i=0;i<ks.length;i++){var b=document.querySelector('[jsaction*=\"'+ks[i]+'\"]');if(!b)continue;var e=b;"
            + "while(e&&e!==document.body){if(getComputedStyle(e).display==='none'){e.style.display='block';n++;}e=e.parentElement;}}"
            + "return n;})()";
    // Fuera la tarjeta de tráfico de la zona al abrir y los enlaces de cuenta/apps de Google (sin iniciar sesión dentro de la app).
    private static final String JS_CLEAN = "(function(){var n=0;"
            + "var b=document.querySelector('button[jsaction*=\"seeTraffic\"]');"
            + "if(b&&b.closest){var r=b.closest('[role=region]');var c=r?r.parentElement:null;"
            + "for(var k=0;k<7&&c&&c.parentElement&&c.parentElement!==document.body&&c.parentElement.children.length<=1;k++)c=c.parentElement;"
            + "if(c&&c.parentElement&&c.style.display!=='none'){c.style.display='none';n++;}}"
            + "var as=document.querySelectorAll('a');"
            + "for(var i=0;i<as.length;i++){var a=as[i];if(a.style.display==='none')continue;"
            + "var t=(a.getAttribute('aria-label')||'').toLowerCase(),h=(a.getAttribute('href')||'').toLowerCase();"
            + "if(t.indexOf('\u062a\u0633\u062c\u064a\u0644 \u0627\u0644\u062f\u062e\u0648\u0644')>=0||t.indexOf('\u062a\u0637\u0628\u064a\u0642\u0627\u062a google')>=0"
            + "||t.indexOf('sign in')>=0||t.indexOf('google apps')>=0||h.indexOf('accounts.google.')>=0){a.style.display='none';n++;}}"
            + "return n;})()";
    private static final String JS_CONSENT = "(function(){"
            + "if(location.href.indexOf('consent.google')<0&&!document.querySelector('form[action*=\"consent\"]'))return 0;"
            + "var bs=document.querySelectorAll('button,input[type=submit],div[role=button]');"
            + "for(var i=0;i<bs.length;i++){var t=(bs[i].innerText||bs[i].value||'').trim().toLowerCase();"
            + "if(t==='accept all'||t==='\u0642\u0628\u0648\u0644 \u0627\u0644\u0643\u0644'||t==='i agree'||t==='accept'||t==='\u0645\u0648\u0627\u0641\u0642'){bs[i].click();return 1;}}return 0;})()";

    private final WebView web;
    private final float s;
    private final boolean rtl, light;
    private final String lang;
    private final Handler h = new Handler(Looper.getMainLooper());
    private int zoom = Z_HOME;
    private int wantVw = -1;
    private double cLat = Double.NaN, cLon = Double.NaN;   // centro pedido (última carga o último «tu ubicación»)
    private double carLat = Double.NaN, carLon = Double.NaN;   // última posición del coche
    private boolean provisional = true;   // aún sin posición: muestra Kuwait a lo ancho
    private boolean started, destroyed;
    private boolean loadRequested, pendingLoad;
    private boolean pageReady;            // el mapa de Google ya cargó
    private boolean followOn = true;      // seguir al coche (se apaga si el usuario mueve el mapa)
    private boolean pressed;              // el botón «tu ubicación» de Google está activo (Google sigue al coche solo)
    private boolean locPending, locateOnReady;
    private long lastLocateAt, lastReloadAt;

    Listener listener;

    GmMapView(Context ctx, float s, boolean rtl, boolean light, float cornerDp) {
        super(ctx);
        this.s = s;
        this.rtl = rtl;
        this.light = light;
        this.lang = rtl ? "ar" : "en";
        if (Build.VERSION.SDK_INT >= 21) {
            final float rad = cornerDp * s;
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad);
                }
            });
        }
        int bg = light ? 0xFFE9EEF2 : 0xFF1B1E23;
        setBackgroundColor(bg);
        try {
            if ((ctx.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0)
                WebView.setWebContentsDebuggingEnabled(true);
        } catch (Throwable ignored) { }
        web = new WebView(ctx);
        web.setBackgroundColor(bg);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setGeolocationEnabled(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setSaveFormData(false);
        ws.setSupportZoom(false);
        ws.setUserAgentString(UA_DESKTOP);
        if (Build.VERSION.SDK_INT >= 21) ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(web, true);
        } catch (Throwable ignored) { }
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return handleUrl(url);
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (destroyed) return;
                Log.i(TAG, "finished " + url);
                pageReady = true;
                eval(JS_CONSENT, null);
                applyViewport();
                h.removeCallbacks(viewportRetry);
                h.postDelayed(viewportRetry, 400);
                h.postDelayed(viewportRetry, 1600);
                h.removeCallbacks(poll);
                h.postDelayed(poll, POLL_MS);
                if (locateOnReady) {
                    locateOnReady = false;
                    lastLocateAt = 0;
                    locPending = false;
                    h.removeCallbacks(locateWhenReady);
                    h.postDelayed(locateWhenReady, 2500);
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                cb.invoke(origin, true, false);
            }
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                Log.i(TAG, "console " + m.message());
                return true;
            }
            @Override public boolean onJsAlert(WebView v, String url, String msg, android.webkit.JsResult r) {
                r.cancel();
                return true;
            }
            @Override public boolean onJsConfirm(WebView v, String url, String msg, android.webkit.JsResult r) {
                r.cancel();
                return true;
            }
        });
        web.setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (mapPress != null) { mapPress.run(); return true; }
                return false;
            }
        });
        addView(web, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private Runnable mapPress;
    /** Pulsación larga sobre el mapa (en el inicio personalizado abre el menú de la celda). */
    void setOnMapLongPress(Runnable r) { mapPress = r; }

    /** Los botones + − y centrar del mapa son los de Google Maps (dentro de la ventana). */
    void setOwnButtons(boolean show) { }

    private final Runnable viewportRetry = new Runnable() {
        @Override public void run() { if (!destroyed) applyViewport(); }
    };
    private final Runnable locateWhenReady = new Runnable() {
        @Override public void run() { if (!destroyed) followTick(true); }
    };

    // ── JS ──

    private void eval(String js, ValueCallback<String> cb) {
        if (destroyed) return;
        try {
            if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(js, cb);
            else if (cb == null) web.loadUrl("javascript:" + js);
        } catch (Throwable ignored) { }
    }

    private static JSONObject jsonObj(String v) {
        if (v == null) return null;
        try {
            Object o = new JSONTokener(v).nextValue();
            String str = o instanceof String ? (String) o : null;
            if (str == null) return null;
            Object o2 = new JSONTokener(str).nextValue();
            return o2 instanceof JSONObject ? (JSONObject) o2 : null;
        } catch (Throwable e) { return null; }
    }

    /** Ajusta el lienzo CSS del mapa al tamaño de letra del tema (como el resto de textos de la ventana). */
    private void applyViewport() {
        int wpx = getWidth();
        if (wpx <= 0 || wantVw <= 0 || destroyed) return;
        float sc = (wpx / getResources().getDisplayMetrics().density) / wantVw;
        String scS = String.format(Locale.US, "%.4f", sc);
        String js = "(function(){var c='width=" + wantVw + ", initial-scale=" + scS + ", maximum-scale=" + scS
                + ", user-scalable=no';var h=document.head||document.documentElement;if(!h)return 0;"
                + "var m=document.querySelector('meta[name=viewport]');"
                + "if(!m){m=document.createElement('meta');m.setAttribute('name','viewport');h.appendChild(m);}"
                + "if(m.content!==c)m.content=c;return 1;})()";
        eval(js, null);
        eval(JS_SHOW_CTRL, null);
        eval(JS_CLEAN, null);
    }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (destroyed || !pageReady) return;
            eval(JS_STATUS, new ValueCallback<String>() {
                @Override public void onReceiveValue(String v) {
                    if (destroyed) return;
                    JSONObject o = jsonObj(v);
                    if (o != null) {
                        int w = o.optInt("w", 0);
                        if (wantVw > 0 && w > 0 && Math.abs(w - wantVw) > 1) applyViewport();
                        eval(JS_SHOW_CTRL, null);
                        eval(JS_CLEAN, null);
                        String p = o.optString("p", "");
                        boolean was = pressed;
                        pressed = "true".equals(p);
                        if ("false".equals(p) && was) followOn = false;   // el usuario movió el mapa: no arrastrarlo de vuelta
                        else if (pressed) followOn = true;
                        double z = o.optDouble("z", Double.NaN);
                        if (!Double.isNaN(z)) zoom = Math.max(Z_MIN, Math.min(Z_MAX, (int) Math.round(z)));
                    }
                    h.removeCallbacks(poll);
                    h.postDelayed(poll, POLL_MS);
                }
            });
        }
    };

    /** Quita la cookie UULE de Google (su «tu ubicación» guardada): si no, Maps reutiliza siempre la primera posición. */
    private void clearLocCookie() {
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setCookie("https://www.google.com/", "UULE=; Max-Age=0; path=/");
            cm.setCookie("https://www.google.com/maps", "UULE=; Max-Age=0; path=/");
            cm.setCookie("https://maps.google.com/", "UULE=; Max-Age=0; path=/");
            cm.flush();
        } catch (Throwable ignored) { }
    }

    /**
     * Tras cargar el mapa: pulsa «tu ubicación» (Google consulta el GPS y deja el punto azul en el coche).
     * Con el coche en marcha el mapa de Google no sigue solo: si se alejó, se recarga centrado en él y se vuelve a pulsar.
     */
    private void followTick(boolean force) {
        if (destroyed || !pageReady || !hasCar()) return;
        long now = SystemClock.uptimeMillis();
        if (force) {
            followOn = true;
            if (locPending || now - lastLocateAt < LOCATE_GAP_MS) return;
            lastLocateAt = now;
            locPending = true;
            final double la = carLat, lo = carLon;
            eval(JS_LOCATE, new ValueCallback<String>() {
                @Override public void onReceiveValue(String v) {
                    locPending = false;
                    if (destroyed) return;
                    if (v != null && v.contains("1")) {
                        cLat = la; cLon = lo;
                        return;
                    }
                    // sin botón (otra versión de la página): recargar centrado en el coche, con freno
                    if (hasCar() && SystemClock.uptimeMillis() - lastReloadAt >= RELOAD_GAP_MS) {
                        cLat = carLat; cLon = carLon;
                        load();
                    }
                }
            });
            return;
        }
        if (!followOn || !pressed) return;
        if (Double.isNaN(cLat) || distM(cLat, cLon, carLat, carLon) < FOLLOW_M) return;
        if (now - lastReloadAt < RELOAD_GAP_MS) return;
        cLat = carLat;
        cLon = carLon;
        load();
    }

    // ── enlaces que salen del mapa ──

    /** Deja navegar dentro de Google (mapas, búsqueda, indicaciones); lo demás lo decide el Listener. */
    private boolean handleUrl(String url) {
        if (url == null || url.length() == 0) return true;
        String l = url.toLowerCase(Locale.US);
        if (insideGoogle(l)) return false;
        if (l.startsWith("intent:") || l.startsWith("google.navigation:") || l.startsWith("geo:")
                || l.startsWith("market:") || l.startsWith("http://") || l.startsWith("https://")) {
            Log.i(TAG, "link " + url);
            if (listener != null) listener.onLink(url);
        }
        return true;
    }

    private static boolean insideGoogle(String l) {
        if (!l.startsWith("https://") && !l.startsWith("http://")) return false;
        String hst = l.substring(l.indexOf("://") + 3);
        int sl = hst.indexOf('/');
        if (sl >= 0) hst = hst.substring(0, sl);
        int c = hst.indexOf(':');
        if (c >= 0) hst = hst.substring(0, c);
        int at = hst.indexOf('@');
        if (at >= 0) hst = hst.substring(at + 1);
        return hst.contains("google.") || hst.endsWith("googleusercontent.com") || hst.endsWith("gstatic.com")
                || hst.endsWith("ggpht.com") || hst.equals("g.co") || hst.endsWith(".g.co") || hst.equals("goo.gl")
                || hst.endsWith(".goo.gl");
    }

    // ── posición, zoom y carga del mapa ──

    boolean hasCar() { return !Double.isNaN(carLat); }

    /** Posición nueva del coche: la primera vez centra; después el mapa sigue en vivo (sin recargar). */
    void setCar(double la, double lo) {
        if (destroyed || Double.isNaN(la) || Double.isNaN(lo)) return;
        carLat = la;
        carLon = lo;
        if (!started || provisional) {
            provisional = false;
            zoom = Z_FOLLOW;
            followOn = true;
            centerOn(la, lo);
            return;
        }
        followTick(false);
    }

    /** Carga inicial (Kuwait a lo ancho) si no llegó ninguna posición todavía. */
    void start() {
        if (started || destroyed) return;
        load();
    }

    /** Centra en el coche y vuelve a seguir su posición en vivo. */
    void follow() {
        if (destroyed) return;
        provisional = false;
        zoom = Z_FOLLOW;
        followOn = true;
        if (!hasCar()) { cLat = Double.NaN; cLon = Double.NaN; started = true; load(); return; }
        cLat = carLat; cLon = carLon;
        started = true;
        pressed = false;
        lastLocateAt = 0;
        locPending = false;
        load();
    }

    void zoomBy(int d) {
        if (destroyed) return;
        int z = Math.max(Z_MIN, Math.min(Z_MAX, zoom + d));
        if (z == zoom) return;
        zoom = z;
        started = true;
        if (!pageReady) { load(); return; }
        eval(d > 0 ? JS_ZOOM_IN : JS_ZOOM_OUT, new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) {
                if (destroyed || (v != null && v.contains("1"))) return;
                load();
            }
        });
    }

    private void centerOn(double la, double lo) {
        cLat = la;
        cLon = lo;
        started = true;
        load();
    }

    /** Ancho CSS (px) del mapa: el ancho de la vista en unidades de diseño repartido entre ZOOM_BASE · tamaño de letra. */
    private int vwFor(int wpx) {
        float k = ZOOM_BASE * Math.max(1f, Main.FONT);
        return Math.max(VW_MIN, Math.round(wpx / (s * k)));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (destroyed) return;
        if (pendingLoad && w > 0) { pendingLoad = false; load(); return; }
        if (pageReady && w > 0 && w != ow) {
            int nv = vwFor(w);
            if (nv != wantVw) { wantVw = nv; applyViewport(); }
        }
    }

    private void load() {
        if (destroyed) return;
        loadRequested = true;
        int wpx = getWidth();
        if (wpx <= 0) { pendingLoad = true; return; }
        pendingLoad = false;
        wantVw = vwFor(wpx);
        double la = Double.isNaN(cLat) ? HOME_LAT : cLat, lo = Double.isNaN(cLon) ? HOME_LON : cLon;
        String u = String.format(Locale.US, "https://www.google.com/maps/@%.6f,%.6f,%dz?hl=%s", la, lo, zoom, lang);
        pageReady = false;
        pressed = false;
        locateOnReady = followOn && hasCar();
        lastReloadAt = SystemClock.uptimeMillis();
        h.removeCallbacks(poll);
        h.removeCallbacks(locateWhenReady);
        Log.i(TAG, "load vw=" + wantVw + " " + u);
        clearLocCookie();
        try { web.loadUrl(u); } catch (Throwable ignored) { }
    }

    private static double distM(double la1, double lo1, double la2, double lo2) {
        double dx = (lo2 - lo1) * 111320.0 * Math.cos(Math.toRadians((la1 + la2) / 2.0));
        double dy = (la2 - la1) * 110540.0;
        return Math.sqrt(dx * dx + dy * dy);
    }

    void onPause() {
        h.removeCallbacks(poll);
        h.removeCallbacks(viewportRetry);
        h.removeCallbacks(locateWhenReady);
        try { web.onPause(); } catch (Throwable ignored) { }
    }

    void onResume() {
        try { web.onResume(); } catch (Throwable ignored) { }
        if (!destroyed && pageReady) {
            h.removeCallbacks(poll);
            h.postDelayed(poll, POLL_MS);
            if (locateOnReady) { locateOnReady = false; lastLocateAt = 0; locPending = false; h.postDelayed(locateWhenReady, 1500); }
        }
    }

    void destroy() {
        destroyed = true;
        mapPress = null;
        listener = null;
        try { h.removeCallbacksAndMessages(null); } catch (Throwable ignored) { }
        try { web.stopLoading(); } catch (Throwable ignored) { }
        try { removeAllViews(); } catch (Throwable ignored) { }
        try { web.destroy(); } catch (Throwable ignored) { }
    }
}
