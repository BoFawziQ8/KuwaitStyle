package com.stradaos.launcher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.audio.AudioAttributes;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.MergingMediaSource;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.source.hls.HlsMediaSource;
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource;
import com.google.android.exoplayer2.video.VideoSize;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;

/**
 * 1.0.16: ventana de YouTube para el tema «YouTube». Arriba lleva la barra de oraciones (los cinco horarios y lo que
 * falta para la próxima) y debajo el buscador y el reproductor. Se usa pegada al mapa (mitad del tema)
 * o como ventana flotante que se arrastra desde la barra de oraciones.
 * 1.0.18: reproductor propio dentro de la ventana (NewPipeExtractor + ExoPlayer) o la página web mobile, integrados.
 */
@SuppressLint("SetJavaScriptEnabled")
final class YouTubePane extends FrameLayout {

    interface Listener {
        void onClose();
        void onToggleFloat();
        void onDragEnd(float x, float y);
        void onFullscreen(boolean full);
        void onRefreshMosque();
    }

    private static final String K_URL = "yt_url";
    private static final String K_POS_URL = "yt_pos_url";
    private static final String K_POS_MS = "yt_pos_ms";
    private static final String K_POS_PLAY = "yt_pos_playing";
    private static final String UA = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private final float s;
    private final SharedPreferences prefs;
    private final Listener listener;
    private final boolean floating;
    private final String engine;
    private final String homeUrl;
    /** 1.0.18: la fuente del video del carrusel es TikTok Lite (abre la app instalada, no una web). */
    private final boolean tiktok;
    private final LinearLayout column;
    private View header;
    private PrayerBar prayerBar;
    private boolean prayerStripHidden;
    private EditText input;
    private LinearLayout toolBar, toolButtons;
    private View externalBtn, fsBox, backBtn, reloadBtn;
    private TextView toggleTv, closeTv, tvBtn;
    private TextView appStatusTv;
    private String ytAppPkgCache;
    private String lastAppQuery;
    private boolean narrowLayout;
    private float respPw = -1f;
    private WebView web;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private FsIcon fsIcon;
    private volatile String curUrl;
    private String resumeUrl;
    private long resumeMs;
    private boolean resumePlay;
    private boolean resumeUsed;
    private boolean userFull, paused;
    private boolean callHeld, webCallResume;   // 1.0.30: pausado por una llamada en curso
    private int callResumeGen;
    private volatile boolean webPlaying;
    private volatile String webTitle, webArtist;
    private volatile long webPosMs, webDurMs, webPosAtMs, webStamp;
    private volatile long paneTouchAt;
    private volatile boolean destroyed;

    /** Avisa al inicio cuando cambia lo que suena en la ventana (página web, YouTube nativo o canal en directo). */
    interface StateCb { void onChanged(YouTubePane p); }
    private volatile StateCb stateCb;
    void setStateCb(StateCb c) { stateCb = c; }

    // ---- in-window player ----
    private LinearLayout nativeCol, homeBox, listRows, infoBox, relatedRows;
    private ScrollView homeScroll;
    private FrameLayout contentHost;
    private LinearLayout listView;
    private LinearLayout playerView;
    private TextView listHeader, titleTv, subTv, timeTv, errorTv, relatedLabel;
    private final ArrayList<Vid> listItems = new ArrayList<Vid>();
    private final ArrayList<Vid> relatedItems = new ArrayList<Vid>();
    /** 1.0.18: botones del coche (siguiente/anterior): historial, posición en resultados y en relacionados. */
    private final ArrayList<Vid> carHistory = new ArrayList<Vid>();
    private int carHistPos = -1, carListIdx = -1, carRelIdx = 0;
    private boolean carHistSkip;
    private Vid current;
    private String lastQuery;
    private int viewMode; // 0 home, 1 list, 2 player
    private int opGen;
    private long resumeAtMs;
    private String pausedId;
    private FrameLayout videoBox;
    private AspectFrame aspect;
    private float videoRatio = 16f / 9f;
    private SurfaceView surface;
    private SeekBar seekBar;
    private FrameLayout playBtnBox;
    private ImageView playIcon;
    private ProgressBar loadingBox;
    private View errorBox;
    private long curDurMs;
    private boolean dragging;
    private boolean playedBeforePause;
    private long lastSaveMs;
    private Handler mainHandler;
    private ExecutorService ioExec, thumbExec;
    private SimpleExoPlayer player;
    private StageLayout stageLayout;
    private View infoScroll, fullExit;
    private GradientDrawable outerBg, videoBg;
    private LinearLayout controlsBar;
    private boolean isLive;
    private String liveName, liveUrl;
    static final String[][] LIVE_CHANNELS = {
        {"Kuwait TV", "https://kwtktv1ta.cdn.mangomolo.com/ktv1/smil:ktv1.stream.smil/chunklist.m3u8"},
        {"Kuwait News", "https://kwtkbta.cdn.mangomolo.com/kb/smil:kb.stream.smil/chunklist.m3u8"},
        {"Kuwait Sports", "https://kwtspta.cdn.mangomolo.com/sp/smil:sp.stream.smil/chunklist.m3u8"},
        {"Kuwait Sports 2", "https://kwtsplta.cdn.mangomolo.com/spl/smil:spl.stream.smil/chunklist.m3u8"},
        {"Ethraa", "https://kwtethta.cdn.mangomolo.com/eth/smil:eth.stream.smil/chunklist.m3u8"},
        {"Al Arabi", "https://kwtktvata.cdn.mangomolo.com/ktva/smil:tktva.stream.smil/chunklist.m3u8"},
        {"Al Qurain", "https://kwtktvaqta.cdn.mangomolo.com/ktvaq/smil:tktvaq.stream.smil/chunklist.m3u8"},
        {"KTV2", "https://kwtktv2ta.cdn.mangomolo.com/ktv2/smil:ktv2.stream.smil/chunklist.m3u8"},
    };
    // 1.0.38: escala dinámica del contenido de la ventana (flotante 460×390 = 1): crece al agrandarla y encoge al reducirla
    private static final float DYN_REF_W = 460f, DYN_REF_H = 390f;
    private float dyn = 1f;
    private static final class DynTv {
        final java.lang.ref.WeakReference<TextView> ref;
        final float base;
        DynTv(TextView v, float base) { ref = new java.lang.ref.WeakReference<TextView>(v); this.base = base; }
    }
    private final ArrayList<DynTv> dynTvs = new ArrayList<DynTv>();
    private final ArrayList<LinearLayout> liveRows = new ArrayList<LinearLayout>();
    private TextView liveHdr;
    // 1.0.41: vista/overlay de «قنوات الكويت» propia, independiente de la pagina de inicio (motor nativo, web o app)
    private ScrollView tvScroll;
    private LinearLayout tvBox;
    private FrameLayout tvOverlay;
    private final ArrayList<LinearLayout> tvRows = new ArrayList<LinearLayout>();
    private TextView tvHdr;
    private boolean tvOverlayOn, playerFromTv, webWasPlaying;
    private final Runnable dynRun = new Runnable() {
        @Override public void run() { applyDyn(); }
    };
    private static final long CONTROLS_HIDE_MS = 3500L;
    private final Runnable hideControlsRun = new Runnable() {
        @Override public void run() {
            if (destroyed || controlsBar == null) return;
            if (!immersiveFull() || !isNativePlaying() || dragging) return;
            controlsBar.setVisibility(View.GONE);
        }
    };

    private static volatile boolean npReady;

