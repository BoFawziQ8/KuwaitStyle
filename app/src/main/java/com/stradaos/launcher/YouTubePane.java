package com.stradaos.launcher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.net.URLEncoder;

/**
 * 1.0.16: ventana de YouTube para el tema «YouTube». Arriba lleva la barra de oraciones (los cinco horarios y lo que
 * falta para la próxima) y debajo el buscador y el reproductor web de YouTube. Se usa pegada al mapa (mitad del tema)
 * o como ventana flotante que se arrastra desde la barra de oraciones.
 */
@SuppressLint("SetJavaScriptEnabled")
final class YouTubePane extends FrameLayout {

    interface Listener {
        void onClose();
        void onToggleFloat();
        void onDragEnd(float x, float y);
    }

    private final float s;
    private final SharedPreferences prefs;
    private final Listener listener;
    private final boolean floating;
    private final String homeUrl;
    private final LinearLayout column;
    private View header;
    private LinearLayout prayerBar;
    private TextView timesTv, remainTv;
    private EditText input;
    private WebView web;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private String curUrl;
    private boolean paused, destroyed, prayerRtl;

    YouTubePane(Activity host, float s, SharedPreferences prefs, boolean floating, Listener listener) {
        super(host);
        this.s = s;
        this.prefs = prefs;
        this.listener = listener;
        this.floating = floating;
        boolean ar = I18n.lang != null && I18n.lang.startsWith("ar");
        homeUrl = "https://m.youtube.com/?hl=" + (ar ? "ar" : "en");

        GradientDrawable outer = bg(Main.CARD, 20);
        if (floating) outer.setStroke(Math.max(1, (int) (1.5f * s)), Main.RED);
        setBackground(outer);
        setClickable(true);

        column = new LinearLayout(host);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        header = buildHeader(host, ar);
        column.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        WebView w = null;
        try { w = new WebView(host); } catch (Throwable e) { w = null; }
        if (w == null) {
            TextView err = text(host, "Could not open YouTube here", 13, Main.MUTED, false);
            err.setGravity(Gravity.CENTER);
            column.addView(err, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            web = w;
            configureWeb(host, w);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            int m = (int) (4 * s);
            lp.leftMargin = lp.rightMargin = m;
            lp.bottomMargin = m;
            column.addView(w, lp);
            String saved = prefs.getString("yt_url", null);
            String start = saved != null && (saved.startsWith("http://") || saved.startsWith("https://")) ? saved : homeUrl;
            curUrl = start;
            try { w.loadUrl(start); } catch (Throwable ignored) { }
        }
    }

    private View buildHeader(Activity host, boolean ar) {
        LinearLayout hd = new LinearLayout(host);
        hd.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (8 * s);
        hd.setPadding(p, p, p, (int) (4 * s));

        prayerBar = new LinearLayout(host);
        prayerBar.setOrientation(LinearLayout.VERTICAL);
        prayerBar.setBackground(bg(Main.INNER, 12));
        int pp = (int) (9 * s);
        prayerBar.setPadding(pp, (int) (5 * s), pp, (int) (5 * s));
        timesTv = text(host, "", 11.5f, Main.TEXT, false);
        timesTv.setSingleLine(true);
        timesTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(timesTv, 7.5f, 11.5f);
        prayerBar.addView(timesTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        remainTv = text(host, "", 14.5f, Main.RED, true);
        remainTv.setSingleLine(true);
        remainTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(remainTv, 9.5f, 14.5f);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = (int) (2 * s);
        prayerBar.addView(remainTv, rlp);
        hd.addView(prayerBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        prayerRtl = ar;
        if (Build.VERSION.SDK_INT >= 17)
            prayerBar.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        int g = ar ? Gravity.RIGHT : Gravity.LEFT;
        timesTv.setGravity(g | Gravity.CENTER_VERTICAL);
        remainTv.setGravity(g | Gravity.CENTER_VERTICAL);

        if (floating) attachDrag();

        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, (int) (6 * s), 0, (int) (2 * s));

        input = new EditText(host);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, 12f * s);
        input.setTextColor(Main.TEXT);
        input.setHintTextColor(Main.MUTED);
        input.setHint(I18n.t("Search YouTube or paste a link"));
        input.setBackground(bg(Main.BTN, 12));
        input.setPadding((int) (9 * s), 0, (int) (9 * s), 0);
        input.setIncludeFontPadding(false);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
                boolean enter = event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                        && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE || enter) {
                    go();
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, (int) (30 * s), 1f);
        ilp.rightMargin = (int) (4 * s);
        bar.addView(input, ilp);

        bar.addView(toolIcon(host, "chevron_right", new Runnable() { public void run() { go(); } }));
        bar.addView(toolIcon(host, "arrow_back", new Runnable() { public void run() { back(); } }));
        bar.addView(toolIcon(host, "autorenew", new Runnable() { public void run() { reload(); } }));
        bar.addView(toolIcon(host, "play_arrow", new Runnable() { public void run() { openExternal(); } }));

        TextView tg = text(host, floating ? "Split" : "Popup", 10.5f, Main.TEXT, true);
        tg.setGravity(Gravity.CENTER);
        tg.setSingleLine(true);
        tg.setBackground(bg(Main.BTN, 10));
        tg.setPadding((int) (6 * s), 0, (int) (6 * s), 0);
        tg.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (listener != null) listener.onToggleFloat();
        }});
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) (24 * s));
        tlp.leftMargin = (int) (2 * s);
        bar.addView(tg, tlp);

        if (floating) {
            TextView x = text(host, "✕", 12.5f, Main.TEXT, true);
            x.setGravity(Gravity.CENTER);
            x.setBackground(bg(Main.BTN, 10));
            x.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (listener != null) listener.onClose();
            }});
            LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams((int) (24 * s), (int) (24 * s));
            xlp.leftMargin = (int) (3 * s);
            bar.addView(x, xlp);
        }
        hd.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return hd;
    }

    private View toolIcon(Activity host, String res, final Runnable action) {
        FrameLayout f = new FrameLayout(host);
        f.setBackground(bg(Main.BTN, 10));
        ImageView iv = new ImageView(host);
        Bitmap b = asset(res);
        if (b != null) iv.setImageBitmap(b);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (Main.ICON != 0xFFFFFFFF) iv.setColorFilter(Main.ICON);
        int sz = (int) (17 * s);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(sz, sz);
        lp.gravity = Gravity.CENTER;
        f.addView(iv, lp);
        f.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { action.run(); } });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams((int) (26 * s), (int) (26 * s));
        flp.leftMargin = (int) (2 * s);
        f.setLayoutParams(flp);
        return f;
    }

    private TextView text(Context c, String raw, float size, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setText(I18n.t(raw));
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s);
        v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    private void shrink(TextView v, float min, float max) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                v.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1, (int) (min * s)), Math.max(2, (int) (max * s)),
                        1, TypedValue.COMPLEX_UNIT_PX);
            } catch (Throwable ignored) { }
        }
    }

    private GradientDrawable bg(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(r * s);
        return d;
    }

    private Bitmap asset(String name) {
        try {
            InputStream in = getContext().getAssets().open("ic/" + name + ".png");
            Bitmap b = BitmapFactory.decodeStream(in);
            in.close();
            return b;
        } catch (Throwable e) { return null; }
    }

    private void configureWeb(Activity host, WebView w) {
        try {
            WebSettings ws = w.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setDatabaseEnabled(true);
            ws.setLoadWithOverviewMode(true);
            ws.setUseWideViewPort(true);
            ws.setBuiltInZoomControls(false);
            ws.setDisplayZoomControls(false);
            ws.setSupportZoom(false);
            ws.setAllowFileAccess(false);
            // Solo se anuncia un Chrome actual si el motor del WebView lo es: con un WebView antiguo
            // (Chromium < 90) YouTube enviaría JavaScript moderno que ese motor no ejecuta y la página
            // queda en blanco; con su UA real recibe la versión compatible.
            String defUa = ws.getUserAgentString();
            int major = 0;
            try {
                if (defUa != null) {
                    int ci = defUa.indexOf("Chrome/");
                    if (ci >= 0) {
                        int from = ci + 7, dot = defUa.indexOf('.', from);
                        major = Integer.parseInt(dot > 0 ? defUa.substring(from, dot) : defUa.substring(from));
                    }
                }
            } catch (Throwable ignored) { }
            if (major >= 90)
                ws.setUserAgentString("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
            if (Build.VERSION.SDK_INT >= 17) ws.setMediaPlaybackRequiresUserGesture(false);
            if (Build.VERSION.SDK_INT >= 21) ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
            CookieManager cm = CookieManager.getInstance();
            if (cm != null) {
                try { cm.setAcceptCookie(true); } catch (Throwable ignored) { }
                if (Build.VERSION.SDK_INT >= 21) { try { cm.setAcceptThirdPartyCookies(w, true); } catch (Throwable ignored) { } }
            }
        } catch (Throwable ignored) { }
        w.setBackgroundColor(Color.BLACK);
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(url);
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (url != null && url.startsWith("http")) curUrl = url;
            }
            @Override public void onPageFinished(WebView view, String url) {
                if (url != null && url.startsWith("http")) {
                    curUrl = url;
                    try { prefs.edit().putString("yt_url", url).apply(); } catch (Throwable ignored) { }
                }
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) { try { callback.onCustomViewHidden(); } catch (Throwable ignored) { } return; }
                customView = view;
                customCallback = callback;
                header.setVisibility(View.GONE);
                if (web != null) web.setVisibility(View.GONE);
                try {
                    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
                    addView(customView, lp);
                    view.setKeepScreenOn(true);
                } catch (Throwable e) { customView = null; header.setVisibility(View.VISIBLE); if (web != null) web.setVisibility(View.VISIBLE); }
            }
            @Override public void onHideCustomView() { hideCustom(); }
        });
    }

    private void hideCustom() {
        if (customView != null) {
            try { customView.setKeepScreenOn(false); } catch (Throwable ignored) { }
            try { removeView(customView); } catch (Throwable ignored) { }
            customView = null;
        }
        header.setVisibility(View.VISIBLE);
        if (web != null) web.setVisibility(View.VISIBLE);
        if (customCallback != null) { try { customCallback.onCustomViewHidden(); } catch (Throwable ignored) { } customCallback = null; }
    }

    private boolean handleUrl(String url) {
        if (url == null) return false;
        if (url.startsWith("http://") || url.startsWith("https://")) return false;
        try {
            Intent i;
            if (url.startsWith("intent:")) {
                i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                i.addCategory(Intent.CATEGORY_BROWSABLE);
                i.setComponent(null);
            } else {
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
        } catch (Throwable ignored) { }
        return true;
    }

    private void load(String url) {
        if (web == null || url == null) return;
        curUrl = url;
        try { web.loadUrl(url); } catch (Throwable ignored) { }
    }

    private void go() {
        String q = input != null && input.getText() != null ? input.getText().toString().trim() : "";
        if (q.length() == 0) { load(homeUrl); return; }
        if (q.matches("(?i)^https?://\\S+$")) { load(q); return; }
        if (q.matches("^[A-Za-z0-9_-]{11}$")) { load("https://m.youtube.com/watch?v=" + q); return; }
        try { load("https://m.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8")); }
        catch (Throwable e) { load(homeUrl); }
    }

    private void back() {
        if (web == null) return;
        try {
            if (web.canGoBack()) web.goBack();
            else web.loadUrl(homeUrl);
        } catch (Throwable ignored) { }
    }

    private void reload() {
        if (web == null) return;
        try { web.reload(); } catch (Throwable ignored) { }
    }

    private void openExternal() {
        String url = curUrl != null ? curUrl : homeUrl;
        Uri u = Uri.parse(url);
        Context c = getContext();
        // Si el usuario tiene NewPipe (para videos/canales) o la app de YouTube, se abre ahí; el reproductor web se queda como está
        String low = url.toLowerCase(java.util.Locale.US);
        boolean videoUrl = low.contains("youtube.com/watch") || low.contains("youtu.be/")
                || low.contains("youtube.com/shorts/") || low.contains("youtube.com/@")
                || low.contains("youtube.com/channel/") || low.contains("youtube.com/c/");
        for (String pkg : new String[]{"org.schabi.newpipe", "com.google.android.youtube"}) {
            if ("org.schabi.newpipe".equals(pkg) && !videoUrl) continue;
            try {
                if (c.getPackageManager().getLaunchIntentForPackage(pkg) != null) {
                    Intent i = new Intent(Intent.ACTION_VIEW, u).setPackage(pkg);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    return;
                }
            } catch (Throwable ignored) { }
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable e) {
            try { android.widget.Toast.makeText(c, I18n.t("YouTube is not installed"), android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable ignored) { }
        }
    }

    private void attachDrag() {
        prayerBar.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy;
            boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = e.getRawX(); dy = e.getRawY(); moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        View parent = (View) getParent();
                        if (parent == null || !(getLayoutParams() instanceof FrameLayout.LayoutParams)) return true;
                        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
                        float maxX = Math.max(0, parent.getWidth() - getWidth());
                        float maxY = Math.max(0, parent.getHeight() - getHeight());
                        float nx = Math.max(0, Math.min(maxX, lp.leftMargin + (e.getRawX() - dx)));
                        float ny = Math.max(0, Math.min(maxY, lp.topMargin + (e.getRawY() - dy)));
                        lp.leftMargin = (int) nx; lp.topMargin = (int) ny;
                        setLayoutParams(lp);
                        dx = e.getRawX(); dy = e.getRawY(); moved = true;
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (moved && listener != null && getLayoutParams() instanceof FrameLayout.LayoutParams) {
                            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
                            listener.onDragEnd(lp.leftMargin / s, lp.topMargin / s);
                        }
                        return true;
                }
                return false;
            }
        });
    }

    void setPrayer(String times, String remain) {
        if (timesTv != null && times != null) timesTv.setText(times);
        if (remainTv != null && remain != null) remainTv.setText(remain);
    }

    void setPrayerRtl(boolean rtl) {
        if (rtl == prayerRtl) return;
        prayerRtl = rtl;
        if (Build.VERSION.SDK_INT >= 17)
            prayerBar.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        int g = rtl ? Gravity.RIGHT : Gravity.LEFT;
        timesTv.setGravity(g | Gravity.CENTER_VERTICAL);
        remainTv.setGravity(g | Gravity.CENTER_VERTICAL);
    }

    void onPause() {
        paused = true;
        if (web == null) return;
        try {
            web.onPause();
            web.pauseTimers();
        } catch (Throwable ignored) { }
    }

    void onResume() {
        if (web == null || destroyed) return;
        paused = false;
        try {
            web.resumeTimers();
            web.onResume();
        } catch (Throwable ignored) { }
    }

    void destroy() {
        destroyed = true;
        try { if (customView != null) hideCustom(); } catch (Throwable ignored) { }
        if (web != null) {
            try { web.stopLoading(); } catch (Throwable ignored) { }
            try { web.setWebChromeClient(null); } catch (Throwable ignored) { }
            try { web.setWebViewClient(new WebViewClient()); } catch (Throwable ignored) { }
            try { web.loadUrl("about:blank"); } catch (Throwable ignored) { }
            try {
                ViewGroup p = (ViewGroup) web.getParent();
                if (p != null) p.removeView(web);
            } catch (Throwable ignored) { }
            try { web.destroy(); } catch (Throwable ignored) { }
            web = null;
        }
    }
}
