package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.Locale;

/**
 * 1.0.37: mapa de Google Maps en vivo dentro de la propia ventana del tema (se estira, encoge y se mueve con ella).
 * Carga el mapa público de Google (salida «embed») dentro de un iframe en un WebView, centrado en el coche,
 * con botones propios de + − y centrar. Los enlaces que salen del mapa (abrir un sitio, indicaciones) se avisan
 * al Listener para abrir la app de Google Maps.
 */
final class GmMapView extends FrameLayout {
    static final String TAG = "KSGM";
    interface Listener { void onLink(String url); }

    private static final String BASE = "https://localhost/";
    private static final double FOLLOW_M = 180.0;
    private static final double HOME_LAT = 29.3759, HOME_LON = 47.9774;
    private static final int Z_FOLLOW = 16, Z_HOME = 11, Z_MIN = 3, Z_MAX = 20;
    // 1.0.38: el iframe se dibuja en un lienzo CSS más estrecho que la vista y el navegador lo amplía hasta llenarla,
    // así las letras de Google Maps (11–13 px CSS fijos) quedan del tamaño de los textos del tema en cualquier pantalla.
    // ZOOM_BASE = unidades de diseño (lienzo de 1024) por píxel CSS del mapa; crece con el tamaño de letra del tema.
    private static final float ZOOM_BASE = 1.4f;
    private static final int VW_MIN = 240;

