package com.stradaos.launcher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
        void onFullscreen(boolean full);
    }

    private static final String K_URL = "yt_url";
    private static final String K_POS_URL = "yt_pos_url";
    private static final String K_POS_MS = "yt_pos_ms";

    private final float s;
    private final SharedPreferences prefs;
    private final Listener listener;
    private final boolean floating;
    private final String homeUrl;
    private final LinearLayout column;
    private View header;
    private LinearLayout prayerBar;
    private FrameLayout prayerPages;
    private LinearLayout prayerPage1, prayerPage2, prayerDots;
    private View prayerDot1, prayerDot2;
    private TextView timesTv, remainTv, iqamaTv, mosqueTv;
    private int prayerPage, swipeSign = 1;
    private EditText input;
    private LinearLayout toolBar, toolButtons;
    private View externalBtn, fsBox;
    private TextView toggleTv, closeTv;
    private boolean narrowLayout;
    private WebView web;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private FsIcon fsIcon;
    private volatile String curUrl;
    private String resumeUrl;
    private long resumeMs;
    private boolean resumePlay;
    private boolean resumeUsed;
    private boolean userFull, paused, prayerRtl, prayerStyleDone;
    private volatile boolean destroyed;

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
            String saved = prefs.getString(K_URL, null);
            String start = saved != null && (saved.startsWith("http://") || saved.startsWith("https://")) ? saved : homeUrl;
            curUrl = start;
            String posUrl = prefs.getString(K_POS_URL, null);
            long posMs = prefs.getLong(K_POS_MS, 0L);
            boolean posPlay = prefs.getBoolean("yt_pos_playing", false);
            boolean canResume = posMs >= 3000 && sameVideo(posUrl, start);
            resumeUrl = canResume ? posUrl : null;
            resumeMs = canResume ? posMs : 0L;
            resumePlay = canResume && posPlay;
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

        prayerPages = new FrameLayout(host);
        prayerPage1 = new LinearLayout(host);
        prayerPage1.setOrientation(LinearLayout.VERTICAL);
        timesTv = text(host, "", 11.5f, Main.TEXT, false);
        timesTv.setSingleLine(true);
        timesTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(timesTv, 7.5f, 11.5f);
        prayerPage1.addView(timesTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        remainTv = text(host, "", 14.5f, Main.RED, true);
        remainTv.setSingleLine(true);
        remainTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(remainTv, 9.5f, 14.5f);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = (int) (2 * s);
        prayerPage1.addView(remainTv, rlp);

        prayerPage2 = new LinearLayout(host);
        prayerPage2.setOrientation(LinearLayout.VERTICAL);
        iqamaTv = text(host, "", 11.5f, Main.TEXT, false);
        iqamaTv.setSingleLine(true);
        iqamaTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(iqamaTv, 7.5f, 11.5f);
        prayerPage2.addView(iqamaTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mosqueTv = text(host, "", 14.5f, Main.RED, true);
        mosqueTv.setSingleLine(true);
        mosqueTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(mosqueTv, 9.5f, 14.5f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = (int) (2 * s);
        prayerPage2.addView(mosqueTv, mlp);
        prayerPage2.setVisibility(View.GONE);

        prayerPages.addView(prayerPage1, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        prayerPages.addView(prayerPage2, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int ds = Math.max(3, (int) (5 * s));
        prayerDots = new LinearLayout(host);
        prayerDots.setOrientation(LinearLayout.HORIZONTAL);
        prayerDots.setGravity(Gravity.CENTER_VERTICAL);
        prayerDot1 = dotView(host, ds);
        prayerDot2 = dotView(host, ds);
        LinearLayout.LayoutParams d1 = new LinearLayout.LayoutParams(ds, ds);
        prayerDots.addView(prayerDot1, d1);
        LinearLayout.LayoutParams d2 = new LinearLayout.LayoutParams(ds, ds);
        d2.leftMargin = Math.max(2, (int) (3 * s));
        prayerDots.addView(prayerDot2, d2);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.RIGHT);
        dlp.bottomMargin = (int) (2 * s);
        prayerPages.addView(prayerDots, dlp);
        prayerBar.addView(prayerPages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hd.addView(prayerBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setPrayerRtl(ar);
        updatePrayerDots();

        attachPrayerTouch();

        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, (int) (6 * s), 0, (int) (2 * s));
        toolBar = bar;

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

        toolButtons = new LinearLayout(host);
        toolButtons.setOrientation(LinearLayout.HORIZONTAL);
        toolButtons.setGravity(Gravity.CENTER_VERTICAL);
        toolButtons.addView(toolIcon(host, "chevron_right", new Runnable() { public void run() { go(); } }));
        toolButtons.addView(toolIcon(host, "arrow_back", new Runnable() { public void run() { back(); } }));
        toolButtons.addView(toolIcon(host, "autorenew", new Runnable() { public void run() { reload(); } }));
        externalBtn = toolIcon(host, "play_arrow", new Runnable() { public void run() { openExternal(); } });
        toolButtons.addView(externalBtn);

        FrameLayout fsf = new FrameLayout(host);
        fsBox = fsf;
        fsf.setBackground(bg(Main.BTN, 10));
        fsIcon = new FsIcon(host);
        int gsz = (int) (17 * s);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(gsz, gsz);
        glp.gravity = Gravity.CENTER;
        fsf.addView(fsIcon, glp);
        fsf.setContentDescription(I18n.t("Full screen"));
        fsf.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleUserFull(); } });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams((int) (26 * s), (int) (26 * s));
        flp.leftMargin = (int) (2 * s);
        toolButtons.addView(fsf, flp);

        toggleTv = text(host, floating ? "Split" : "Popup", 10.5f, Main.TEXT, true);
        TextView tg = toggleTv;
        tg.setGravity(Gravity.CENTER);
        tg.setSingleLine(true);
        tg.setBackground(bg(Main.BTN, 10));
        tg.setPadding((int) (6 * s), 0, (int) (6 * s), 0);
        tg.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (listener != null) listener.onToggleFloat();
        }});
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) (24 * s));
        tlp.leftMargin = (int) (2 * s);
        toolButtons.addView(tg, tlp);

        if (floating) {
            closeTv = text(host, "✕", 12.5f, Main.TEXT, true);
            TextView x = closeTv;
            x.setGravity(Gravity.CENTER);
            x.setBackground(bg(Main.BTN, 10));
            x.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (listener != null) listener.onClose();
            }});
            LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams((int) (24 * s), (int) (24 * s));
            xlp.leftMargin = (int) (3 * s);
            toolButtons.addView(x, xlp);
        }
        bar.addView(toolButtons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hd.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return hd;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        applyResponsive(w / Math.max(0.01f, s));
    }

    /** 1.0.17: la barra, las letras y los íconos se ajustan al ancho de la ventana (pegada, flotante o pantalla completa). */
    private void applyResponsive(float pw) {
        if (toolBar == null || input == null || toolButtons == null) return;
        boolean narrow = pw < 340f;
        if (narrow != narrowLayout) {
            narrowLayout = narrow;
            toolBar.setOrientation(narrow ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            if (narrow) {
                toolBar.setPadding(0, (int) (4 * s), 0, 0);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (30 * s));
                ilp.bottomMargin = (int) (4 * s);
                input.setLayoutParams(ilp);
                toolButtons.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                toolButtons.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            } else {
                toolBar.setPadding(0, (int) (6 * s), 0, (int) (2 * s));
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, (int) (30 * s), 1f);
                ilp.rightMargin = (int) (4 * s);
                input.setLayoutParams(ilp);
                toolButtons.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                toolButtons.setGravity(Gravity.CENTER_VERTICAL);
            }
        }
        float k = Math.max(0.72f, Math.min(1f, pw / 360f));
        float bk = Math.max(0.82f, Math.min(1f, pw / 340f));
        if (externalBtn != null) externalBtn.setVisibility(pw < 260f ? View.GONE : View.VISIBLE);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, 12f * Math.max(0.82f, k) * s);
        shrinkScaled(timesTv, 7.5f, 11.5f, k);
        shrinkScaled(remainTv, 9.5f, 14.5f, k);
        shrinkScaled(iqamaTv, 7.5f, 11.5f, k);
        shrinkScaled(mosqueTv, 9.5f, 14.5f, k);
        if (toggleTv != null) {
            toggleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, 10.5f * bk * s);
            int hp = (int) (6 * bk * s);
            toggleTv.setPadding(hp, 0, hp, 0);
        }
        if (closeTv != null) closeTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, 12.5f * bk * s);
        for (int i = 0; i < toolButtons.getChildCount(); i++) {
            View b = toolButtons.getChildAt(i);
            ViewGroup.LayoutParams raw = b.getLayoutParams();
            if (!(raw instanceof LinearLayout.LayoutParams)) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
            boolean isClose = b == closeTv, isToggle = b == toggleTv;
            int dim = Math.round(((isClose || isToggle) ? 24f : 26f) * bk * s);
            lp.width = isToggle ? ViewGroup.LayoutParams.WRAP_CONTENT : dim;
            lp.height = dim;
            lp.leftMargin = (int) ((isClose ? 3f : 2f) * s);
            b.setLayoutParams(lp);
            if (b instanceof FrameLayout) {
                View inner = ((FrameLayout) b).getChildAt(0);
                if (inner != null && inner.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams ilp2 = (FrameLayout.LayoutParams) inner.getLayoutParams();
                    int ipx = Math.max(1, Math.round(17f * bk * s));
                    ilp2.width = ipx;
                    ilp2.height = ipx;
                    inner.setLayoutParams(ilp2);
                }
            }
        }
    }

    private void shrinkScaled(TextView v, float min, float max, float k) {
        if (v == null) return;
        float mn = min * k * s, mx = max * k * s;
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                v.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1, (int) mn), Math.max(2, (int) mx), 1, TypedValue.COMPLEX_UNIT_PX);
            } catch (Throwable ignored) { }
        } else {
            v.setTextSize(TypedValue.COMPLEX_UNIT_PX, mx);
        }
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

    private static final class FsIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean active;

        FsIcon(Context c) {
            super(c);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        void setActive(boolean a) {
            if (active != a) { active = a; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            p.setStrokeWidth(Math.max(1.5f, w * 0.10f));
            p.setColor(active ? Main.RED : Main.ICON);
            float pad = w * 0.20f, len = w * 0.28f;
            float l = pad, t = pad, r = w - pad, b = h - pad;
            if (!active) {
                c.drawLine(l, t, l + len, t, p); c.drawLine(l, t, l, t + len, p);
                c.drawLine(r, t, r - len, t, p); c.drawLine(r, t, r, t + len, p);
                c.drawLine(l, b, l + len, b, p); c.drawLine(l, b, l, b - len, p);
                c.drawLine(r, b, r - len, b, p); c.drawLine(r, b, r, b - len, p);
            } else {
                float il = l + len, it = t + len, ir = r - len, ib = b - len;
                c.drawLine(il, it, il, t, p); c.drawLine(il, it, l, it, p);
                c.drawLine(ir, it, ir, t, p); c.drawLine(ir, it, r, it, p);
                c.drawLine(il, ib, il, b, p); c.drawLine(il, ib, l, ib, p);
                c.drawLine(ir, ib, ir, b, p); c.drawLine(ir, ib, r, ib, p);
            }
        }
    }

    private final class YtBridge {
        @android.webkit.JavascriptInterface
        public void state(String url, double timeSec, double durSec, boolean playing) {
            onWebState(url, timeSec, durSec, playing);
        }
    }

    private void onWebState(String url, double timeSec, double durSec, boolean playing) {
        if (destroyed || url == null) return;
        if (!(url.startsWith("http://") || url.startsWith("https://"))) return;
        try {
            SharedPreferences.Editor e = prefs.edit();
            e.putString(K_URL, url);
            if (videoId(url) != null && durSec > 0 && !Double.isNaN(durSec) && !Double.isInfinite(durSec)) {
                long d = Math.round(durSec * 1000.0);
                long t = Math.round(Math.max(0.0, timeSec) * 1000.0);
                if (t >= d - 2000) t = 0;
                e.putString(K_POS_URL, url).putLong(K_POS_MS, t).putLong("yt_pos_dur_ms", d)
                    .putBoolean("yt_pos_playing", playing && t > 0);
            }
            e.apply();
            curUrl = url;
        } catch (Throwable ignored) { }
    }

    private static String videoId(String url) {
        if (url == null) return null;
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost();
            if (host == null) return null;
            host = host.toLowerCase(java.util.Locale.US);
            if (!host.endsWith("youtube.com") && !host.endsWith("youtu.be")) return null;
            if (host.endsWith("youtu.be")) {
                String p = u.getPath();
                if (p != null) {
                    while (p.startsWith("/")) p = p.substring(1);
                    int slash = p.indexOf('/');
                    if (slash >= 0) p = p.substring(0, slash);
                    if (p.length() >= 11) return p.substring(0, 11);
                }
                return null;
            }
            String v = u.getQueryParameter("v");
            if (v != null && v.length() >= 6) return v;
            String p = u.getPath();
            if (p != null) {
                for (String pre : new String[]{"/shorts/", "/live/", "/embed/"}) {
                    if (p.startsWith(pre)) {
                        String rest = p.substring(pre.length());
                        int slash = rest.indexOf('/');
                        if (slash >= 0) rest = rest.substring(0, slash);
                        if (rest.length() >= 6) return rest;
                    }
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private static boolean sameVideo(String a, String b) {
        String ia = videoId(a), ib = videoId(b);
        return ia != null && ib != null && ia.equals(ib);
    }

    private static String jsQuote(String v) {
        if (v == null) return "''";
        return "'" + v.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n").replace("\r", "\\r") + "'";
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
            if (Build.VERSION.SDK_INT >= 17) {
                try { w.addJavascriptInterface(new YtBridge(), "KSYT"); } catch (Throwable ignored) { }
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
                    try { prefs.edit().putString(K_URL, url).apply(); } catch (Throwable ignored) { }
                    injectTracker(url);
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
                    notifyFullscreen();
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
        if (prayerBar != null) prayerBar.setVisibility(userFull ? View.GONE : View.VISIBLE);
        if (web != null) web.setVisibility(View.VISIBLE);
        if (customCallback != null) { try { customCallback.onCustomViewHidden(); } catch (Throwable ignored) { } customCallback = null; }
        notifyFullscreen();
    }

    private void injectTracker(String pageUrl) {
        if (web == null || destroyed || Build.VERSION.SDK_INT < 17) return;
        long targetMs = 0;
        boolean playOn = false;
        if (!resumeUsed && resumeMs >= 3000 && sameVideo(resumeUrl, pageUrl)) {
            targetMs = resumeMs;
            playOn = resumePlay;
            resumeUsed = true;
        }
        String rid = videoId(pageUrl);
        String code = "(function(){try{" +
            "var B=window.KSYT;if(!B)return;" +
            "var h=window.__ksYtHook;" +
            "if(!h){" +
            "h=window.__ksYtHook={last:0,lastUrl:'',urlAt:0};" +
            "h.report=function(force){try{var now=Date.now();if(!force&&now-h.last<1500)return;h.last=now;" +
            "var u=location.href;" +
            "if(h.lastUrl!==u){h.lastUrl=u;h.urlAt=now;B.state(u,0,0,false);return;}" +
            "if(now-h.urlAt<1500)return;" +
            "if(document.querySelector('.ad-showing')||document.querySelector('.ad-interrupting'))return;" +
            "var v=document.querySelector('video');" +
            "if(v&&v.duration>0&&isFinite(v.duration)){B.state(u,v.currentTime||0,v.duration,!(v.paused||v.ended));}" +
            "else{B.state(u,0,0,false);}}catch(e){}};" +
            "window.__ksYtReport=function(){h.report(true);};" +
            "var push=history.pushState;if(push){history.pushState=function(){var r=push.apply(this,arguments);setTimeout(function(){h.report(true);},500);return r;};}" +
            "var rep=history.replaceState;if(rep){history.replaceState=function(){var r=rep.apply(this,arguments);setTimeout(function(){h.report(true);},500);return r;};}" +
            "window.addEventListener('popstate',function(){setTimeout(function(){h.report(true);},500);});" +
            "document.addEventListener('yt-navigate-finish',function(){setTimeout(function(){h.report(true);},500);},true);" +
            "document.addEventListener('visibilitychange',function(){h.report(true);});" +
            "window.addEventListener('pagehide',function(){h.report(true);});" +
            "window.addEventListener('beforeunload',function(){h.report(true);});" +
            "h.attach=function(v){if(!v||v.__ksAttached)return;v.__ksAttached=true;" +
            "['loadedmetadata','durationchange','play','playing','pause','seeked','ended','timeupdate'].forEach(function(ev){v.addEventListener(ev,function(){h.report(ev!=='timeupdate');});});};" +
            "h.scan=function(){try{var vs=document.querySelectorAll('video');for(var i=0;i<vs.length;i++)h.attach(vs[i]);}catch(e){}};" +
            "setInterval(h.scan,1000);" +
            "}" +
            "h.scan();h.report(true);" +
            "var target=" + (targetMs / 1000.0) + ";" +
            "if(target>3&&!window.__ksYtResumed){" +
            "var tries=0;" +
            "var trySeek=function(){try{h.scan();" +
            (rid != null && rid.length() > 0 ? "if(location.href.indexOf(" + jsQuote(rid) + ")<0)return;" : "") +
            "if(document.querySelector('.ad-showing')||document.querySelector('.ad-interrupting'))return;" +
            "var v=document.querySelector('video');if(!v)return;var d=v.duration||0;if(!(d>0)||target>=d-2)return;" +
            "if(Math.abs((v.currentTime||0)-target)>2){try{v.currentTime=target;}catch(e){}}" +
            "window.__ksYtResumed=true;" +
            (playOn ? "if(v.paused){try{var p=v.play();if(p&&p.catch)p.catch(function(){});}catch(e){}}" : "") +
            "clearInterval(iv);}catch(e){}};" +
            "var iv=setInterval(function(){trySeek();if(++tries>70)clearInterval(iv);},500);" +
            "setTimeout(trySeek,200);" +
            "}" +
            "}catch(e){}})()";
        try {
            if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(code, null);
            else web.loadUrl("javascript:" + code);
        } catch (Throwable ignored) { }
    }

    private void captureNow() {
        if (web == null || destroyed) return;
        String code = "(function(){try{if(window.__ksYtReport)window.__ksYtReport();}catch(e){}})()";
        try {
            if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(code, null);
            else web.loadUrl("javascript:" + code);
        } catch (Throwable ignored) { }
    }

    private void notifyFullscreen() {
        if (!destroyed && listener != null) listener.onFullscreen(userFull || customView != null);
    }

    private void applyUserFull() {
        if (prayerBar != null) prayerBar.setVisibility(userFull ? View.GONE : View.VISIBLE);
        if (fsIcon != null) fsIcon.setActive(userFull);
        try { setContentDescription(I18n.t(userFull ? "Exit full screen" : "Full screen")); } catch (Throwable ignored) { }
    }

    void exitFullscreen() {
        if (customView != null) { try { hideCustom(); } catch (Throwable ignored) { } }
        if (userFull) {
            userFull = false;
            applyUserFull();
            notifyFullscreen();
        }
    }

    private void toggleUserFull() {
        if (customView != null) return;
        userFull = !userFull;
        applyUserFull();
        notifyFullscreen();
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

    private View dotView(Context c, int size) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return v;
    }

    /** 1.0.17: deslizar la barra de oraciones (o tocarla) alterna entre horarios y la iqama / el mezquita más cercano. */
    private void attachPrayerTouch() {
        final float slop = Math.max(6f, 7f * s);
        prayerBar.setOnTouchListener(new View.OnTouchListener() {
            float downRawX, downRawY, downX, downY;
            boolean moved, swiping, decided;
            long downTime;
            int startPage;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (userFull) return false;
                        normalizePrayerPages();
                        downRawX = e.getRawX(); downRawY = e.getRawY();
                        downX = e.getX(); downY = e.getY();
                        moved = false; swiping = false; decided = false;
                        startPage = prayerPage;
                        downTime = System.currentTimeMillis();
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = e.getX() - downX, dy = e.getY() - downY;
                        if (!decided) {
                            if (Math.abs(dx) > slop || Math.abs(dy) > slop) {
                                decided = true;
                                if (!floating) {
                                    if (Math.abs(dx) > Math.abs(dy) * 1.2f) {
                                        swiping = true;
                                        beginSwipe(dx >= 0 ? 1 : -1);
                                    } else {
                                        moved = true;
                                    }
                                }
                            }
                        }
                        if (floating) {
                            if (decided) {
                                View parent = (View) getParent();
                                if (parent == null || !(getLayoutParams() instanceof FrameLayout.LayoutParams)) return true;
                                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
                                float maxX = Math.max(0, parent.getWidth() - getWidth());
                                float maxY = Math.max(0, parent.getHeight() - getHeight());
                                float nx = Math.max(0, Math.min(maxX, lp.leftMargin + (e.getRawX() - downRawX)));
                                float ny = Math.max(0, Math.min(maxY, lp.topMargin + (e.getRawY() - downRawY)));
                                if ((int) nx != lp.leftMargin || (int) ny != lp.topMargin) {
                                    lp.leftMargin = (int) nx; lp.topMargin = (int) ny;
                                    setLayoutParams(lp);
                                    moved = true;
                                }
                            }
                            return true;
                        }
                        if (swiping) {
                            updateSwipe(dx);
                            return true;
                        }
                        if (decided) moved = true;
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL: {
                        boolean cancel = e.getActionMasked() == MotionEvent.ACTION_CANCEL;
                        if (floating) {
                            if (!cancel && moved && listener != null && getLayoutParams() instanceof FrameLayout.LayoutParams) {
                                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
                                listener.onDragEnd(lp.leftMargin / s, lp.topMargin / s);
                            }
                            if (!cancel && !moved && System.currentTimeMillis() - downTime < 450) togglePrayerPage();
                            return true;
                        }
                        if (swiping && !cancel) {
                            float dx = e.getX() - downX;
                            int w = prayerPages != null ? prayerPages.getWidth() : 0;
                            float threshold = Math.max(slop * 2f, w * 0.18f);
                            if (Math.abs(dx) >= threshold) settlePrayerPages(prayerPage == 0 ? 1 : 0, swipeSign);
                            else settlePrayerPages(startPage, swipeSign);
                        } else if (swiping) {
                            settlePrayerPages(startPage, swipeSign);
                        } else if (!decided && !cancel && System.currentTimeMillis() - downTime < 450) {
                            togglePrayerPage();
                        } else {
                            normalizePrayerPages();
                        }
                        swiping = false; decided = false; moved = false;
                        return true;
                    }
                }
                return false;
            }
        });
    }

    private View pageView(int page) {
        return page == 1 ? prayerPage2 : prayerPage1;
    }

    private void beginSwipe(int dir) {
        if (prayerPages == null) return;
        swipeSign = dir;
        prayerPage1.animate().cancel();
        prayerPage2.animate().cancel();
        int w = prayerPages.getWidth();
        View cur = pageView(prayerPage);
        View other = pageView(prayerPage == 0 ? 1 : 0);
        cur.setVisibility(View.VISIBLE);
        other.setVisibility(View.VISIBLE);
        cur.setTranslationX(0);
        other.setTranslationX(dir > 0 ? -w : w);
    }

    private void updateSwipe(float dx) {
        if (prayerPages == null) return;
        int w = Math.max(1, prayerPages.getWidth());
        float d = swipeSign > 0 ? Math.max(0, Math.min(w, dx)) : Math.min(0, Math.max(-w, dx));
        View cur = pageView(prayerPage);
        View other = pageView(prayerPage == 0 ? 1 : 0);
        cur.setTranslationX(d);
        other.setTranslationX((swipeSign > 0 ? -w : w) + d);
    }

    private void settlePrayerPages(final int targetPage, int dir) {
        if (prayerPages == null) { prayerPage = targetPage; updatePrayerDots(); return; }
        int w = Math.max(1, prayerPages.getWidth());
        final View cur = pageView(prayerPage);
        final View other = pageView(prayerPage == 0 ? 1 : 0);
        final boolean commit = targetPage != prayerPage;
        final View inPage = commit ? other : cur;
        final View outPage = commit ? cur : other;
        final float outTo = commit ? (dir >= 0 ? w : -w) : (swipeSign >= 0 ? -w : w);
        if (commit) prayerPage = targetPage;
        updatePrayerDots();
        inPage.animate().translationX(0).setDuration(150).start();
        outPage.animate().translationX(outTo).setDuration(150).withEndAction(new Runnable() {
            public void run() {
                if (prayerPage == targetPage) {
                    inPage.setTranslationX(0);
                    outPage.setTranslationX(0);
                    outPage.setVisibility(View.GONE);
                }
            }
        }).start();
    }

    private void normalizePrayerPages() {
        if (prayerPages == null) return;
        prayerPage1.animate().cancel();
        prayerPage2.animate().cancel();
        prayerPage1.setTranslationX(0);
        prayerPage2.setTranslationX(0);
        prayerPage1.setVisibility(prayerPage == 0 ? View.VISIBLE : View.GONE);
        prayerPage2.setVisibility(prayerPage == 1 ? View.VISIBLE : View.GONE);
        updatePrayerDots();
    }

    private void togglePrayerPage() {
        prayerPage = prayerPage == 0 ? 1 : 0;
        normalizePrayerPages();
    }

    private void updatePrayerDots() {
        if (prayerDot1 == null) return;
        styleDot(prayerDot1, prayerPage == 0);
        styleDot(prayerDot2, prayerPage == 1);
    }

    private void styleDot(View v, boolean on) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(on ? Main.RED : Main.MUTED);
        if (!on) d.setAlpha(110);
        v.setBackground(d);
    }

    void setPrayer(String times, String remain) {
        if (timesTv != null && times != null) timesTv.setText(times);
        if (remainTv != null && remain != null) remainTv.setText(remain);
    }

    void setPrayerExtra(String iqama, String mosque) {
        if (iqamaTv != null && iqama != null) iqamaTv.setText(iqama);
        if (mosqueTv != null && mosque != null) mosqueTv.setText(mosque);
    }

    void setPrayerRtl(boolean rtl) {
        if (prayerStyleDone && rtl == prayerRtl) return;
        prayerStyleDone = true;
        prayerRtl = rtl;
        if (Build.VERSION.SDK_INT >= 17 && prayerBar != null)
            prayerBar.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        int g = (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL;
        if (timesTv != null) timesTv.setGravity(g);
        if (remainTv != null) remainTv.setGravity(g);
        if (iqamaTv != null) iqamaTv.setGravity(g);
        if (mosqueTv != null) mosqueTv.setGravity(g);
        int pad = Math.max(8, (int) (14 * s));
        if (prayerPage1 != null) prayerPage1.setPadding(rtl ? pad : 0, 0, rtl ? 0 : pad, 0);
        if (prayerPage2 != null) prayerPage2.setPadding(rtl ? pad : 0, 0, rtl ? 0 : pad, 0);
        if (prayerDots != null && prayerDots.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams dlp = (FrameLayout.LayoutParams) prayerDots.getLayoutParams();
            dlp.gravity = Gravity.BOTTOM | (rtl ? Gravity.LEFT : Gravity.RIGHT);
            prayerDots.setLayoutParams(dlp);
        }
    }

    void onPause() {
        paused = true;
        if (web == null) return;
        captureNow();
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
        if (!destroyed) captureNow();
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