    private final LruCache<String, Bitmap> thumbCache = new LruCache<String, Bitmap>(6 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) {
            return value == null ? 0 : value.getByteCount();
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (destroyed || !isNative() || viewMode != 2) return;
            updateProgress();
            savePos(false);
            if (mainHandler != null) mainHandler.postDelayed(this, 1000);
        }
    };

    YouTubePane(Activity host, float s, SharedPreferences prefs, boolean floating, Listener listener) {
        this(host, s, prefs, floating, listener, false);
    }

    YouTubePane(Activity host, float s, SharedPreferences prefs, boolean floating, Listener listener, boolean tiktok) {
        super(host);
        this.s = s;
        this.prefs = prefs;
        this.listener = listener;
        this.floating = floating;
        this.tiktok = tiktok;
        boolean ar = isAr();
        homeUrl = tiktok ? "https://www.tiktok.com/" : "https://m.youtube.com/?hl=" + (ar ? "ar" : "en");
        String eng = "native";
        if (tiktok) eng = "app";
        else {
            try { eng = prefs.getString("yt_engine", "native"); } catch (Throwable ignored) { }
            if (eng == null) eng = "native";
            if (!"web".equals(eng) && !"app".equals(eng)) eng = "native";
        }
        engine = eng;

        GradientDrawable outer = bg(Main.CARD, 20);
        outerBg = outer;
        if (floating) outer.setStroke(Math.max(1, (int) (1.5f * s)), Main.RED);
        setBackground(outer);
        setClickable(true);

        column = new LinearLayout(host);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        header = buildHeader(host, ar);
        column.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if ("web".equals(engine)) initWebBody(host);
        else if (isApp()) initAppBody(host);
        else buildNativeBody(host);
    }

    /** 1.0.18: dentro de la página del video (fuente «YouTube») no hay ventana flotante: sin botón Popup. */
    void hidePopupButton() {
        if (toggleTv != null) toggleTv.setVisibility(View.GONE);
    }

    private boolean isAr() {
        return I18n.lang != null && I18n.lang.startsWith("ar");
    }

    private boolean isNative() {
        return "native".equals(engine);
    }

    private boolean isApp() {
        return "app".equals(engine);
    }

    // ------------------------- header (search bar + controls) -------------------------

    private View buildHeader(Activity host, boolean ar) {
        LinearLayout hd = new LinearLayout(host);
        hd.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (8 * s);
        hd.setPadding(p, p, p, (int) (4 * s));

        final PrayerBar.Mover pm = floating ? new PrayerBar.Mover() {
            int startL, startT;
            public void beginDrag() {
                if (YouTubePane.this.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) YouTubePane.this.getLayoutParams();
                    startL = lp.leftMargin; startT = lp.topMargin;
                }
            }
            public void drag(float dx, float dy) {
                View parent = (View) YouTubePane.this.getParent();
                if (parent == null || !(YouTubePane.this.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) YouTubePane.this.getLayoutParams();
                float maxX = Math.max(0, parent.getWidth() - YouTubePane.this.getWidth());
                float maxY = Math.max(0, parent.getHeight() - YouTubePane.this.getHeight());
                int nx = (int) Math.max(0, Math.min(maxX, startL + dx));
                int ny = (int) Math.max(0, Math.min(maxY, startT + dy));
                if (nx != lp.leftMargin || ny != lp.topMargin) {
                    lp.leftMargin = nx; lp.topMargin = ny;
                    YouTubePane.this.setLayoutParams(lp);
                }
            }
            public void endDrag(boolean moved) {
                if (moved && listener != null && YouTubePane.this.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) YouTubePane.this.getLayoutParams();
                    listener.onDragEnd(lp.leftMargin / s, lp.topMargin / s);
                }
            }
        } : null;
        prayerBar = new PrayerBar(host, s, prefs, new Runnable() {
            public void run() { if (listener != null) listener.onRefreshMosque(); }
        }, pm);
        hd.addView(prayerBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        prayerBar.setRtl(ar);

        LinearLayout bar = new LinearLayout(host);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, (int) (6 * s), 0, (int) (2 * s));
        toolBar = bar;

        input = new EditText(host);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, 12f * s * Main.FONT);
        input.setTextColor(Main.TEXT);
        input.setHintTextColor(Main.MUTED);
        input.setHint(I18n.t(tiktok ? "Search TikTok Lite or paste a link" : "Search YouTube or paste a link"));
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
        backBtn = toolIcon(host, "arrow_back", new Runnable() { public void run() { back(); } });
        toolButtons.addView(backBtn);
        reloadBtn = toolIcon(host, "autorenew", new Runnable() { public void run() { reload(); } });
        toolButtons.addView(reloadBtn);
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

        if (!tiktok) {
            tvBtn = text(host, "Kuwait channels", 10.5f, Main.TEXT, true);
            TextView tvb = tvBtn;
            tvb.setGravity(Gravity.CENTER);
            tvb.setSingleLine(true);
            tvb.setBackground(bg(Main.BTN, 10));
            tvb.setPadding((int) (6 * s), 0, (int) (6 * s), 0);
            tvb.setContentDescription(I18n.t("Kuwait TV channels"));
            tvb.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showTvChannels(); } });
            LinearLayout.LayoutParams vblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) (24 * s));
            vblp.leftMargin = (int) (2 * s);
            toolButtons.addView(tvb, vblp);
        }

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
        if (isApp()) {
            if (backBtn != null) backBtn.setVisibility(View.GONE);
            if (reloadBtn != null) reloadBtn.setVisibility(View.GONE);
            if (externalBtn != null) externalBtn.setVisibility(View.GONE);
            if (fsBox != null) fsBox.setVisibility(View.GONE);
        }
        bar.addView(toolButtons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hd.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return hd;
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        // 1.0.18: la barra se adapta al ancho ANTES de medir a sus hijos; en onSizeChanged (al final del pase de layout) el requestLayout se ignora
        if (MeasureSpec.getMode(wSpec) != MeasureSpec.UNSPECIFIED)
            applyResponsive(MeasureSpec.getSize(wSpec) / Math.max(0.01f, s));
        super.onMeasure(wSpec, hSpec);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // 1.0.38: applyResponsive cambia los LayoutParams de la barra dentro del pase de layout (donde requestLayout se ignora): se re-mide al terminar
        if (toolBar != null) toolBar.post(respRelayout);
        removeCallbacks(dynRun);
        post(dynRun);
    }

    private final Runnable respRelayout = new Runnable() {
        public void run() {
            if (!destroyed && toolBar != null) toolBar.requestLayout();
        }
    };

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
    }

    /** 1.0.17: la barra, las letras y los íconos se ajustan al ancho de la ventana (pegada, flotante o pantalla completa). */
    private void applyResponsive(float pw) {
        if (toolBar == null || input == null || toolButtons == null) return;
        if (Math.abs(pw - respPw) < 0.5f) return;
        respPw = pw;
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
        if (externalBtn != null) externalBtn.setVisibility(isApp() ? View.GONE : pw < 260f ? View.GONE : View.VISIBLE);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, 12f * Math.max(0.82f, k) * s * Main.FONT);
        if (prayerBar != null) prayerBar.setTextScale(k);
        if (toggleTv != null) {
            toggleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, 10.5f * bk * s * Main.FONT);
            int hp = (int) (6 * bk * s);
            toggleTv.setPadding(hp, 0, hp, 0);
        }
        if (tvBtn != null) {
            tvBtn.setTextSize(TypedValue.COMPLEX_UNIT_PX, 10.5f * bk * s * Main.FONT);
            int hp = (int) (6 * bk * s);
            tvBtn.setPadding(hp, 0, hp, 0);
        }
        if (closeTv != null) closeTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, 12.5f * bk * s * Main.FONT);
        for (int i = 0; i < toolButtons.getChildCount(); i++) {
            View b = toolButtons.getChildAt(i);
            ViewGroup.LayoutParams raw = b.getLayoutParams();
            if (!(raw instanceof LinearLayout.LayoutParams)) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
            boolean isClose = b == closeTv, isToggle = b == toggleTv, isChip = isToggle || b == tvBtn;
            int dim = Math.round((isChip ? 24f : 26f) * bk * s);
            lp.width = isChip ? ViewGroup.LayoutParams.WRAP_CONTENT : dim;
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

    private TextView rawText(Context c, String raw, float size, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setText(raw == null ? "" : raw);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s * Main.FONT);
        v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    private TextView text(Context c, String raw, float size, int color, boolean medium) {
        return rawText(c, I18n.t(raw), size, color, medium);
    }

    /** 1.0.38: texto del contenido (listas, inicio, ficha) que además sigue el tamaño real de la ventana. */
    private TextView dynText(TextView v, float base) {
        if (v == null) return null;
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, base * s * Main.FONT * dyn);
        dynTvs.add(new DynTv(v, base));
        return v;
    }

    private TextView ctext(Context c, String raw, float size, int color, boolean medium) {
        return dynText(text(c, raw, size, color, medium), size);
    }

    private TextView crawText(Context c, String raw, float size, int color, boolean medium) {
        return dynText(rawText(c, raw, size, color, medium), size);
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

    // ------------------------- web engine (original built-in) -------------------------

    private final class YtBridge {
        @android.webkit.JavascriptInterface
        public void state(String url, double timeSec, double durSec, boolean playing, String title, String artist) {
            onWebState(url, timeSec, durSec, playing, title, artist);
        }
    }

    private void initWebBody(Activity host) {
        WebView w;
        try { w = new WebView(host); } catch (Throwable e) { w = null; }
        if (w == null) {
            TextView err = text(host, "Could not open YouTube here", 13, Main.MUTED, false);
            err.setGravity(Gravity.CENTER);
            column.addView(err, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            return;
        }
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
        boolean posPlay = prefs.getBoolean(K_POS_PLAY, false);
        boolean canResume = posMs >= 3000 && sameVideo(posUrl, start);
        resumeUrl = canResume ? posUrl : null;
        resumeMs = canResume ? posMs : 0L;
        resumePlay = canResume && posPlay;
        try { w.loadUrl(start); } catch (Throwable ignored) { }
    }

    private void onWebState(String url, double timeSec, double durSec, boolean playing, String title, String artist) {
        if (destroyed) return;
        webPlaying = playing;
        long now = android.os.SystemClock.elapsedRealtime();
        webPosAtMs = now;
        webPosMs = Double.isNaN(timeSec) || Double.isInfinite(timeSec) || timeSec < 0 ? 0L : Math.round(timeSec * 1000.0);
        webDurMs = Double.isNaN(durSec) || Double.isInfinite(durSec) || durSec < 0 ? 0L : Math.round(durSec * 1000.0);
        webTitle = title != null ? title.trim() : "";
        webArtist = artist != null ? artist.trim() : "";
        webStamp = now;
        if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
            try {
                SharedPreferences.Editor e = prefs.edit();
                e.putString(K_URL, url);
                if (videoId(url) != null && webDurMs > 0) {
                    long t = webPosMs;
                    if (t >= webDurMs - 2000) t = 0;
                    e.putString(K_POS_URL, url).putLong(K_POS_MS, t).putLong("yt_pos_dur_ms", webDurMs)
                        .putBoolean(K_POS_PLAY, playing && t > 0);
                }
                e.apply();
                curUrl = url;
            } catch (Throwable ignored) { }
        }
        notifyWebChanged();
    }

    private void notifyWebChanged() {
        paneTouchAt = android.os.SystemClock.elapsedRealtime();
        if (stateCb == null) return;
        post(new Runnable() { public void run() {
            StateCb c = stateCb;
            if (c != null && !destroyed) c.onChanged(YouTubePane.this);
        }});
    }

    /** 1.0.41: la tarjeta de audio del inicio refleja lo que muestra la ventana: reproductor propio (nativo/canal) o página web. */
    private boolean panePlayerMode() { return isNative() || tvOverlayOn; }

    boolean paneHasMedia() {
        if (destroyed || isApp()) return false;
        if (panePlayerMode()) return current != null || isLive;
        return webVideo();
    }

    boolean panePlaying() {
        if (destroyed || isApp()) return false;
        if (panePlayerMode()) {
            if (player == null) return false;
            try {
                int st = player.getPlaybackState();
                return player.getPlayWhenReady() && st != Player.STATE_ENDED && st != Player.STATE_IDLE;
            } catch (Throwable ignored) { return false; }
        }
        return webIsPlaying();
    }

    boolean paneLive() { return panePlayerMode() && isLive; }

    String paneTitle() {
        if (panePlayerMode()) {
            if (isLive) return liveName != null && liveName.length() > 0 ? I18n.t(liveName) : I18n.t("YouTube");
            String t = titleTv != null ? String.valueOf(titleTv.getText()) : null;
            if (t != null && t.length() > 0) return t;
            return current != null ? current.title : "";
        }
        return webTitle();
    }

    String paneArtist() {
        if (panePlayerMode()) {
            if (isLive) return I18n.t("Live");
            String a = subTv != null ? String.valueOf(subTv.getText()) : null;
            if (a != null && a.length() > 0) return a;
            return current != null ? current.uploader : "";
        }
        return webArtist();
    }

    long paneDurMs() {
        if (panePlayerMode()) {
            if (isLive) return 0;
            if (player != null) {
                try { long d = player.getDuration(); if (d > 0) return d; } catch (Throwable ignored) { }
            }
            return curDurMs > 0 ? curDurMs : 0;
        }
        return webDurMs();
    }

    long panePosNow() {
        if (panePlayerMode()) {
            if (player == null) return Math.max(0, resumeAtMs);
            try { return Math.max(0, player.getCurrentPosition()); } catch (Throwable ignored) { return 0; }
        }
        return webPosNow();
    }

    String paneThumbUrl() {
        if (panePlayerMode()) return !isLive && current != null ? current.thumbUrl : null;
        return webThumbUrl();
    }

    long paneStamp() { return paneTouchAt; }

    /** 1.0.41: pausa lo que suene en esta ventana (deja oír la recitación u otro audio) sin perder la posición. */
    void pauseForOtherAudio() {
        if (destroyed) return;
        if (panePlayerMode()) {
            if (player != null) {
                try { if (player.getPlayWhenReady()) player.setPlayWhenReady(false); } catch (Throwable ignored) { }
            }
            return;
        }
        if (isApp() || web == null) return;
        webCallScript(false);
    }

    /** Motor web: hay una página de video de YouTube abierta en esta ventana. */
    boolean webVideo() {
        return !destroyed && web != null && "web".equals(engine) && videoId(curUrl) != null;
    }

    boolean webIsPlaying() { return webVideo() && webPlaying; }
    String webTitle() { return webTitle; }
    String webArtist() { return webArtist; }
    long webStamp() { return webStamp; }
    long webDurMs() { return webDurMs; }

    long webPosNow() {
        long p = webPosMs;
        if (webPlaying) p += Math.max(0, android.os.SystemClock.elapsedRealtime() - webPosAtMs);
        return webDurMs > 0 && p > webDurMs ? webDurMs : Math.max(0L, p);
    }

    String webThumbUrl() {
        String id = videoId(curUrl);
        return id != null ? "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg" : null;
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
                ws.setUserAgentString(UA);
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
        w.setWebViewClient(Build.VERSION.SDK_INT >= 21 ? new Web21Client() : new WebBaseClient());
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

    /** Cliente web: enlaces externos, estado de la página y bloqueo de anuncios en Android 4.x. */
    private class WebBaseClient extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleUrl(url);
        }
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
            if (adBlockOn() && blockedAdUrl(url)) {
                debugAd("blocked " + url);
                return adEmptyResponse();
            }
            return null;
        }
        @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
            if (url != null && url.startsWith("http")) {
                curUrl = url;
                webPlaying = false;
                notifyWebChanged();
                if (adBlockOn() && isYtPage(url)) injectAdBlock();
            }
        }
        @Override public void onPageFinished(WebView view, String url) {
            if (url != null && url.startsWith("http")) {
                curUrl = url;
                try { prefs.edit().putString(K_URL, url).apply(); } catch (Throwable ignored) { }
                injectTracker(url);
                if (adBlockOn() && isYtPage(url)) injectAdBlock();
                notifyWebChanged();
            }
        }
    }

    /** Cliente web en Android 5+: además mete el bloqueador dentro del HTML de YouTube antes de que corra
     *  cualquier script de la página, para quitar los anuncios de las respuestas antes de que se programen. */
    private final class Web21Client extends WebBaseClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            try {
                if (adBlockOn() && req != null) {
                    String url = req.getUrl() != null ? req.getUrl().toString() : null;
                    if (blockedAdUrl(url)) {
                        debugAd("blocked " + url);
                        return adEmptyResponse();
                    }
                    if (isYtPage(url) && req.isForMainFrame() && "GET".equalsIgnoreCase(req.getMethod())) {
                        WebResourceResponse r = adBlockHtml(url);
                        if (r != null) return r;
                    }
                }
            } catch (Throwable ignored) { }
            return null;
        }
    }

    private void hideCustom() {
        if (customView != null) {
            try { customView.setKeepScreenOn(false); } catch (Throwable ignored) { }
            try { removeView(customView); } catch (Throwable ignored) { }
            customView = null;
        }
        header.setVisibility(View.VISIBLE);
        syncPrayerBar();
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
            "h.meta=function(){try{var t='',a='';" +
            "var ae=document.querySelector('yt-video-metadata-view-model yt-video-subtitle-view-model span.ytAttributedStringHost, ytm-slim-video-information-renderer #channel-name a, ytm-slim-video-information-renderer a.slim-video-information-channel-vendor, ytm-slim-video-metadata-section-renderer #channel-name a, ytm-slim-owner-renderer #channel-name a, #owner-name a, a.ytp-title-channel-name');" +
            "if(!ae)ae=document.querySelector('ytm-slim-video-information-renderer .slim-video-information-channel-vendor, ytm-slim-video-information-renderer #channel-name, ytm-channel-name');" +
            "if(ae)a=(ae.textContent||'').replace(/\\s+/g,' ').trim().slice(0,80);" +
            "t=(document.title||'').replace(/\\s*[-\u2013\u2014|]\\s*YouTube\\s*$/i,'').trim();" +
            "if(!t||/^YouTube$/i.test(t)){var te=document.querySelector('yt-video-metadata-view-model h1, ytm-slim-video-information-renderer .slim-video-information-title, h1.title');if(te)t=(te.textContent||'').replace(/\\s+/g,' ').trim();}" +
            "return [t,a];}catch(e){return ['',''];}};" +
            "h.report=function(force){try{var now=Date.now();if(!force&&now-h.last<1500)return;h.last=now;" +
            "var u=location.href;var m=h.meta();var ti=m[0],ar=m[1];" +
            "if(h.lastUrl!==u){h.lastUrl=u;h.urlAt=now;B.state(u,0,0,false,ti,ar);return;}" +
            "if(now-h.urlAt<1500)return;" +
            "if(document.querySelector('.ad-showing')||document.querySelector('.ad-interrupting'))return;" +
            "var v=document.querySelector('video');" +
            "if(v){var d=(v.duration>0&&isFinite(v.duration))?v.duration:0;B.state(u,v.currentTime||0,d,!(v.paused||v.ended),ti,ar);}" +
            "else{B.state(u,0,0,false,ti,ar);}}catch(e){}};" +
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

    // ------------------------- YouTube web ad blocker -------------------------

    private static final String[] AD_HOSTS = {
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "2mdn.net", "googletagservices.com", "moatads.com", "adsafeprotected.com",
        "doubleverify.com", "serving-sys.com", "adnxs.com", "scorecardresearch.com", "quantserve.com"
    };
    private static volatile String adBlockJsCache;
    private static int adLogCount;

    /** Diagnóstico del bloqueador (logcat): solo las primeras señales, para no llenar el registro. */
    private static void debugAd(String msg) {
        try { if (adLogCount++ < 60) android.util.Log.i("KSYT", "adblock " + msg); } catch (Throwable ignored) { }
    }

    private boolean adBlockOn() {
        if (tiktok) return false;
        try { return prefs.getBoolean("yt_adblock", true); } catch (Throwable ignored) { return true; }
    }

    private static boolean isYtPage(String url) {
        if (url == null) return false;
        try {
            String h = Uri.parse(url).getHost();
            if (h == null) return false;
            h = h.toLowerCase(Locale.US);
            return h.equals("youtube.com") || h.endsWith(".youtube.com") || h.equals("youtu.be") || h.endsWith(".youtu.be");
        } catch (Throwable ignored) { return false; }
    }

    private static boolean adHost(String host) {
        for (String h : AD_HOSTS) if (host.equals(h) || host.endsWith("." + h)) return true;
        return false;
    }

    private static boolean blockedAdUrl(String url) {
        if (url == null) return false;
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.US);
            if (adHost(host)) return true;
            if (host.equals("youtube.com") || host.endsWith(".youtube.com")) {
                String p = u.getPath();
                if (p != null) {
                    p = p.toLowerCase(Locale.US);
                    if (p.startsWith("/pagead/") || p.startsWith("/api/stats/ads") || p.startsWith("/get_midroll_info")
                        || p.startsWith("/youtubei/v1/player/ad_break") || p.startsWith("/pcs/activeview")
                        || p.equals("/sw.js")) return true;
                }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private static WebResourceResponse adEmptyResponse() {
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
    }

    private static String adBlockJs(Context c) {
        if (c == null) return null;
        String s = adBlockJsCache;
        if (s != null) return s;
        try {
            InputStream in = c.getAssets().open("yt_adblock.js");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            s = new String(bo.toByteArray(), "UTF-8");
            adBlockJsCache = s;
            return s;
        } catch (Throwable ignored) { return null; }
    }

    private void injectAdBlock() {
        if (web == null || destroyed || !adBlockOn()) return;
        String code = adBlockJs(getContext());
        if (code == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(code, null);
            else web.loadUrl("javascript:" + code);
        } catch (Throwable ignored) { }
    }

    private static final int AD_MAX_HTML = 6 * 1024 * 1024;

    /** 1.0.35: descarga el HTML de la página de YouTube y le mete el bloqueador como primer script, antes de
     *  los scripts de YouTube, para que limpie los anuncios de las respuestas (video y portada) antes de que el
     *  reproductor los use. Si algo falla devuelve null y la página carga normal; el bloqueador se inyecta
     *  igualmente al empezar y al terminar de cargar. */
    private WebResourceResponse adBlockHtml(String url) {
        if (web == null || url == null) return null;
        if (!url.startsWith("https://") && !url.startsWith("http://")) return null;
        String js = adBlockJs(getContext());
        if (js == null || js.length() == 0) return null;
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setUseCaches(false);
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
            c.setRequestProperty("Accept-Encoding", "identity");
            try {
                String ua = web.getSettings().getUserAgentString();
                if (ua != null && ua.length() > 0) c.setRequestProperty("User-Agent", ua);
            } catch (Throwable ignored) { }
            try {
                String ck = CookieManager.getInstance().getCookie(url);
                if (ck != null && ck.length() > 0) c.setRequestProperty("Cookie", ck);
            } catch (Throwable ignored) { }
            int code = c.getResponseCode();
            if (code != 200) return null;
            String ct = c.getContentType();
            if (ct == null) return null;
            ct = ct.toLowerCase(Locale.US);
            if (!ct.startsWith("text/html") && !ct.startsWith("application/xhtml")) return null;
            InputStream in = c.getInputStream();
            String enc = c.getContentEncoding();
            if (enc != null && enc.toLowerCase(Locale.US).contains("gzip")) in = new GZIPInputStream(in);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > AD_MAX_HTML) { try { in.close(); } catch (Throwable ignored) { } return null; }
                bo.write(buf, 0, n);
            }
            try { in.close(); } catch (Throwable ignored) { }
            // cookies nuevos de la respuesta, que el reproductor necesita
            try {
                String finalUrl = c.getURL() != null ? c.getURL().toString() : url;
                CookieManager cm = CookieManager.getInstance();
                Map<String, List<String>> hf = c.getHeaderFields();
                if (hf != null) {
                    for (Map.Entry<String, List<String>> e : hf.entrySet()) {
                        if (e.getKey() != null && e.getKey().equalsIgnoreCase("Set-Cookie") && e.getValue() != null) {
                            for (String v : e.getValue()) if (v != null) cm.setCookie(finalUrl, v);
                        }
                    }
                }
            } catch (Throwable ignored) { }
            String html = new String(bo.toByteArray(), "UTF-8");
            if (html.indexOf("__ksAdBlock") >= 0) return null;
            String tag = "<script>" + js + "</script>";
            String low = html.toLowerCase(Locale.US);
            int at = -1;
            int hd = low.indexOf("<head");
            while (hd >= 0) {
                int after = hd + 5;
                char ch = after < low.length() ? low.charAt(after) : '>';
                if (ch == '>' || Character.isWhitespace(ch)) {
                    int gt = low.indexOf('>', hd);
                    if (gt >= 0) at = gt + 1;
                    break;
                }
                hd = low.indexOf("<head", after);
            }
            if (at < 0) {
                int dt = low.indexOf("<!doctype");
                if (dt >= 0) { int gt = low.indexOf('>', dt); if (gt >= 0) at = gt + 1; }
            }
            if (at < 0 || at > html.length()) at = 0;
            String out = html.substring(0, at) + tag + html.substring(at);
            debugAd("html " + url);
            return new WebResourceResponse("text/html", "UTF-8", new ByteArrayInputStream(out.getBytes("UTF-8")));
        } catch (Throwable ignored) {
            return null;
        } finally {
            try { if (c != null) c.disconnect(); } catch (Throwable ignored) { }
        }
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

    private boolean immersiveFull() {
        return userFull && isNative() && viewMode == 2;
    }

    private boolean isNativePlaying() {
        if (player == null) return false;
        try {
            return player.getPlayWhenReady() && player.getPlaybackState() == Player.STATE_READY;
        } catch (Throwable ignored) { return false; }
    }

    private void cancelControlsHide() {
        if (mainHandler != null) mainHandler.removeCallbacks(hideControlsRun);
    }

    private void showControls() {
        cancelControlsHide();
        if (controlsBar != null) controlsBar.setVisibility(View.VISIBLE);
        if (immersiveFull() && isNativePlaying() && !dragging && !destroyed && mainHandler != null)
            mainHandler.postDelayed(hideControlsRun, CONTROLS_HIDE_MS);
    }

    private void applyUserFull() {
        if (isNative()) {
            boolean immersive = immersiveFull();
            if (header != null) header.setVisibility(immersive ? View.GONE : View.VISIBLE);
            if (stageLayout != null) stageLayout.setFill(immersive);
            if (infoScroll != null) infoScroll.setVisibility(View.GONE);
            if (fullExit != null) {
                fullExit.setVisibility(immersive ? View.VISIBLE : View.GONE);
                if (immersive) fullExit.bringToFront();
            }
            if (videoBg != null) videoBg.setCornerRadius(immersive ? 0 : 12 * s);
            if (outerBg != null) {
                outerBg.setCornerRadius(immersive ? 0 : 20 * s);
                if (floating) outerBg.setStroke(immersive ? 0 : Math.max(1, (int) (1.5f * s)), Main.RED);
            }
            if (nativeCol != null && nativeCol.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) nativeCol.getLayoutParams();
                int m = immersive ? 0 : (int) (4 * s);
                if (lp.leftMargin != m || lp.rightMargin != m || lp.bottomMargin != m) {
                    lp.leftMargin = lp.rightMargin = lp.bottomMargin = m;
                    nativeCol.setLayoutParams(lp);
                }
            }
            if (controlsBar != null) {
                if (immersive) showControls();
                else { cancelControlsHide(); controlsBar.setVisibility(View.VISIBLE); }
            }
        } else {
            syncPrayerBar();
        }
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

    // ------------------------- in-window player + app engines (1.0.18) -------------------------

    private static final class Vid {
        final String id, title, uploader, thumbUrl;
        final long durSec;

        Vid(String id, String title, String uploader, long durSec) {
            this.id = id;
            this.title = title == null ? "" : title;
            this.uploader = uploader == null ? "" : uploader;
            this.durSec = durSec;
            this.thumbUrl = "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg";
        }
    }

    private static final class NpDownloader extends Downloader {
        @Override public Response execute(Request req) throws IOException, ReCaptchaException {
            HttpURLConnection conn = (HttpURLConnection) new URL(req.url()).openConnection();
            try {
                conn.setRequestMethod(req.httpMethod());
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(25000);
                Map<String, List<String>> hdrs = req.headers();
                if (hdrs != null) {
                    for (Map.Entry<String, List<String>> e : hdrs.entrySet()) {
                        if (e.getKey() == null || e.getValue() == null) continue;
                        for (String v : e.getValue()) if (v != null) conn.addRequestProperty(e.getKey(), v);
                    }
                }
                byte[] data = req.dataToSend();
                if (data != null && data.length > 0) {
                    conn.setDoOutput(true);
                    conn.getOutputStream().write(data);
                }
                int code = conn.getResponseCode();
                InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String body = "";
                if (is != null) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] b = new byte[8192];
                    int n;
                    while ((n = is.read(b)) > 0) bo.write(b, 0, n);
                    is.close();
                    body = new String(bo.toByteArray(), "UTF-8");
                }
                return new Response(code, conn.getResponseMessage(), conn.getHeaderFields(), body, req.url());
            } finally {
                try { conn.disconnect(); } catch (Throwable ignored) { }
            }
        }
    }

    private static void initExtractor() {
        if (npReady) return;
        synchronized (YouTubePane.class) {
            if (npReady) return;
            boolean ar = I18n.lang != null && I18n.lang.startsWith("ar");
            NewPipe.init(new NpDownloader(), Localization.fromLocale(ar ? new Locale("ar", "KW") : new Locale("en")));
            npReady = true;
        }
    }

    private static Vid toVid(StreamInfoItem it) {
        if (it == null) return null;
        String id = videoId(it.getUrl());
        if (id == null) return null;
        return new Vid(id, it.getName(), it.getUploaderName(), it.getDuration());
    }

    /** Video above, prayer board below: a horizontal video takes only its own height and the rest goes to the board. With side=true (tall video in the pane docked beside the map) the video takes exactly its own width and the board becomes a column beside it, so there are no black side bars. */
    private static final class StageLayout extends LinearLayout {
        private boolean fill;
        private float ratio = 16f / 9f;

        StageLayout(Context c) {
            super(c);
            setGravity(Gravity.CENTER_VERTICAL);
        }

        void setFill(boolean f) {
            if (fill != f) { fill = f; requestLayout(); }
        }

        void setRatio(float r) {
            if (r > 0.05f && r < 20f && Math.abs(r - ratio) > 0.005f) {
                ratio = r;
                requestLayout();
            }
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec) - getPaddingLeft() - getPaddingRight();
            int h = MeasureSpec.getSize(hSpec) - getPaddingTop() - getPaddingBottom();
            if (w > 0 && h > 0 && getChildCount() > 0) {
                ViewGroup.LayoutParams lp = getChildAt(0).getLayoutParams();
                int vh = h;
                if (!fill && ratio >= 1.05f) {
                    int ah = Math.round(w / ratio);
                    if (ah < h) vh = ah;
                }
                if (lp != null && (lp.width != ViewGroup.LayoutParams.MATCH_PARENT || lp.height != vh)) {
                    lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                    lp.height = vh;
                }
            }
            super.onMeasure(wSpec, hSpec);
        }
    }

    /** Keeps the video surface at the video's own aspect ratio (letterboxed, never stretched). */
    private static final class AspectFrame extends FrameLayout {
        private float ratio = 16f / 9f;

        AspectFrame(Context c) {
            super(c);
        }

        void setRatio(float r) {
            if (r > 0.05f && r < 20f && Math.abs(r - ratio) > 0.005f) {
                ratio = r;
                requestLayout();
            }
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
            if (w > 0 && h > 0) {
                int cw = w, ch = Math.round(w / ratio);
                if (ch > h) {
                    ch = h;
                    cw = Math.round(h * ratio);
                }
                wSpec = MeasureSpec.makeMeasureSpec(Math.max(1, cw), MeasureSpec.EXACTLY);
                hSpec = MeasureSpec.makeMeasureSpec(Math.max(1, ch), MeasureSpec.EXACTLY);
            }
            super.onMeasure(wSpec, hSpec);
        }
    }

    private void buildNativeBody(Activity host) {
        boolean ar = isAr();
        mainHandler = new Handler(Looper.getMainLooper());
        ioExec = Executors.newSingleThreadExecutor();
        thumbExec = Executors.newFixedThreadPool(2);

        nativeCol = new LinearLayout(host);
        nativeCol.setOrientation(LinearLayout.VERTICAL);
        if (Build.VERSION.SDK_INT >= 17) nativeCol.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        int m = (int) (4 * s);
        nlp.leftMargin = nlp.rightMargin = m;
        nlp.bottomMargin = m;
        column.addView(nativeCol, nlp);

        contentHost = new FrameLayout(host);
        nativeCol.addView(contentHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        homeScroll = new ScrollView(host);
        homeScroll.setFillViewport(true);
        homeScroll.setVerticalScrollBarEnabled(false);
        homeScroll.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) { removeCallbacks(dynRun); post(dynRun); }
            }
        });
        homeBox = new LinearLayout(host);
        homeBox.setOrientation(LinearLayout.VERTICAL);
        int hp = (int) (6 * s);
        homeBox.setPadding(hp, hp, hp, hp);
        homeScroll.addView(homeBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        contentHost.addView(homeScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refreshHome();

        listView = new LinearLayout(host);
        ((LinearLayout) listView).setOrientation(LinearLayout.VERTICAL);
        listHeader = ctext(host, "", 13f, Main.MUTED, false);
        listHeader.setSingleLine(true);
        listHeader.setEllipsize(TextUtils.TruncateAt.END);
        listHeader.setGravity((ar ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        int lhp = (int) (3 * s);
        listHeader.setPadding(lhp, 0, lhp, (int) (3 * s));
        listView.addView(listHeader, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView ls = new ScrollView(host);
        ls.setVerticalScrollBarEnabled(false);
        listRows = new LinearLayout(host);
        listRows.setOrientation(LinearLayout.VERTICAL);
        ls.addView(listRows, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        listView.addView(ls, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        listView.setVisibility(View.GONE);
        contentHost.addView(listView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildPlayerView(host, ar);
        playerView.setVisibility(View.GONE);
        contentHost.addView(playerView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tvScroll = buildTvGridScroll(host);
        tvScroll.setVisibility(View.GONE);
        contentHost.addView(tvScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView fe = text(host, "Normal", 11.5f, Color.WHITE, true);
        fullExit = fe;
        fe.setGravity(Gravity.CENTER);
        fe.setSingleLine(true);
        fullExit.setBackground(bg(0xCC000000, 10));
        int fp = (int) (7 * s);
        fullExit.setPadding((int) (12 * s), fp, (int) (12 * s), fp);
        fullExit.setContentDescription(I18n.t("Exit full screen"));
        fullExit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleUserFull(); }
        });
        FrameLayout.LayoutParams felp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        felp.gravity = Gravity.TOP | Gravity.RIGHT;
        felp.topMargin = felp.rightMargin = (int) (8 * s);
        fullExit.setVisibility(View.GONE);
        addView(fullExit, felp);

        viewMode = 0;
        if (isNative()) {
            final String liveSaved = prefs.getString("yt_live_url", null);
            final String liveNameSaved = prefs.getString("yt_live_name", null);
            if (liveSaved != null && liveSaved.startsWith("http")) {
                mainHandler.post(new Runnable() { public void run() {
                    if (!destroyed) playLive(liveNameSaved != null ? liveNameSaved : "Kuwait TV", liveSaved, false);
                }});
                return;
            }
            final String savedUrl = prefs.getString(K_URL, null);
            final String sid = videoId(savedUrl);
            if (sid != null) {
                String posUrl = prefs.getString(K_POS_URL, null);
                long posMs = prefs.getLong(K_POS_MS, 0L);
                boolean canResume = posMs >= 3000 && sameVideo(posUrl, savedUrl);
                final Vid v = new Vid(sid, "", "", 0);
                final long start = canResume ? posMs : 0L;
                final boolean play = false;
                mainHandler.post(new Runnable() { public void run() {
                    if (!destroyed) playVid(v, start, play, false);
                }});
            }
        }
    }

    private void buildPlayerView(Activity host, final boolean ar) {
        playerView = new LinearLayout(host);
        ((LinearLayout) playerView).setOrientation(LinearLayout.VERTICAL);

        StageLayout stage = new StageLayout(host);
        stageLayout = stage;
        stage.setOrientation(LinearLayout.VERTICAL);
        ((LinearLayout) playerView).addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        videoBox = new FrameLayout(host);
        videoBg = bg(Color.BLACK, 12);
        videoBox.setBackground(videoBg);
        stage.addView(videoBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));

        aspect = new AspectFrame(host);
        surface = new SurfaceView(host);
        aspect.addView(surface, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        alp.gravity = Gravity.CENTER;
        videoBox.addView(aspect, alp);

        LinearLayout controls = new LinearLayout(host);
        controlsBar = controls;
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        if (Build.VERSION.SDK_INT >= 17) controls.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        controls.setBackground(bg(0xB3000000, 9));
        int cp = (int) (4 * s);
        controls.setPadding(cp, cp, cp, cp);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM;
        int cm = (int) (4 * s);
        clp.leftMargin = clp.rightMargin = clp.bottomMargin = cm;
        videoBox.addView(controls, clp);
        videoBox.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showControls(); }
        });

        playBtnBox = new FrameLayout(host);
        playBtnBox.setBackground(bg(Main.RED, 13));
        playIcon = new ImageView(host);
        playIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        playIcon.setColorFilter(Color.WHITE);
        Bitmap pb = asset("play_arrow");
        if (pb != null) playIcon.setImageBitmap(pb);
        int psz = (int) (14 * s);
        FrameLayout.LayoutParams pilp = new FrameLayout.LayoutParams(psz, psz);
        pilp.gravity = Gravity.CENTER;
        playBtnBox.addView(playIcon, pilp);
        playBtnBox.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { togglePlay(); } });
        int pbs = Math.max(1, (int) (26 * s));
        controls.addView(playBtnBox, new LinearLayout.LayoutParams(pbs, pbs));

        timeTv = rawText(host, "0:00", 10.5f, Color.WHITE, true);
        timeTv.setSingleLine(true);
        timeTv.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 17) timeTv.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        int tp = (int) (6 * s);
        timeTv.setPadding(tp, 0, tp, 0);
        controls.addView(timeTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        seekBar = new SeekBar(host);
        seekBar.setMax(1000);
        try {
            if (seekBar.getProgressDrawable() != null) seekBar.getProgressDrawable().setColorFilter(Main.RED, PorterDuff.Mode.SRC_IN);
            if (Build.VERSION.SDK_INT >= 16 && seekBar.getThumb() != null) seekBar.getThumb().setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN);
        } catch (Throwable ignored) { }
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser) return;
                long dur = curDurMs;
                if (dur <= 0 || timeTv == null) return;
                long target = dur * progress / 1000L;
                timeTv.setText(fmtTime(target) + " / " + fmtTime(dur));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { dragging = true; cancelControlsHide(); }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                dragging = false;
                long dur = curDurMs;
                if (player != null && dur > 0) {
                    try { player.seekTo(dur * sb.getProgress() / 1000L); } catch (Throwable ignored) { }
                }
                showControls();
            }
        });
        controls.addView(seekBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        loadingBox = new ProgressBar(host);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.gravity = Gravity.CENTER;
        loadingBox.setVisibility(View.GONE);
        videoBox.addView(loadingBox, llp);

        LinearLayout err = new LinearLayout(host);
        err.setOrientation(LinearLayout.VERTICAL);
        err.setGravity(Gravity.CENTER);
        errorTv = rawText(host, I18n.t("Could not play this video"), 12f, Color.WHITE, false);
        errorTv.setGravity(Gravity.CENTER);
        errorTv.setSingleLine(false);
        err.addView(errorTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView retry = text(host, "Try again", 11.5f, Color.WHITE, true);
        retry.setGravity(Gravity.CENTER);
        retry.setSingleLine(true);
        retry.setBackground(bg(Main.RED, 9));
        int rp = (int) (6 * s);
        retry.setPadding((int) (12 * s), rp, (int) (12 * s), rp);
        retry.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { retryPlay(); } });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = (int) (7 * s);
        err.addView(retry, rlp);
        errorBox = err;
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.gravity = Gravity.CENTER;
        err.setVisibility(View.GONE);
        videoBox.addView(err, elp);

        ScrollView sc = new ScrollView(host);
        infoScroll = sc;
        sc.setVisibility(View.GONE);
        sc.setFillViewport(true);
        sc.setVerticalScrollBarEnabled(false);
        stage.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        infoBox = new LinearLayout(host);
        infoBox.setOrientation(LinearLayout.VERTICAL);
        int ip = (int) (5 * s);
        infoBox.setPadding(ip, ip, ip, 0);
        sc.addView(infoBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        titleTv = crawText(host, "", 14.5f, Main.TEXT, true);
        titleTv.setSingleLine(false);
        titleTv.setMaxLines(2);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        titleTv.setLineSpacing(1 * s, 1f);
        infoBox.addView(titleTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        subTv = crawText(host, "", 12f, Main.MUTED, false);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        subTv.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = (int) (1 * s);
        infoBox.addView(subTv, slp);

        relatedLabel = ctext(host, "Up next", 13f, Main.SOFT, true);
        relatedLabel.setSingleLine(true);
        relatedLabel.setGravity((ar ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rllp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rllp.topMargin = (int) (7 * s);
        rllp.bottomMargin = (int) (4 * s);
        relatedLabel.setVisibility(View.GONE);
        infoBox.addView(relatedLabel, rllp);

        relatedRows = new LinearLayout(host);
        relatedRows.setOrientation(LinearLayout.VERTICAL);
        infoBox.addView(relatedRows, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void refreshHome() {
        if (homeBox == null) return;
        Context c = getContext();
        if (c == null) return;
        homeBox.removeAllViews();
        liveRows.clear();
        liveHdr = null;
        if (isNative() && current != null && resumeAtMs > 0) {
            homeBox.addView(resultRow(c, currentVid(), false));
        }
        TextView hint = ctext(c, "Search YouTube or paste a link", 14f, Main.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        hint.setSingleLine(false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = (int) (10 * s);
        hlp.leftMargin = hlp.rightMargin = (int) (12 * s);
        homeBox.addView(hint, hlp);
        if (isNative()) addLiveChannels(c);
        removeCallbacks(dynRun);
        post(dynRun);
    }

    private void addLiveChannels(Context c) {
        liveHdr = addLiveChannels(c, homeBox, liveRows);
    }

    private TextView addLiveChannels(Context c, LinearLayout box, ArrayList<LinearLayout> rows) {
        boolean ar = isAr();
        TextView hdr = text(c, "Kuwait TV channels", 15f, Main.SOFT, true);
        hdr.setSingleLine(true);
        hdr.setGravity((ar ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = (int) (10 * s);
        hp.bottomMargin = (int) (4 * s);
        box.addView(hdr, hp);
        LinearLayout row = null;
        String hiddenList = prefs != null ? prefs.getString("tv_hidden", "") : "";
        int col = 0;
        for (int i = 0; i < LIVE_CHANNELS.length; i++) {
            final String name = LIVE_CHANNELS[i][0];
            final String url = LIVE_CHANNELS[i][1];
            if (hiddenList != null && hiddenList.length() > 0) {
                boolean hid = false;
                for (String hp0 : hiddenList.split(",")) if (hp0.equals(name)) { hid = true; break; }
                if (hid) continue;
            }
            if (col % 2 == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                if (Build.VERSION.SDK_INT >= 17) row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = (int) (4 * s);
                box.addView(row, rlp);
                rows.add(row);
            }
            TextView b = text(c, name, 11.5f, Main.TEXT, true);
            b.setGravity(Gravity.CENTER);
            b.setMaxLines(1);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setBackground(bg(Main.INNER, 10));
            int bp = (int) (7 * s);
            b.setPadding((int) (4 * s), bp, (int) (4 * s), bp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { playLive(name, url, true); }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (col % 2 == 1) {
                if (Build.VERSION.SDK_INT >= 17) blp.setMarginStart((int) (4 * s)); else blp.leftMargin = (int) (4 * s);
            }
            row.addView(b, blp);
            col++;
        }
        if (col == 0) {
            TextView none = text(c, "No channels shown — choose them in Settings", 12f, Main.MUTED, false);
            none.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nlp0 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp0.topMargin = (int) (8 * s);
            nlp0.bottomMargin = (int) (8 * s);
            box.addView(none, nlp0);
        }
        return hdr;
    }

    /** 1.0.41: rejilla de canales de Kuwait TV dentro de la propia ventana (botón «قنوات الكويت»). */
    private ScrollView buildTvGridScroll(Activity host) {
        ScrollView sc = new ScrollView(host);
        sc.setFillViewport(true);
        sc.setVerticalScrollBarEnabled(false);
        sc.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) { removeCallbacks(dynRun); post(dynRun); }
            }
        });
        tvBox = new LinearLayout(host);
        tvBox.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (6 * s);
        tvBox.setPadding(p, p, p, p);
        sc.addView(tvBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    private void refreshTv() {
        if (tvBox == null || destroyed) return;
        Context c = getContext();
        if (c == null) return;
        tvBox.removeAllViews();
        tvRows.clear();
        tvHdr = addLiveChannels(c, tvBox, tvRows);
        removeCallbacks(dynRun);
        post(dynRun);
    }

    /** 1.0.41: el botón alterna entre canales y reproductor; en motor web/app usa un overlay propio sobre la página. */
    private void showTvChannels() {
        if (destroyed) return;
        if (!isNative()) {
            if (tvOverlayOn) {
                if (viewMode == 2) { pauseAndLeavePlayerSilently(); showView(3); }
                else closeTvOverlay();
                return;
            }
            openTvOverlay();
            return;
        }
        if (viewMode == 2) pauseAndLeavePlayerSilently();
        refreshTv();
        showView(3);
    }

    private void openTvOverlay() {
        if (tvOverlay == null) {
            Context c = getContext();
            if (!(c instanceof Activity)) return;
            Activity act = (Activity) c;
            FrameLayout ov = new FrameLayout(act);
            GradientDrawable ob = new GradientDrawable();
            ob.setColor(Main.CARD);
            ov.setBackground(ob);
            ov.setClickable(true);
            tvScroll = buildTvGridScroll(act);
            ov.addView(tvScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            buildPlayerView(act, isAr());
            playerView.setVisibility(View.GONE);
            ov.addView(playerView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            column.addView(ov, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            tvOverlay = ov;
        }
        tvOverlayOn = true;
        webWasPlaying = web != null && webPlaying;
        if (web != null) {
            captureNow();
            webCallScript(false);
        }
        updateColumnOverlay();
        refreshTv();
        showView(3);
    }

    private void closeTvOverlay() {
        if (!tvOverlayOn) return;
        tvOverlayOn = false;
        if (player != null) {
            try { player.setPlayWhenReady(false); } catch (Throwable ignored) { }
        }
        updateColumnOverlay();
        viewMode = 0;
        if (web != null && webWasPlaying) webCallScript(true);
        webWasPlaying = false;
        updatePlayIcon();
        notifyWebChanged();
    }

    private void updateColumnOverlay() {
        if (tvOverlay == null || column == null) return;
        for (int i = 0; i < column.getChildCount(); i++) {
            View ch = column.getChildAt(i);
            if (ch == header) continue;
            if (ch == tvOverlay) ch.setVisibility(tvOverlayOn ? View.VISIBLE : View.GONE);
            else ch.setVisibility(tvOverlayOn ? View.GONE : View.VISIBLE);
        }
    }

    /** 1.0.38: recalcula la escala del contenido según el tamaño real de la ventana (en cualquier tema) y reajusta las listas. */
    private void applyDyn() {
        if (destroyed || isApp()) return;
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float d = (float) Math.sqrt((w / s) * (h / s) / (DYN_REF_W * DYN_REF_H));
        if (d < 0.85f) d = 0.85f; else if (d > 1.75f) d = 1.75f;
        boolean changed = false;
        if (Math.abs(d - dyn) > 0.02f) {
            dyn = d;
            changed = true;
            for (int i = dynTvs.size() - 1; i >= 0; i--) {
                DynTv dt = dynTvs.get(i);
                TextView v = dt.ref.get();
                if (v == null || v.getParent() == null) { dynTvs.remove(i); continue; }
                v.setTextSize(TypedValue.COMPLEX_UNIT_PX, dt.base * s * Main.FONT * dyn);
            }
        }
        sizeGrid(homeBox, homeScroll, liveRows, liveHdr);
        sizeGrid(tvBox, tvScroll, tvRows, tvHdr);
        if (changed) { removeCallbacks(dynRun); post(dynRun); }
    }

    /** 1.0.38: las filas de canales llenan el alto libre de la ventana y la letra se ajusta al tamaño de cada celda. */
    private void sizeGrid(LinearLayout box, ScrollView scroll, ArrayList<LinearLayout> rowsList, TextView hdr) {
        if (box == null || scroll == null || rowsList == null || rowsList.isEmpty()) return;
        int scrollH = scroll.getHeight();
        int boxW = box.getWidth();
        if (scrollH <= 0 || boxW <= 0) return;
        int overhead = box.getPaddingTop() + box.getPaddingBottom();
        for (int i = 0; i < box.getChildCount(); i++) {
            View ch = box.getChildAt(i);
            if (rowsList.contains(ch)) continue;
            int mt = 0, mb = 0;
            ViewGroup.LayoutParams lp = ch.getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) {
                mt = ((LinearLayout.LayoutParams) lp).topMargin;
                mb = ((LinearLayout.LayoutParams) lp).bottomMargin;
            }
            overhead += ch.getHeight() + mt + mb;
        }
        int rows = rowsList.size();
        int gaps = 0;
        for (int i = 0; i < rows; i++) {
            ViewGroup.LayoutParams lp = rowsList.get(i).getLayoutParams();
            if (lp instanceof LinearLayout.LayoutParams) gaps += ((LinearLayout.LayoutParams) lp).bottomMargin;
        }
        float fnt = Math.max(1f, Main.FONT);
        int minRow = Math.round(31f * fnt * s);
        int maxRow = Math.round((14f + 52f * fnt) * s);
        int rowH = (scrollH - overhead - gaps) / rows;
        if (rowH < minRow) rowH = minRow;
        if (rowH > maxRow) rowH = maxRow;
        int padY = (int) (7 * s);
        int gapX = (int) (4 * s);
        int tileW = Math.max(1, (boxW - box.getPaddingLeft() - box.getPaddingRight() - gapX) / 2);
        int lineH = (int) Math.floor((rowH - 2 * padY) / 1.3f);
        int minPx = Math.max(1, Math.round(12.5f * fnt * s));
        for (int i = 0; i < rows; i++) {
            LinearLayout row = rowsList.get(i);
            LinearLayout.LayoutParams rlp = (LinearLayout.LayoutParams) row.getLayoutParams();
            if (rlp.height != rowH) { rlp.height = rowH; row.setLayoutParams(rlp); }
            for (int j = 0; j < row.getChildCount(); j++) {
                View ch = row.getChildAt(j);
                if (!(ch instanceof TextView)) continue;
                TextView b = (TextView) ch;
                float wPx = tileW / Math.max(4f, 0.62f * b.getText().length());
                int maxPx = (int) Math.min(lineH, wPx);
                if (maxPx < minPx) maxPx = minPx;
                fitTileFont(b, minPx, maxPx);
            }
        }
        if (hdr != null) {
            float hpx = Math.max(14f * fnt, Math.min(26f * fnt, (lineH / s) * 0.66f));
            hdr.setTextSize(TypedValue.COMPLEX_UNIT_PX, hpx * s);
        }
    }

    private void fitTileFont(TextView b, int minPx, int maxPx) {
        Object t = b.getTag();
        if (t instanceof int[] && ((int[]) t)[0] == minPx && ((int[]) t)[1] == maxPx) return;
        b.setTag(new int[]{minPx, maxPx});
        if (Build.VERSION.SDK_INT >= 26 && maxPx > minPx) {
            try { b.setAutoSizeTextTypeUniformWithConfiguration(minPx, maxPx, 1, TypedValue.COMPLEX_UNIT_PX); return; }
            catch (Throwable ignored) { }
        }
        b.setTextSize(TypedValue.COMPLEX_UNIT_PX, maxPx);
    }

    private View resultRow(Context host, final Vid v, final boolean related) {
        if (host == null || v == null) return new View(getContext());
        boolean ar = isAr();
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(bg(Main.INNER, 10));
        int p = (int) (5 * s);
        row.setPadding(p, p, p, p);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = (int) (5 * s);
        row.setLayoutParams(rlp);

        FrameLayout th = new FrameLayout(host);
        th.setBackground(bg(0xFF000000, 8));
        int tw = Math.max(1, Math.round(78 * s)), thh = Math.max(1, Math.round(44 * s));
        ImageView iv = new ImageView(host);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        th.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loadThumb(iv, v);
        row.addView(th, new LinearLayout.LayoutParams(tw, thh));

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        int gap = (int) (8 * s);
        col.setPadding(ar ? 0 : gap, 0, ar ? gap : 0, 0);
        boolean cur = isNative() && current != null && current.id.equals(v.id);
        TextView t = crawText(host, v.title.length() > 0 ? v.title : v.id, 13.5f, cur ? Main.RED : Main.TEXT, true);
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        t.setLineSpacing(1 * s, 1f);
        col.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        String sub = v.uploader == null ? "" : v.uploader;
        if (v.durSec > 0) sub = sub.length() > 0 ? sub + " · " + fmtTime(v.durSec * 1000L) : fmtTime(v.durSec * 1000L);
        TextView s2 = crawText(host, sub, 11.5f, Main.MUTED, false);
        s2.setSingleLine(true);
        s2.setEllipsize(TextUtils.TruncateAt.END);
        s2.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = (int) (2 * s);
        col.addView(s2, slp);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) { onRowClick(v, related); }
        });
        return row;
    }

    private void onRowClick(Vid v, boolean related) {
        if (v == null) return;
        if (!isNative()) return;
        long start = 0L;
        if (!related && current != null && current.id.equals(v.id) && resumeAtMs > 0) start = resumeAtMs;
        carListIdx = -1;
        if (!related) {
            for (int i = 0; i < listItems.size(); i++) {
                if (listItems.get(i).id.equals(v.id)) { carListIdx = i; break; }
            }
        }
        playVid(v, start, true, true);
    }

    private void loadThumb(final ImageView iv, final Vid v) {
        if (iv == null || v == null) return;
        Bitmap b = thumbCache.get(v.id);
        if (b != null) {
            iv.setImageBitmap(b);
            return;
        }
        iv.setTag(v.id);
        if (thumbExec == null) return;
        try {
            thumbExec.execute(new Runnable() {
                @Override public void run() {
                    Bitmap bm = null;
                    HttpURLConnection conn = null;
                    try {
                        conn = (HttpURLConnection) new URL(v.thumbUrl).openConnection();
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(12000);
                        conn.setInstanceFollowRedirects(true);
                        InputStream in = conn.getInputStream();
                        bm = BitmapFactory.decodeStream(in);
                        try { in.close(); } catch (Throwable ignored) { }
                    } catch (Throwable ignored) {
                    } finally {
                        try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
                    }
                    if (bm == null) return;
                    thumbCache.put(v.id, bm);
                    final Bitmap fb = bm;
                    if (mainHandler != null) mainHandler.post(new Runnable() {
                        @Override public void run() {
                            if (destroyed) return;
                            Object tag = iv.getTag();
                            if (tag instanceof String && tag.equals(v.id)) iv.setImageBitmap(fb);
                        }
                    });
                }
            });
        } catch (Throwable ignored) { }
    }

    private void fillRelatedRows() {
        if (relatedRows == null) return;
        Context c = getContext();
        if (c == null) return;
        relatedRows.removeAllViews();
        if (relatedItems.isEmpty()) {
            if (relatedLabel != null) relatedLabel.setVisibility(View.GONE);
            return;
        }
        if (relatedLabel != null) relatedLabel.setVisibility(View.VISIBLE);
        int max = Math.min(relatedItems.size(), 25);
        for (int i = 0; i < max; i++) relatedRows.addView(resultRow(c, relatedItems.get(i), true));
    }

    private Vid currentVid() {
        if (current == null) return null;
        String t = titleTv != null ? String.valueOf(titleTv.getText()) : current.title;
        String u = subTv != null ? String.valueOf(subTv.getText()) : current.uploader;
        return new Vid(current.id, t != null && t.length() > 0 ? t : current.title, u == null ? "" : u, current.durSec);
    }

    private void showView(int mode) {
        viewMode = mode;
        if (homeScroll != null) homeScroll.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
        if (listView != null) listView.setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
        if (playerView != null) playerView.setVisibility(mode == 2 ? View.VISIBLE : View.GONE);
        if (tvScroll != null) tvScroll.setVisibility(mode == 3 ? View.VISIBLE : View.GONE);
        if (mode == 2) startTicker();
        if (mode != 2 && controlsBar != null) { cancelControlsHide(); controlsBar.setVisibility(View.VISIBLE); }
        if (userFull && isNative()) applyUserFull();
    }

    private void pauseAndLeavePlayerSilently() {
        if (player != null && current != null) {
            try {
                long p = player.getCurrentPosition();
                if (p > 0) resumeAtMs = p;
                pausedId = current.id;
                player.setPlayWhenReady(false);
            } catch (Throwable ignored) { }
        } else if (player != null && isLive) {
            try { player.setPlayWhenReady(false); } catch (Throwable ignored) { }
        }
        savePos(true);
        stopTicker();
        updatePlayIcon();
        notifyWebChanged();
    }

    private void leavePlayer() {
        boolean toTv = playerFromTv;
        playerFromTv = false;
        pauseAndLeavePlayerSilently();
        if (toTv && isNative()) {
            refreshTv();
            showView(3);
            return;
        }
        if (!listItems.isEmpty()) showView(1);
        else {
            refreshHome();
            showView(0);
        }
    }

    private void startTicker() {
        if (mainHandler == null || destroyed || !isNative()) return;
        mainHandler.removeCallbacks(ticker);
        mainHandler.postDelayed(ticker, 500);
    }

    private void stopTicker() {
        if (mainHandler != null) mainHandler.removeCallbacks(ticker);
    }

    private void updateProgress() {
        if (seekBar == null || timeTv == null) return;
        if (isLive) {
            String lt = I18n.t("Live");
            if (!lt.equals(String.valueOf(timeTv.getText()))) timeTv.setText(lt);
            return;
        }
        long pos = 0, dur = curDurMs;
        if (player != null) {
            try {
                pos = Math.max(0, player.getCurrentPosition());
                long d = player.getDuration();
                if (d > 0) dur = d;
            } catch (Throwable ignored) { }
        }
        if (dur > 0) {
            if (!dragging) {
                int pr = (int) Math.max(0, Math.min(1000, pos * 1000L / dur));
                if (seekBar.getProgress() != pr) seekBar.setProgress(pr);
            }
            timeTv.setText(fmtTime(pos) + " / " + fmtTime(dur));
        } else {
            timeTv.setText(fmtTime(pos));
        }
    }

    private void updatePlayIcon() {
        if (playIcon == null) return;
        boolean playing = false;
        if (player != null) {
            try {
                int st = player.getPlaybackState();
                playing = player.getPlayWhenReady() && st != Player.STATE_ENDED && st != Player.STATE_IDLE;
            } catch (Throwable ignored) { }
        }
        if (controlsBar != null) {
            if (immersiveFull() && playing) {
                cancelControlsHide();
                if (isNativePlaying() && !dragging && !destroyed && mainHandler != null)
                    mainHandler.postDelayed(hideControlsRun, CONTROLS_HIDE_MS);
            } else {
                showControls();
            }
        }
        Bitmap b = asset(playing ? "pause" : "play_arrow");
        if (b != null) playIcon.setImageBitmap(b);
        if (playBtnBox != null) {
            try { playBtnBox.setContentDescription(I18n.t(playing ? "Pause" : "Play")); } catch (Throwable ignored) { }
        }
    }

    private void togglePlay() {
        if (callHeld || (current == null && !isLive)) return;
        callResumeGen++;
        if (player == null) {
            retryPlay();
            return;
        }
        try {
            int st = player.getPlaybackState();
            if (st == Player.STATE_ENDED) {
                player.seekTo(0);
                player.setPlayWhenReady(true);
            } else if (player.getPlayWhenReady()) {
                player.setPlayWhenReady(false);
            } else {
                if (st == Player.STATE_IDLE) {
                    retryPlay();
                    return;
                }
                player.setPlayWhenReady(true);
            }
        } catch (Throwable ignored) { }
        updatePlayIcon();
        notifyWebChanged();
    }

    // ------------------------- 1.0.18: botones multimedia del coche -------------------------

    /** true si la ventana tiene algo que los botones del coche puedan controlar (video, en vivo o página web). */
    boolean carActive() {
        if (destroyed) return false;
        if (isNative()) return current != null || isLive;
        if (tvOverlayOn) return current != null || isLive;
        return !isApp() && web != null;
    }

    /** Botones del coche: siguiente/anterior recorren resultados, historial o relacionados; play-pausa alterna. */
    void carMediaKey(int keyCode) {
        if (destroyed) return;
        boolean next = keyCode == KeyEvent.KEYCODE_MEDIA_NEXT || keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
        boolean prev = keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS || keyCode == KeyEvent.KEYCODE_MEDIA_REWIND;
        if (!isNative() && !tvOverlayOn) {
            if (!isApp()) carWebKey(next ? KeyEvent.KEYCODE_MEDIA_NEXT : prev ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            return;
        }
        if (next || prev) {
            if (isLive) return;
            if (next) carNext(); else carPrev();
            return;
        }
        if (viewMode != 2 && (current != null || isLive)) showView(2);
        togglePlay();
    }

    private void carNext() {
        if (current == null) {
            if (!listItems.isEmpty()) { carListIdx = 0; playVid(listItems.get(0), 0, true, true); }
            return;
        }
        if (carListIdx >= 0 && carListIdx + 1 < listItems.size() && carListIdx < listItems.size()
                && listItems.get(carListIdx).id.equals(current.id)) {
            carListIdx++;
            playVid(listItems.get(carListIdx), 0, true, true);
            return;
        }
        if (carHistPos + 1 < carHistory.size()) {
            carHistPos++;
            carHistSkip = true;
            playVid(carHistory.get(carHistPos), 0, true, true);
            return;
        }
        while (carRelIdx < relatedItems.size()) {
            Vid n = relatedItems.get(carRelIdx++);
            if (!n.id.equals(current.id)) { playVid(n, 0, true, true); return; }
        }
    }

    private void carPrev() {
        if (current == null) return;
        if (carListIdx >= 0 && carListIdx < listItems.size() && listItems.get(carListIdx).id.equals(current.id)) {
            if (carListIdx > 0) {
                carListIdx--;
                playVid(listItems.get(carListIdx), 0, true, true);
            } else restartCurrent();
            return;
        }
        if (carHistPos > 0) {
            carHistPos--;
            carHistSkip = true;
            playVid(carHistory.get(carHistPos), 0, true, true);
            return;
        }
        restartCurrent();
    }

    private void restartCurrent() {
        if (player == null) return;
        try {
            player.seekTo(0);
            player.setPlayWhenReady(true);
            updatePlayIcon();
        } catch (Throwable ignored) { }
    }

    /** Motor web de YouTube: play-pausa sobre el video y siguiente/anterior con los botones de la página. */
    private void carWebKey(int keyCode) {
        if (web == null) return;
        String js;
        if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
            js = "(function(){try{var b=document.querySelector('.next-button');if(b){b.click();return;}" +
                "var as=document.querySelectorAll('ytm-item-section-renderer a[href*=\"/watch?v=\"]');" +
                "if(!as.length)as=document.querySelectorAll('a[href*=\"/watch?v=\"]');" +
                "var here=location.href;for(var i=0;i<as.length;i++){var a=as[i];var h=a.getAttribute('href')||'';" +
                "var m=h.match(/v=([A-Za-z0-9_-]{6,})/);if(!m||here.indexOf(m[1])>=0)continue;" +
                "if(a.getClientRects().length===0)continue;" +
                "var t=(a.innerText||a.textContent||'').replace(/\\s+/g,' ').trim();if(!t)continue;" +
                "a.click();return;}}catch(e){}})()";
        } else if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
            js = "(function(){try{var b=document.querySelector('.previous-button');if(b){b.click();return;}" +
                "if(history.length>1)history.back();}catch(e){}})()";
        } else {
            js = "(function(){try{var v=document.querySelector('video');if(!v)return;if(v.paused){var p=v.play();if(p&&p.catch)p.catch(function(){});}else v.pause();}catch(e){}})()";
        }
        try {
            if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(js, null);
            else web.loadUrl("javascript:" + js);
        } catch (Throwable ignored) { }
    }

    private void playLive(final String name, final String url, final boolean autoPlay) {
        if (url == null || destroyed) return;
        if (!isNative() && !tvOverlayOn) return;
        ++opGen;
        playerFromTv = isNative() && viewMode == 3;
        current = null;
        carListIdx = -1;
        isLive = true;
        liveName = name;
        liveUrl = url;
        resumeAtMs = 0;
        pausedId = null;
        if (titleTv != null) titleTv.setText(I18n.t(name));
        if (subTv != null) subTv.setText(I18n.t("Live"));
        relatedItems.clear();
        if (relatedRows != null) relatedRows.removeAllViews();
        if (relatedLabel != null) relatedLabel.setVisibility(View.GONE);
        if (errorBox != null) errorBox.setVisibility(View.GONE);
        if (loadingBox != null) loadingBox.setVisibility(View.VISIBLE);
        if (seekBar != null) seekBar.setVisibility(View.GONE);
        if (timeTv != null) timeTv.setText(I18n.t("Live"));
        curDurMs = 0;
        resetVideoFit();
        try { prefs.edit().putString("yt_live_name", name).putString("yt_live_url", url).apply(); } catch (Throwable ignored) { }
        showView(2);
        updatePlayIcon();
        notifyWebChanged();
        Context c = getContext();
        if (c == null || !ensurePlayer(c)) {
            showPlayError();
            return;
        }
        try {
            DefaultHttpDataSource.Factory dsf = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(20000)
                .setUserAgent(UA);
            MediaSource src = new HlsMediaSource.Factory(dsf).createMediaSource(MediaItem.fromUri(url));
            if (surface != null) player.setVideoSurfaceView(surface);
            player.setMediaSource(src);
            player.prepare();
            callResumeGen++;
            if (autoPlay && Main.callAudioOn) { callHeld = true; player.setPlayWhenReady(false); }
            else { callHeld = false; player.setPlayWhenReady(autoPlay); }
            updatePlayIcon();
            if (viewMode == 2) startTicker();
        } catch (Throwable t) {
            showPlayError();
        }
    }

    private void retryPlay() {
        if (!isNative() && player == null && !isLive) return;
        if (isLive) { playLive(liveName, liveUrl, true); return; }
        Vid v = currentVid();
        if (v == null) return;
        long pos = 0;
        if (player != null) {
            try { pos = Math.max(0, player.getCurrentPosition()); } catch (Throwable ignored) { }
        }
        if (pos <= 0 && resumeAtMs > 0) pos = resumeAtMs;
        playVid(v, pos, true, false);
    }

    private void showPlayError() {
        if (loadingBox != null) loadingBox.setVisibility(View.GONE);
        if (errorTv != null) errorTv.setText(I18n.t(isLive ? "Could not play this channel" : "Could not play this video"));
        if (errorBox != null) errorBox.setVisibility(View.VISIBLE);
        updatePlayIcon();
        notifyWebChanged();
    }

    private void onPlayFailed(int gen) {
        if (destroyed || gen != opGen) return;
        showPlayError();
    }

    private void savePos(boolean force) {
        if (!isNative() || current == null) return;
        long now = System.currentTimeMillis();
        if (!force && now - lastSaveMs < 900) return;
        lastSaveMs = now;
        long pos = Math.max(0, resumeAtMs), dur = curDurMs;
        boolean playing = false;
        if (viewMode == 2 && player != null && !dragging) {
            try {
                pos = Math.max(0, player.getCurrentPosition());
                long d = player.getDuration();
                if (d > 0) dur = d;
                int st = player.getPlaybackState();
                playing = player.getPlayWhenReady() && st != Player.STATE_ENDED && st != Player.STATE_IDLE && pos > 0;
            } catch (Throwable ignored) { }
        }
        if (dur > 0 && pos >= dur - 2000) pos = 0;
        try {
            String url = "https://www.youtube.com/watch?v=" + current.id;
            prefs.edit().putString(K_POS_URL, url).putLong(K_POS_MS, pos)
                .putLong("yt_pos_dur_ms", dur).putBoolean(K_POS_PLAY, playing && pos > 0).apply();
        } catch (Throwable ignored) { }
    }

    private void doSearch(final String q) {
        if (q == null || ioExec == null) return;
        lastQuery = q;
        carListIdx = -1;
        if (viewMode == 2) {
            pauseAndLeavePlayerSilently();
            refreshHome();
        }
        final int gen = ++opGen;
        if (listItems != null) listItems.clear();
        if (listRows != null) listRows.removeAllViews();
        if (listHeader != null) listHeader.setText(I18n.t("Searching…"));
        showView(1);
        ioExec.execute(new Runnable() {
            @Override public void run() {
                try {
                    initExtractor();
                    SearchInfo si = SearchInfo.getInfo(ServiceList.YouTube, ServiceList.YouTube.getSearchQHFactory().fromQuery(q));
                    final ArrayList<Vid> out = new ArrayList<Vid>();
                    List<InfoItem> items = si.getRelatedItems();
                    if (items != null) {
                        for (int i = 0; i < items.size(); i++) {
                            InfoItem it = items.get(i);
                            if (it instanceof StreamInfoItem) {
                                Vid v = toVid((StreamInfoItem) it);
                                if (v != null) out.add(v);
                            }
                        }
                    }
                    if (mainHandler != null) mainHandler.post(new Runnable() {
                        @Override public void run() { onSearchDone(gen, out, null); }
                    });
                } catch (final Throwable t) {
                    android.util.Log.w("KSYT", "search failed", t);
                    if (mainHandler != null) mainHandler.post(new Runnable() {
                        @Override public void run() { onSearchDone(gen, null, t); }
                    });
                }
            }
        });
    }

    private void onSearchDone(int gen, ArrayList<Vid> out, Throwable err) {
        if (destroyed || gen != opGen || !isNative()) return;
        if (viewMode == 2) return;
        Context c = getContext();
        if (c == null) return;
        if (listRows != null) listRows.removeAllViews();
        listItems.clear();
        if (err != null) {
            if (listHeader != null) listHeader.setText(I18n.t("Could not load search results"));
            TextView retry = text(c, "Try again", 11.5f, Color.WHITE, true);
            retry.setGravity(Gravity.CENTER);
            retry.setSingleLine(true);
            retry.setBackground(bg(Main.RED, 9));
            int rp = (int) (7 * s);
            retry.setPadding((int) (12 * s), rp, (int) (12 * s), rp);
            retry.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (lastQuery != null && lastQuery.length() > 0) doSearch(lastQuery);
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = (int) (4 * s);
            listRows.addView(retry, rlp);
            return;
        }
        if (out == null || out.isEmpty()) {
            if (listHeader != null) listHeader.setText(I18n.t("No results found"));
            return;
        }
        listItems.addAll(out);
        if (listHeader != null) listHeader.setText(I18n.t("Results"));
        for (int i = 0; i < out.size(); i++) listRows.addView(resultRow(c, out.get(i), false));
        showView(1);
    }

    private void playVid(final Vid v, final long startMs, final boolean autoPlay, boolean userTap) {
        if (!isNative() || v == null || ioExec == null) return;
        final int gen = ++opGen;
        isLive = false;
        playerFromTv = false;
        liveName = null;
        liveUrl = null;
        try { prefs.edit().remove("yt_live_url").remove("yt_live_name").apply(); } catch (Throwable ignored) { }
        if (seekBar != null) seekBar.setVisibility(View.VISIBLE);
        boolean same = current != null && current.id.equals(v.id);
        if (carHistSkip) carHistSkip = false;
        else if (!same) {
            while (carHistory.size() > carHistPos + 1) carHistory.remove(carHistory.size() - 1);
            carHistory.add(v);
            if (carHistory.size() > 50) carHistory.remove(0);
            carHistPos = carHistory.size() - 1;
        }
        if (!same) carRelIdx = 0;
        current = v;
        resumeAtMs = 0;
        pausedId = null;
        if (titleTv != null) titleTv.setText(v.title.length() > 0 ? v.title : v.id);
        if (subTv != null) subTv.setText(v.uploader);
        relatedItems.clear();
        if (relatedRows != null) relatedRows.removeAllViews();
        if (relatedLabel != null) relatedLabel.setVisibility(View.GONE);
        if (loadingBox != null) loadingBox.setVisibility(View.VISIBLE);
        if (errorBox != null) errorBox.setVisibility(View.GONE);
        curDurMs = v.durSec > 0 ? v.durSec * 1000L : 0L;
        if (seekBar != null) {
            seekBar.setProgress(0);
            seekBar.setEnabled(curDurMs > 0);
            if (curDurMs > 0 && startMs > 0) {
                try { seekBar.setProgress((int) Math.max(0, Math.min(1000, startMs * 1000L / curDurMs))); } catch (Throwable ignored) { }
            }
        }
        if (timeTv != null) timeTv.setText(fmtTime(Math.max(0, startMs)));
        resetVideoFit();
        final String url = "https://www.youtube.com/watch?v=" + v.id;
        curUrl = url;
        try { prefs.edit().putString(K_URL, url).apply(); } catch (Throwable ignored) { }
        showView(2);
        updatePlayIcon();
        notifyWebChanged();
        ioExec.execute(new Runnable() {
            @Override public void run() {
                try {
                    initExtractor();
                    final StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, url);
                    final ArrayList<Vid> rel = new ArrayList<Vid>();
                    try {
                        List<InfoItem> ri = info.getRelatedItems();
                        if (ri != null) {
                            for (int i = 0; i < ri.size(); i++) {
                                InfoItem it = ri.get(i);
                                if (it instanceof StreamInfoItem) {
                                    Vid x = toVid((StreamInfoItem) it);
                                    if (x != null && !x.id.equals(v.id)) rel.add(x);
                                }
                            }
                        }
                    } catch (Throwable ignored) { }
                    if (mainHandler != null) mainHandler.post(new Runnable() {
                        @Override public void run() { onInfoReady(gen, info, v, startMs, autoPlay, rel); }
                    });
                } catch (final Throwable t) {
                    android.util.Log.w("KSYT", "play failed", t);
                    if (mainHandler != null) mainHandler.post(new Runnable() {
                        @Override public void run() { onPlayFailed(gen); }
                    });
                }
            }
        });
    }

    private void onInfoReady(int gen, StreamInfo info, Vid v, long startMs, boolean autoPlay, ArrayList<Vid> rel) {
        if (destroyed || gen != opGen || info == null || !isNative()) return;
        if (current == null || !current.id.equals(v.id)) return;
        try {
            String name = info.getName();
            if (name != null && name.length() > 0 && titleTv != null) titleTv.setText(name);
            String up = info.getUploaderName();
            if (up != null && up.length() > 0 && subTv != null) subTv.setText(up);
        } catch (Throwable ignored) { }
        try {
            long dur = info.getDuration();
            if (dur > 0) {
                curDurMs = dur * 1000L;
                if (seekBar != null) seekBar.setEnabled(true);
            }
        } catch (Throwable ignored) { }
        relatedItems.clear();
        if (rel != null) relatedItems.addAll(rel);
        Context c = getContext();
        if (c == null) return;
        MediaSource src;
        try { src = buildSource(info); } catch (Throwable t) { src = null; }
        if (src == null || !ensurePlayer(c)) {
            showPlayError();
            return;
        }
        try {
            if (errorBox != null) errorBox.setVisibility(View.GONE);
            if (loadingBox != null) loadingBox.setVisibility(View.VISIBLE);
            if (surface != null) player.setVideoSurfaceView(surface);
            long seek = Math.max(0, startMs);
            if (curDurMs > 0 && seek > curDurMs - 500) seek = Math.max(0, curDurMs - 500);
            player.setMediaSource(src, seek);
            player.prepare();
            callResumeGen++;
            if (autoPlay && Main.callAudioOn) { callHeld = true; player.setPlayWhenReady(false); }
            else { callHeld = false; player.setPlayWhenReady(autoPlay); }
            updatePlayIcon();
            updateProgress();
            if (viewMode == 2) startTicker();
            notifyWebChanged();
        } catch (Throwable t) {
            showPlayError();
        }
    }

    private boolean ensurePlayer(Context c) {
        if (player != null) return true;
        try {
            SimpleExoPlayer.Builder b = new SimpleExoPlayer.Builder(c);
            b.setAudioAttributes(AudioAttributes.DEFAULT, true);
            b.setHandleAudioBecomingNoisy(true);
            final SimpleExoPlayer p = b.build();
            player = p;
            p.addListener(new Player.Listener() {
                @Override public void onPlaybackStateChanged(int state) { YouTubePane.this.onPlayerStateChanged(state); }
                @Override public void onPlayerError(PlaybackException error) { YouTubePane.this.onPlayerFailure(); }
                @Override public void onIsPlayingChanged(boolean isPlaying) { YouTubePane.this.updatePlayIcon(); if (isPlaying) YouTubePane.this.showControls(); YouTubePane.this.notifyWebChanged(); }
                @Override public void onVideoSizeChanged(VideoSize videoSize) { YouTubePane.this.onVideoSize(videoSize); }
            });
            return true;
        } catch (Throwable t) {
            player = null;
            return false;
        }
    }

    private void onPlayerStateChanged(int state) {
        if (destroyed) return;
        if (loadingBox != null)
            loadingBox.setVisibility(state == Player.STATE_BUFFERING && (errorBox == null || errorBox.getVisibility() != View.VISIBLE) ? View.VISIBLE : View.GONE);
        if (state == Player.STATE_READY) {
            if (errorBox != null) errorBox.setVisibility(View.GONE);
            updateProgress();
        }
        updatePlayIcon();
        notifyWebChanged();
    }

    private void onPlayerFailure() {
        if (destroyed) return;
        showPlayError();
    }

    private void onVideoSize(VideoSize vs) {
        if (vs == null || aspect == null || vs.width <= 0 || vs.height <= 0) return;
        float pixel = vs.pixelWidthHeightRatio > 0f ? vs.pixelWidthHeightRatio : 1f;
        float r;
        if (vs.unappliedRotationDegrees == 90 || vs.unappliedRotationDegrees == 270)
            r = (float) vs.height / (vs.width * pixel);
        else
            r = (float) (vs.width * pixel) / vs.height;
        videoRatio = r;
        aspect.setRatio(r);
        if (stageLayout != null) stageLayout.setRatio(r);
    }

    private void resetVideoFit() {
        videoRatio = 16f / 9f;
        if (aspect != null) aspect.setRatio(videoRatio);
        if (stageLayout != null) stageLayout.setRatio(videoRatio);
    }

    private MediaSource buildSource(StreamInfo info) {
        DefaultHttpDataSource.Factory dsf = new DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(20000)
            .setUserAgent(UA);
        String hls = info.getHlsUrl();
        if (hls != null && hls.startsWith("http")) {
            return new HlsMediaSource.Factory(dsf).createMediaSource(MediaItem.fromUri(hls));
        }
        VideoStream mux = null;
        List<VideoStream> vs = info.getVideoStreams();
        if (vs != null) {
            for (int i = 0; i < vs.size(); i++) {
                VideoStream x = vs.get(i);
                if (x != null && x.isUrl() && x.getContent() != null && (mux == null || vScore(x) > vScore(mux))) mux = x;
            }
        }
        if (mux != null) {
            return new ProgressiveMediaSource.Factory(dsf).createMediaSource(MediaItem.fromUri(mux.getContent()));
        }
        VideoStream bestV = null;
        List<VideoStream> vo = info.getVideoOnlyStreams();
        if (vo != null) {
            for (int i = 0; i < vo.size(); i++) {
                VideoStream x = vo.get(i);
                if (x != null && x.isUrl() && x.getContent() != null && (bestV == null || vScore(x) > vScore(bestV))) bestV = x;
            }
        }
        AudioStream bestA = null;
        List<AudioStream> au = info.getAudioStreams();
        if (au != null) {
            for (int i = 0; i < au.size(); i++) {
                AudioStream x = au.get(i);
                if (x != null && x.isUrl() && x.getContent() != null && (bestA == null || aScore(x) > aScore(bestA))) bestA = x;
            }
        }
        if (bestV == null || bestA == null) return null;
        MediaSource vsrc = new ProgressiveMediaSource.Factory(dsf).createMediaSource(MediaItem.fromUri(bestV.getContent()));
        MediaSource asrc = new ProgressiveMediaSource.Factory(dsf).createMediaSource(MediaItem.fromUri(bestA.getContent()));
        return new MergingMediaSource(true, vsrc, asrc);
    }

    /** Prefers H.264 (works on every decoder, old head units included) capped at 720p. */
    private static int vScore(VideoStream s) {
        String c = s.getCodec() == null ? "" : s.getCodec().toLowerCase(Locale.US);
        int codec = c.startsWith("avc") ? 3 : (c.startsWith("vp9") || c.startsWith("vp09")) ? 2 : c.startsWith("av01") ? 1 : 0;
        int h = 0;
        try { h = s.getHeight(); } catch (Throwable ignored) { }
        if (h <= 0) h = heightOf(s.getResolution());
        int cap = (h > 0 && h <= 720) ? 1000 : (h == 0 ? 900 : 0);
        return codec * 10000 + cap + Math.min(h, 720);
    }

    private static int heightOf(String res) {
        if (res == null) return 0;
        try {
            int p = res.indexOf('p');
            if (p > 0) return Integer.parseInt(res.substring(0, p));
        } catch (Throwable ignored) { }
        return 0;
    }

    private static int aScore(AudioStream s) {
        String c = s.getCodec() == null ? "" : s.getCodec().toLowerCase(Locale.US);
        int codec = c.startsWith("mp4a") ? 1 : 0;
        int br = 0;
        try { br = Math.max(s.getAverageBitrate(), s.getBitrate()); } catch (Throwable ignored) { }
        return codec * 1000000 + Math.max(0, br);
    }

    private static String fmtTime(long ms) {
        if (ms < 0) ms = 0;
        long sec = ms / 1000L;
        long h = sec / 3600L, m = (sec % 3600L) / 60L, s = sec % 60L;
        if (h > 0) return h + ":" + (m < 10 ? "0" : "") + m + ":" + (s < 10 ? "0" : "") + s;
        return m + ":" + (s < 10 ? "0" : "") + s;
    }

    // ------------------------- YouTube app engine (installed ReVanced / YouTube) -------------------------

    private String ytAppPkg() {
        if (ytAppPkgCache != null) return ytAppPkgCache.length() == 0 ? null : ytAppPkgCache;
        Context c = getContext();
        String found = "";
        if (c != null) {
            PackageManager pm = c.getPackageManager();
            for (String p : new String[]{"app.revanced.android.youtube", "app.rvx.android.youtube", "com.google.android.youtube"}) {
                try {
                    pm.getPackageInfo(p, 0);
                    if (pm.getLaunchIntentForPackage(p) != null) { found = p; break; }
                } catch (Throwable ignored) { }
            }
        }
        ytAppPkgCache = found;
        return found.length() == 0 ? null : found;
    }

    private String ttAppPkg() {
        Context c = getContext();
        if (c == null) return null;
        PackageManager pm = c.getPackageManager();
        for (String p : new String[]{"com.zhiliaoapp.musically.go", "com.ss.android.ugc.tiktok.lite"}) {
            try {
                pm.getPackageInfo(p, 0);
                if (pm.getLaunchIntentForPackage(p) != null) return p;
            } catch (Throwable ignored) { }
        }
        return null;
    }

    private String appPkg() {
        return tiktok ? ttAppPkg() : ytAppPkg();
    }

    private String ytAppLabel(String pkg) {
        Context c = getContext();
        if (c == null || pkg == null) return tiktok ? "TikTok Lite" : "YouTube";
        try {
            PackageManager pm = c.getPackageManager();
            CharSequence cs = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            if (cs != null && cs.length() > 0) return cs.toString();
        } catch (Throwable ignored) { }
        return tiktok ? "TikTok Lite" : "YouTube";
    }

    private void initAppBody(Activity host) {
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER);
        int p = (int) (14 * s);
        body.setPadding(p, p, p, p);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final String pkg = appPkg();
        if (pkg != null) {
            try {
                Drawable ic = host.getPackageManager().getApplicationIcon(pkg);
                ImageView iv = new ImageView(host);
                iv.setImageDrawable(ic);
                int isz = (int) (46 * s);
                body.addView(iv, new LinearLayout.LayoutParams(isz, isz));
            } catch (Throwable ignored) { }
        }
        final String label = pkg != null ? ytAppLabel(pkg) : I18n.t(tiktok ? "TikTok Lite" : "YouTube app");
        TextView title = rawText(host, pkg != null ? label : I18n.t(tiktok ? "TikTok Lite is not installed" : "YouTube app is not installed"), 16f, Main.TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = (int) (10 * s);
        body.addView(title, tlp);

        TextView sub = rawText(host, pkg != null
                ? I18n.t("Search or paste a video link above; it opens in the app")
                : I18n.t(tiktok
                    ? "Install TikTok Lite on this device, then choose it here"
                    : "Install ReVanced or YouTube on this device, then choose it here"), 11.5f, Main.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        sub.setMaxLines(3);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = (int) (5 * s);
        body.addView(sub, slp);

        if (pkg != null) {
            TextView open = rawText(host, I18n.t("Open {}").replace("{}", label), 13f, Color.WHITE, true);
            open.setGravity(Gravity.CENTER);
            open.setSingleLine(true);
            open.setEllipsize(TextUtils.TruncateAt.END);
            open.setBackground(bg(Main.RED, 11));
            int bp = (int) (10 * s);
            open.setPadding((int) (22 * s), bp, (int) (22 * s), bp);
            open.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { openInApp(null); }
            });
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.topMargin = (int) (12 * s);
            body.addView(open, olp);
        }

        appStatusTv = rawText(host, "", 10.5f, Main.MUTED, false);
        appStatusTv.setSingleLine(true);
        appStatusTv.setEllipsize(TextUtils.TruncateAt.END);
        appStatusTv.setGravity(Gravity.CENTER);
        appStatusTv.setVisibility(View.GONE);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = (int) (8 * s);
        body.addView(appStatusTv, stlp);
    }

    /** True when the device supports Android's own freeform (floating) windows, so the app opens in its own window over the home screen. */
    private static boolean hasFreeform(Context c) {
        if (Build.VERSION.SDK_INT < 24 || c == null) return false;
        try { return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT); }
        catch (Throwable ignored) { return false; }
    }

    /** Abre la app instalada (YouTube/ReVanced o TikTok Lite) con un enlace, o en su pantalla principal si url es null. */
    private void openInApp(String url) {
        Context c = getContext();
        if (c == null) return;
        String pkg = appPkg();
        if (pkg == null) {
            try { android.widget.Toast.makeText(c, I18n.t(tiktok ? "TikTok Lite is not installed" : "YouTube app is not installed"), android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable ignored) { }
            return;
        }
        if (url != null && url.length() > 0 && lastAppQuery != null && appStatusTv != null) {
            appStatusTv.setText(lastAppQuery);
            appStatusTv.setVisibility(View.VISIBLE);
        }
        boolean launched = false;
        try {
            Intent i = url != null && url.length() > 0
                    ? new Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pkg)
                    : c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (hasFreeform(c)) {
                try {
                    int[] loc = new int[2];
                    getLocationOnScreen(loc);
                    int w = getWidth(), h = getHeight();
                    if (w > 0 && h > 0 && loc[0] >= 0 && loc[1] >= 0) {
                        ActivityOptions o = ActivityOptions.makeBasic();
                        o.setLaunchBounds(new Rect(loc[0], loc[1], loc[0] + w, loc[1] + h));
                        c.startActivity(i, o.toBundle());
                        launched = true;
                    }
                } catch (Throwable ignored) { }
            }
            if (!launched) c.startActivity(i);
            return;
        } catch (Throwable e) {
            launched = false;
        }
        if (!launched && url != null && url.length() > 0) {
            try {
                Intent home = c.getPackageManager().getLaunchIntentForPackage(pkg);
                if (home != null) {
                    home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(home);
                    return;
                }
            } catch (Throwable ignored) { }
            try { android.widget.Toast.makeText(c, I18n.t(tiktok ? "Could not open TikTok Lite" : "Could not open YouTube app"), android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable ignored) { }
        }
    }

    // ------------------------- search bar actions -------------------------

    private void go() {
        String q = input != null && input.getText() != null ? input.getText().toString().trim() : "";
        if (tvOverlayOn) closeTvOverlay();
        if (isApp()) {
            if (q.length() == 0) { openInApp(null); return; }
            String url = null;
            if (tiktok) {
                if (q.matches("(?i)^https?://\\S+$")) url = q;
                else {
                    try { url = "https://www.tiktok.com/search?q=" + URLEncoder.encode(q, "UTF-8"); }
                    catch (Throwable ignored) { }
                }
            } else {
                String vid = videoId(q);
                if (vid != null) url = "https://www.youtube.com/watch?v=" + vid;
                else if (q.matches("(?i)^https?://\\S+$")) url = q;
                else if (q.matches("^[A-Za-z0-9_-]{11}$")) url = "https://www.youtube.com/watch?v=" + q;
                else {
                    try { url = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8"); }
                    catch (Throwable ignored) { }
                }
            }
            if (url == null) return;
            lastAppQuery = q;
            openInApp(url);
            return;
        }
        if (!isNative()) {
            if (q.length() == 0) { load(homeUrl); return; }
            if (q.matches("(?i)^https?://\\S+$")) { load(q); return; }
            if (q.matches("^[A-Za-z0-9_-]{11}$")) { load("https://m.youtube.com/watch?v=" + q); return; }
            try { load("https://m.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8")); }
            catch (Throwable e) { load(homeUrl); }
            return;
        }
        if (q.length() == 0) {
            if (viewMode == 2) pauseAndLeavePlayerSilently();
            ++opGen;
            refreshHome();
            showView(0);
            return;
        }
        String vid = videoId(q);
        if (vid == null && q.matches("^[A-Za-z0-9_-]{11}$")) vid = q;
        if (vid != null) {
            carListIdx = -1;
            playVid(new Vid(vid, "", "", 0), 0, true, true);
            return;
        }
        doSearch(q);
    }

    private void back() {
        if (isNative()) {
            if (viewMode == 2) { leavePlayer(); return; }
            if (viewMode == 3) {
                ++opGen;
                refreshHome();
                showView(0);
                return;
            }
            if (viewMode == 1) {
                ++opGen;
                refreshHome();
                showView(0);
            }
            return;
        }
        if (tvOverlayOn) {
            if (viewMode == 2) { pauseAndLeavePlayerSilently(); showView(3); }
            else closeTvOverlay();
            return;
        }
        if (web == null) return;
        try {
            if (web.canGoBack()) web.goBack();
            else web.loadUrl(homeUrl);
        } catch (Throwable ignored) { }
    }

    private void reload() {
        if (isNative()) {
            if (viewMode == 2 && isLive) {
                playLive(liveName, liveUrl, true);
            } else if (viewMode == 2 && current != null) {
                long pos = 0;
                if (player != null) {
                    try { pos = Math.max(0, player.getCurrentPosition()); } catch (Throwable ignored) { }
                }
                playVid(currentVid(), pos, true, false);
            } else if (viewMode == 1 && lastQuery != null && lastQuery.length() > 0) {
                doSearch(lastQuery);
            }
            return;
        }
        if (tvOverlayOn) {
            if (viewMode == 2 && isLive) { playLive(liveName, liveUrl, true); return; }
            return;
        }
        if (web == null) return;
        try { web.reload(); } catch (Throwable ignored) { }
    }

    private void openExternal() {
        Context c = getContext();
        if (c == null) return;
        if (isApp()) { openInApp(null); return; }
        String url;
        if (isNative()) {
            if (current == null) return;
            url = "https://www.youtube.com/watch?v=" + current.id;
        } else {
            url = curUrl != null ? curUrl : homeUrl;
        }
        Uri u = Uri.parse(url);
        // Si el usuario tiene PipePipe/NewPipe (para videos/canales) o la app de YouTube, se abre ahí
        String low = url.toLowerCase(java.util.Locale.US);
        boolean videoUrl = low.contains("youtube.com/watch") || low.contains("youtu.be/")
                || low.contains("youtube.com/shorts/") || low.contains("youtube.com/@")
                || low.contains("youtube.com/channel/") || low.contains("youtube.com/c/");
        for (String pkg : new String[]{"InfinityLoop1309.NewPipeEnhanced", "org.schabi.newpipe", "com.google.android.youtube"}) {
            if (("InfinityLoop1309.NewPipeEnhanced".equals(pkg) || "org.schabi.newpipe".equals(pkg)) && !videoUrl) continue;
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

    // ------------------------- prayer bar -------------------------

    /** Oculta la barra dentro de la ventana (cuando esta fijada arriba en el inicio). */
    void setPrayerBarHidden(boolean hidden) {
        prayerStripHidden = hidden;
        syncPrayerBar();
    }

    private void syncPrayerBar() {
        if (prayerBar != null) prayerBar.setVisibility(userFull || prayerStripHidden ? View.GONE : View.VISIBLE);
    }

    void setPrayer(String times, String remain) {
        if (prayerBar != null) prayerBar.setPrayer(times, remain);
    }

    void setPrayerExtra(String iqama, String mosque) {
        if (prayerBar != null) prayerBar.setPrayerExtra(iqama, mosque);
    }

    void setPrayerRtl(boolean rtl) {
        if (prayerBar != null) prayerBar.setRtl(rtl);
    }

    // ------------------------- long press (cambiar ventana) -------------------------

    private View.OnLongClickListener windowLongPress;
    private boolean lpDown, lpFired;
    private float lpX, lpY;
    private final Runnable lpTask = new Runnable() {
        public void run() {
            if (!lpDown || windowLongPress == null) return;
            lpDown = false;
            lpFired = true;
            MotionEvent c = MotionEvent.obtain(android.os.SystemClock.uptimeMillis(), android.os.SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_CANCEL, lpX, lpY, 0);
            try { YouTubePane.super.dispatchTouchEvent(c); } catch (Throwable ignored) { }
            c.recycle();
            windowLongPress.onLongClick(YouTubePane.this);
        }
    };

    /** Pulsación larga sobre el contenido del video; la cabecera (buscador y controles) sigue siendo suya. */
    void setWindowLongPress(View.OnLongClickListener l) {
        windowLongPress = l;
        if (l == null) { removeCallbacks(lpTask); lpDown = false; lpFired = false; }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (windowLongPress == null || userFull) return super.dispatchTouchEvent(ev);
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            int hb = header != null && header.getVisibility() == View.VISIBLE ? column.getTop() + header.getBottom() : -1;
            lpDown = hb < 0 || ev.getY() > hb;
            lpFired = false;
            lpX = ev.getX(); lpY = ev.getY();
            removeCallbacks(lpTask);
            if (lpDown) postDelayed(lpTask, 650);
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (lpDown) {
                int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.abs(ev.getX() - lpX) > slop || Math.abs(ev.getY() - lpY) > slop) {
                    lpDown = false;
                    removeCallbacks(lpTask);
                }
            }
            if (lpFired) return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            boolean swallow = lpFired && action == MotionEvent.ACTION_UP;
            lpDown = false;
            lpFired = false;
            removeCallbacks(lpTask);
            if (swallow) return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    // ------------------------- lifecycle -------------------------

    /** 1.0.30: hay una llamada en curso: pausa el video si estaba sonando y recuerda reanudarlo al colgar. */
    void callPause() {
        if (destroyed || callHeld) return;
        if (player != null) {
            try {
                int st = player.getPlaybackState();
                boolean want = player.getPlayWhenReady() || playedBeforePause;
                if (!want || st == Player.STATE_IDLE || st == Player.STATE_ENDED) return;
                callHeld = true;
                callResumeGen++;
                player.setPlayWhenReady(false);
                stopTicker();
                updatePlayIcon();
            } catch (Throwable ignored) { }
            return;
        }
        if (isApp() || web == null || !webPlaying) return;
        callHeld = true;
        webCallScript(false);
    }

    /** 1.0.30: terminó la llamada: reanuda solo el video que la llamada pausó. */
    void callResume() {
        if (!callHeld) return;
        callHeld = false;
        callResumeGen++;
        if (destroyed) return;
        if (player != null || isNative()) {
            if (player == null) return;
            if (paused || viewMode != 2) { playedBeforePause = true; return; }   // vuelve al primer plano: onResume lo reanuda
            try {
                int st = player.getPlaybackState();
                if (st != Player.STATE_IDLE && st != Player.STATE_ENDED) {
                    player.setPlayWhenReady(true);
                    scheduleCallResumeRetries(callResumeGen);
                }
                playedBeforePause = false;
            } catch (Throwable ignored) { }
            updatePlayIcon();
            startTicker();
            return;
        }
        if (isApp() || web == null) return;
        if (paused) { webCallResume = true; return; }
        webCallScript(true);
    }

    /**
     * 1.0.30: en cuanto cuelga el teléfono el foco de audio puede tardar unos ms en volver; si ExoPlayer
     * pidió foco mientras el teléfono aún lo tenía, se queda en pausa aunque se le pida reproducir.
     * Se reintenta al recibir el foco; cualquier acción del usuario o nueva llamada cancela los reintentos.
     */
    private void scheduleCallResumeRetries(int gen) {
        retryCallResumeLater(gen, 400);
        retryCallResumeLater(gen, 1200);
        retryCallResumeLater(gen, 2600);
    }

    private void retryCallResumeLater(final int gen, long delayMs) {
        if (mainHandler == null) return;
        mainHandler.postDelayed(new Runnable() {
            public void run() {
                if (gen != callResumeGen || destroyed || callHeld || paused || Main.callAudioOn) return;
                if (player == null || viewMode != 2) return;
                try {
                    int st = player.getPlaybackState();
                    if (st == Player.STATE_IDLE || st == Player.STATE_ENDED) return;
                    if (!player.getPlayWhenReady()) {
                        player.setPlayWhenReady(true);
                        updatePlayIcon();
                        startTicker();
                    }
                } catch (Throwable ignored) { }
            }
        }, delayMs);
    }

    private void webCallScript(boolean play) {
        if (web == null) return;
        String js = play
            ? "(function(){try{var v=document.querySelector('video');if(v&&v.paused){var p=v.play();if(p&&p.catch)p.catch(function(){});}}catch(e){}})()"
            : "(function(){try{var v=document.querySelector('video');if(v&&!v.paused)v.pause();}catch(e){}})()";
        try {
            if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(js, null);
            else web.loadUrl("javascript:" + js);
        } catch (Throwable ignored) { }
    }

    void onPause() {
        paused = true;
        callResumeGen++;
        if (isNative() || player != null) {
            cancelControlsHide();
            if (isNative()) savePos(true);
            if (player != null) {
                try {
                    int st = player.getPlaybackState();
                    playedBeforePause = player.getPlayWhenReady() && st != Player.STATE_IDLE && st != Player.STATE_ENDED;
                    player.setPlayWhenReady(false);
                } catch (Throwable ignored) { }
            }
            stopTicker();
            if (isNative()) return;
        }
        if (web == null) return;
        captureNow();
        try {
            web.onPause();
            web.pauseTimers();
        } catch (Throwable ignored) { }
    }

    void onResume() {
        if (destroyed) return;
        if (isNative() || player != null) {
            paused = false;
            if (playedBeforePause && viewMode == 2 && player != null && !callHeld && !Main.callAudioOn) {
                try {
                    int st = player.getPlaybackState();
                    if (st != Player.STATE_IDLE && st != Player.STATE_ENDED) {
                        player.setPlayWhenReady(true);
                        scheduleCallResumeRetries(++callResumeGen);
                    }
                } catch (Throwable ignored) { }
                updatePlayIcon();
                playedBeforePause = false;
            }
            if (!Main.callAudioOn) playedBeforePause = false;
            if (viewMode == 2) startTicker();
            if (controlsBar != null && immersiveFull()) showControls();
            if (isNative()) return;
        }
        if (web == null) return;
        paused = false;
        try {
            web.resumeTimers();
            web.onResume();
        } catch (Throwable ignored) { }
        if (webCallResume && !callHeld && !Main.callAudioOn) {
            webCallResume = false;
            webCallScript(true);
        }
    }

    void destroy() {
        removeCallbacks(dynRun);
        dynTvs.clear();
        liveRows.clear();
        liveHdr = null;
        tvRows.clear();
        tvHdr = null;
        if (isNative()) {
            if (isNative() && !destroyed) savePos(true);
            destroyed = true;
            stopTicker();
            try { if (ioExec != null) ioExec.shutdownNow(); } catch (Throwable ignored) { }
            try { if (thumbExec != null) thumbExec.shutdownNow(); } catch (Throwable ignored) { }
            if (player != null) {
                try { player.release(); } catch (Throwable ignored) { }
                player = null;
            }
            if (mainHandler != null) mainHandler.removeCallbacksAndMessages(null);
            return;
        }
        if (!destroyed) captureNow();
        destroyed = true;
        webPlaying = false;
        stopTicker();
        if (player != null) {
            try { player.release(); } catch (Throwable ignored) { }
            player = null;
        }
        tvOverlay = null;
        tvBox = null;
        tvScroll = null;
        try { if (ioExec != null) ioExec.shutdownNow(); } catch (Throwable ignored) { }
        try { if (thumbExec != null) thumbExec.shutdownNow(); } catch (Throwable ignored) { }
        if (mainHandler != null) mainHandler.removeCallbacksAndMessages(null);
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