    private final WebView web;
    private final float s;
    private final boolean rtl;
    private final boolean light;
    private final String lang;
    private LinearLayout btnCol;
    private int zoom = Z_HOME;
    private double cLat = Double.NaN, cLon = Double.NaN;   // centro que muestra el mapa ahora mismo
    private double carLat = Double.NaN, carLon = Double.NaN;   // última posición del coche
    private boolean provisional = true;   // aún sin posición: muestra Kuwait a lo ancho
    private boolean started, destroyed;
    private boolean loadRequested, pendingLoad;
    private int loadedVw = -1;
    private final Runnable resizeCheck = new Runnable() {
        @Override public void run() {
            if (destroyed || !loadRequested) return;
            int w = getWidth();
            if (w > 0 && vwFor(w) != loadedVw) load();
        }
    };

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
                Log.i(TAG, "finished " + url);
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
        buildButtons();
    }

    private Runnable mapPress;
    /** Pulsación larga sobre el mapa (en el inicio personalizado abre el menú de la celda). */
    void setOnMapLongPress(Runnable r) { mapPress = r; }

    private void buildButtons() {
        final boolean lm = Main.MAP_LIGHT;
        int bg = lm ? 0xF2FFFFFF : 0xEB1C1E23;
        int fg = lm ? 0xFF1A1D24 : 0xFFFFFFFF;
        float b = 40 * s, gap = 8 * s;
        btnCol = new LinearLayout(getContext());
        btnCol.setOrientation(LinearLayout.VERTICAL);
        View zin = mkBtn(Faro.I_PLUS, fg, bg), zout = mkBtn(Faro.I_MINUS, fg, bg), loc = mkBtn(Faro.I_LOCATE, Main.RED, bg);
        zin.setContentDescription(I18n.t("Zoom in"));
        zout.setContentDescription(I18n.t("Zoom out"));
        loc.setContentDescription(I18n.t("My location"));
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams((int) b, (int) b);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams((int) b, (int) b);
        p2.topMargin = (int) gap;
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams((int) b, (int) b);
        p3.topMargin = (int) gap;
        btnCol.addView(zin, p1);
        btnCol.addView(zout, p2);
        btnCol.addView(loc, p3);
        zin.setOnClickListener(new OnClickListener() { public void onClick(View v) { zoomBy(1); } });
        zout.setOnClickListener(new OnClickListener() { public void onClick(View v) { zoomBy(-1); } });
        loc.setOnClickListener(new OnClickListener() { public void onClick(View v) { follow(); } });
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.RIGHT;
        lp.topMargin = (int) (8 * s);
        lp.rightMargin = (int) (12 * s);
        addView(btnCol, lp);
    }

    private View mkBtn(int type, int fg, int bg) {
        FrameLayout f = new FrameLayout(getContext());
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(bg);
        if (light) gd.setStroke(Math.max(1, (int) s), 0x1A000000);
        f.setBackground(gd);
        Faro.Icon ic = new Faro.Icon(getContext(), type, fg);
        ic.setStroke(2.0f);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams((int) (20 * s), (int) (20 * s));
        ilp.gravity = Gravity.CENTER;
        f.addView(ic, ilp);
        f.setTag(ic);
        return f;
    }

    void setOwnButtons(boolean show) {
        if (btnCol != null) btnCol.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    // ── enlaces que salen del iframe ──

    /** Deja pasar solo el propio mapa incrustado; lo demás lo decide el Listener (abrir en Google Maps, etc.). */
    private boolean handleUrl(String url) {
        if (url == null || url.length() == 0) return true;
        String l = url.toLowerCase(Locale.US);
        if (l.contains("output=embed") || l.contains("/maps/embed")) return false;
        if (l.startsWith("intent:") || l.startsWith("google.navigation:") || l.startsWith("geo:")
                || l.startsWith("market:") || l.startsWith("http://") || l.startsWith("https://")) {
            Log.i(TAG, "link " + url);
            if (listener != null) listener.onLink(url);
        }
        return true;
    }

    // ── posición, zoom y recarga del mapa ──

    boolean hasCar() { return !Double.isNaN(carLat); }

    /** Posición nueva del coche: centra la primera vez y, después, solo si el coche sale de lo que se ve. */
    void setCar(double la, double lo) {
        if (destroyed || Double.isNaN(la) || Double.isNaN(lo)) return;
        carLat = la;
        carLon = lo;
        if (!started || provisional) {
            provisional = false;
            zoom = Z_FOLLOW;
            centerOn(la, lo);
            return;
        }
        if (distM(cLat, cLon, la, lo) > FOLLOW_M) centerOn(la, lo);
    }

    /** Carga inicial (Kuwait a lo ancho) si no llegó ninguna posición todavía. */
    void start() {
        if (started || destroyed) return;
        load();
    }

    /** Centra en el coche y vuelve al zoom de seguimiento. */
    void follow() {
        if (destroyed) return;
        provisional = false;
        zoom = Z_FOLLOW;
        if (!Double.isNaN(carLat)) centerOn(carLat, carLon);
        else { cLat = Double.NaN; cLon = Double.NaN; started = true; load(); }
    }

    void zoomBy(int d) {
        if (destroyed) return;
        int z = Math.max(Z_MIN, Math.min(Z_MAX, zoom + d));
        if (z == zoom) return;
        zoom = z;
        started = true;
        load();
    }

    private void centerOn(double la, double lo) {
        cLat = la;
        cLon = lo;
        started = true;
        load();
    }

    /** Ancho CSS (px) del iframe: el ancho de la vista en unidades de diseño repartido entre ZOOM_BASE · tamaño de letra. */
    private int vwFor(int wpx) {
        float k = ZOOM_BASE * Math.max(1f, Main.FONT);
        return Math.max(VW_MIN, Math.round(wpx / (s * k)));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (destroyed) return;
        if (pendingLoad && w > 0) { pendingLoad = false; load(); return; }
        if (loadRequested && w > 0 && w != ow) { removeCallbacks(resizeCheck); postDelayed(resizeCheck, 450); }
    }

    private void load() {
        if (destroyed) return;
        loadRequested = true;
        int wpx = getWidth();
        if (wpx <= 0) { pendingLoad = true; return; }
        pendingLoad = false;
        int vw = vwFor(wpx);
        loadedVw = vw;
        float sc = (wpx / getResources().getDisplayMetrics().density) / vw;
        double la = Double.isNaN(cLat) ? HOME_LAT : cLat, lo = Double.isNaN(cLon) ? HOME_LON : cLon;
        String u = String.format(Locale.US, "https://maps.google.com/maps?q=%.6f,%.6f&z=%d&hl=%s&output=embed", la, lo, zoom, lang);
        int bg = light ? 0xFFE9EEF2 : 0xFF1B1E23;
        String scS = String.format(Locale.US, "%.4f", sc);
        String h = "<!doctype html><html dir='" + (rtl ? "rtl" : "ltr") + "'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=" + vw + ",initial-scale=" + scS + ",maximum-scale=" + scS + ",user-scalable=no'>"
                + "<style>html,body{margin:0;height:100%;overflow:hidden;background:" + String.format(Locale.US, "#%06X", bg & 0xFFFFFF) + "}"
                + "iframe{display:block;width:100vw;height:100vh;border:0}</style></head>"
                + "<body><iframe id='g' src='" + u + "' allow='geolocation'></iframe></body></html>";
        Log.i(TAG, "load vw=" + vw + " scale=" + scS + " " + u);
        try { web.loadDataWithBaseURL(BASE, h, "text/html", "utf-8", "about:blank"); } catch (Throwable ignored) { }
    }

    private static double distM(double la1, double lo1, double la2, double lo2) {
        double dx = (lo2 - lo1) * 111320.0 * Math.cos(Math.toRadians((la1 + la2) / 2.0));
        double dy = (la2 - la1) * 110540.0;
        return Math.sqrt(dx * dx + dy * dy);
    }

    void onPause() { try { web.onPause(); } catch (Throwable ignored) { } }
    void onResume() { try { web.onResume(); } catch (Throwable ignored) { } }

    void destroy() {
        destroyed = true;
        mapPress = null;
        listener = null;
        try { web.stopLoading(); } catch (Throwable ignored) { }
        try { removeAllViews(); } catch (Throwable ignored) { }
        try { web.destroy(); } catch (Throwable ignored) { }
    }
}
