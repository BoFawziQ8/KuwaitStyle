package com.stradaos.launcher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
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
        /** 1.0.18: ancho que pide la ventana pegada al mapa segun el video (vertical: se angosta; 0 = mitad normal). */
        void onDockWidth(float w);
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
    /** 1.0.18: la ventana muestra TikTok (motor web) en lugar de YouTube. */
    private final boolean tiktok;
    /** 1.0.18: ventana pegada al mapa (tema YouTube): con un video vertical se angosta al ancho del video y el tablero de oraciones pasa a columna al lado. */
    private boolean dockFit;
    private boolean videoSizeKnown;
    private float dockWant = -1f;
    private boolean boardVertical;
    private int cellGapH;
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
    private View externalBtn, fsBox, backBtn, reloadBtn;
    private TextView toggleTv, closeTv;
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
    private boolean userFull, paused, prayerRtl, prayerStyleDone;
    private volatile boolean destroyed;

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
    /** 1.0.18: horarios de oración bajo el video (solo si el video no es vertical). */
    private LinearLayout prayBoard, prayRow;
    private TextView prayHeadTv;
    private final TextView[] prayNameTv = new TextView[6];
    private final TextView[] prayTimeTv = new TextView[6];
    private final View[] prayCell = new View[6];
    private GradientDrawable prayHiBg;
    private GradientDrawable outerBg, videoBg;
    private LinearLayout controlsBar;
    private boolean isLive;
    private String liveName, liveUrl;
    private static final String[][] LIVE_CHANNELS = {
        {"Kuwait TV", "https://kwtktv1ta.cdn.mangomolo.com/ktv1/smil:ktv1.stream.smil/chunklist.m3u8"},
        {"Kuwait News", "https://kwtkbta.cdn.mangomolo.com/kb/smil:kb.stream.smil/chunklist.m3u8"},
        {"Kuwait Sports", "https://kwtspta.cdn.mangomolo.com/sp/smil:sp.stream.smil/chunklist.m3u8"},
        {"Kuwait Sports 2", "https://kwtsplta.cdn.mangomolo.com/spl/smil:spl.stream.smil/chunklist.m3u8"},
        {"Ethraa", "https://kwtethta.cdn.mangomolo.com/eth/smil:eth.stream.smil/chunklist.m3u8"},
        {"Al Arabi", "https://kwtktvata.cdn.mangomolo.com/ktva/smil:tktva.stream.smil/chunklist.m3u8"},
        {"Al Qurain", "https://kwtktvaqta.cdn.mangomolo.com/ktvaq/smil:tktvaq.stream.smil/chunklist.m3u8"},
        {"KTV2", "https://kwtktv2ta.cdn.mangomolo.com/ktv2/smil:ktv2.stream.smil/chunklist.m3u8"},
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
        if (tiktok) eng = "web";
        else {
            try { eng = prefs.getString("yt_engine", "native"); } catch (Throwable ignored) { }
            if (eng == null) eng = "native";
            if (!"web".equals(eng)) eng = "native";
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
        else buildNativeBody(host);
    }

    /** 1.0.18: dentro de la página del video (fuente «YouTube») no hay ventana flotante: sin botón Popup. */
    void hidePopupButton() {
        if (toggleTv != null) toggleTv.setVisibility(View.GONE);
    }

    /** 1.0.18: activa el ajuste al ancho del video para la ventana pegada al mapa. */
    void setDockFit(boolean on) {
        dockFit = on;
        if (!on) {
            dockWant = -1f;
            videoSizeKnown = false;
            if (stageLayout != null) stageLayout.setSide(false);
            setBoardVertical(false);
        } else {
            applyStageMode();
        }
    }

    private boolean isAr() {
        return I18n.lang != null && I18n.lang.startsWith("ar");
    }

    private boolean isNative() {
        return "native".equals(engine);
    }

    // ------------------------- header (search bar + controls) -------------------------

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
        prayerPage2.setOrientation(LinearLayout.HORIZONTAL);
        prayerPage2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout iqCol = new LinearLayout(host);
        iqCol.setOrientation(LinearLayout.VERTICAL);
        iqamaTv = text(host, "", 11.5f, Main.TEXT, false);
        iqamaTv.setSingleLine(true);
        iqamaTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(iqamaTv, 7.5f, 11.5f);
        iqCol.addView(iqamaTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mosqueTv = text(host, "", 14.5f, Main.RED, true);
        mosqueTv.setSingleLine(true);
        mosqueTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(mosqueTv, 9.5f, 14.5f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = (int) (2 * s);
        iqCol.addView(mosqueTv, mlp);
        prayerPage2.addView(iqCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout rf = new FrameLayout(host);
        GradientDrawable rbg = new GradientDrawable();
        rbg.setShape(GradientDrawable.OVAL);
        rbg.setColor(Main.BTN);
        rf.setBackground(rbg);
        ImageView rIcon = new ImageView(host);
        Bitmap rbmp = asset("autorenew");
        if (rbmp != null) rIcon.setImageBitmap(rbmp);
        rIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (Main.ICON != 0xFFFFFFFF) rIcon.setColorFilter(Main.ICON);
        int rsz = (int) (14 * s);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(rsz, rsz);
        rp.gravity = Gravity.CENTER;
        rf.addView(rIcon, rp);
        rf.setContentDescription(I18n.t("Refresh the nearest mosque"));
        rf.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (listener != null) listener.onRefreshMosque(); }
        });
        LinearLayout.LayoutParams rflp = new LinearLayout.LayoutParams((int) (24 * s), (int) (24 * s));
        if (Build.VERSION.SDK_INT >= 17) rflp.setMarginStart((int) (6 * s));
        else rflp.leftMargin = (int) (6 * s);
        prayerPage2.addView(rf, rflp);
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
        prayerPage = prefs.getInt("yt_prayer_page", 0) == 1 ? 1 : 0;
        normalizePrayerPages();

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
        input.setHint(I18n.t(tiktok ? "Search TikTok or paste a link" : "Search YouTube or paste a link"));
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

    @Override protected void onMeasure(int wSpec, int hSpec) {
        // 1.0.18: la barra se adapta al ancho ANTES de medir a sus hijos; en onSizeChanged (al final del pase de layout) el requestLayout se ignora
        if (MeasureSpec.getMode(wSpec) != MeasureSpec.UNSPECIFIED)
            applyResponsive(MeasureSpec.getSize(wSpec) / Math.max(0.01f, s));
        super.onMeasure(wSpec, hSpec);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (dockFit && isNative()) applyStageMode();
        // 1.0.18: applyResponsive cambia los LayoutParams de la barra dentro del pase de layout (donde requestLayout se ignora): se re-mide al terminar
        if (toolBar != null) toolBar.post(respRelayout);
    }

    private final Runnable respRelayout = new Runnable() {
        public void run() {
            if (!destroyed && toolBar != null) toolBar.requestLayout();
        }
    };

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        // 1.0.18: el alto del encabezado cambia con la barra estrecha; recalcular el ancho pedido con el alto ya medido
        if (dockFit && isNative()) applyStageMode();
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

    private TextView rawText(Context c, String raw, float size, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setText(raw == null ? "" : raw);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s);
        v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    private TextView text(Context c, String raw, float size, int color, boolean medium) {
        return rawText(c, I18n.t(raw), size, color, medium);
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
        public void state(String url, double timeSec, double durSec, boolean playing) {
            onWebState(url, timeSec, durSec, playing);
        }
    }

    private void initWebBody(Activity host) {
        WebView w;
        try { w = new WebView(host); } catch (Throwable e) { w = null; }
        if (w == null) {
            TextView err = text(host, tiktok ? "Could not open TikTok here" : "Could not open YouTube here", 13, Main.MUTED, false);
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
        String saved = prefs.getString(tiktok ? "tt_url" : K_URL, null);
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

    private void onWebState(String url, double timeSec, double durSec, boolean playing) {
        if (destroyed || url == null) return;
        if (!(url.startsWith("http://") || url.startsWith("https://"))) return;
        try {
            SharedPreferences.Editor e = prefs.edit();
            e.putString(tiktok ? "tt_url" : K_URL, url);
            if (videoId(url) != null && durSec > 0 && !Double.isNaN(durSec) && !Double.isInfinite(durSec)) {
                long d = Math.round(durSec * 1000.0);
                long t = Math.round(Math.max(0.0, timeSec) * 1000.0);
                if (t >= d - 2000) t = 0;
                e.putString(K_POS_URL, url).putLong(K_POS_MS, t).putLong("yt_pos_dur_ms", d)
                    .putBoolean(K_POS_PLAY, playing && t > 0);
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
                    try { prefs.edit().putString(tiktok ? "tt_url" : K_URL, url).apply(); } catch (Throwable ignored) { }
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
        } else if (prayerBar != null) {
            prayerBar.setVisibility(userFull ? View.GONE : View.VISIBLE);
        }
        if (fsIcon != null) fsIcon.setActive(userFull);
        try { setContentDescription(I18n.t(userFull ? "Exit full screen" : "Full screen")); } catch (Throwable ignored) { }
        if (dockFit && isNative()) applyStageMode();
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
        private final float scale;
        private View board;
        private boolean side;

        StageLayout(Context c, float scale) {
            super(c);
            this.scale = scale;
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

        void setBoard(View b) { board = b; }

        void setSide(boolean on) {
            if (side == on) return;
            side = on;
            setOrientation(on ? HORIZONTAL : VERTICAL);
            requestLayout();
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec) - getPaddingLeft() - getPaddingRight();
            int h = MeasureSpec.getSize(hSpec) - getPaddingTop() - getPaddingBottom();
            boolean boardSide = false;
            if (w > 0 && h > 0 && getChildCount() > 0) {
                ViewGroup.LayoutParams lp = getChildAt(0).getLayoutParams();
                LinearLayout.LayoutParams blp = board != null && board.getLayoutParams() instanceof LinearLayout.LayoutParams
                        ? (LinearLayout.LayoutParams) board.getLayoutParams() : null;
                int gap = Math.max(1, Math.round(3 * scale));
                int topM = Math.round(5 * scale);
                if (side) {
                    int vw = Math.max(1, Math.round(h * ratio));
                    int bw = Math.max(0, w - vw - gap * 2);
                    if (bw < Math.round(70 * scale)) { vw = w; bw = 0; }
                    boardSide = bw > 0;
                    if (lp != null && (lp.width != vw || lp.height != h)) {
                        lp.width = vw;
                        lp.height = h;
                    }
                    if (blp != null && (blp.width != bw || blp.height != h || blp.leftMargin != gap || blp.rightMargin != gap || blp.topMargin != 0)) {
                        blp.width = bw;
                        blp.height = h;
                        blp.leftMargin = gap;
                        blp.rightMargin = gap;
                        blp.topMargin = 0;
                    }
                } else {
                    boolean wide = ratio >= 1.05f;
                    int vh = h;
                    if (!fill && wide) {
                        int ah = Math.round(w / ratio);
                        if (ah < h) vh = ah;
                    }
                    if (blp != null) {
                        int ph = 0;
                        if (!fill && wide) {
                            ph = Math.max(0, h - vh - topM);
                            if (ph < Math.round(46 * scale)) { vh = h; ph = 0; }
                        }
                        if (blp.width != ViewGroup.LayoutParams.MATCH_PARENT || blp.height != ph || blp.topMargin != topM
                                || blp.leftMargin != 0 || blp.rightMargin != 0) {
                            blp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                            blp.height = ph;
                            blp.leftMargin = 0;
                            blp.rightMargin = 0;
                            blp.topMargin = topM;
                        }
                    }
                    if (lp != null && (lp.width != ViewGroup.LayoutParams.MATCH_PARENT || lp.height != vh)) {
                        lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                        lp.height = vh;
                    }
                }
            }
            super.onMeasure(wSpec, hSpec);
            if (board != null && board.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams blp = (LinearLayout.LayoutParams) board.getLayoutParams();
                boolean show = side ? boardSide : blp.height > 0;
                if (!show && board.getVisibility() == VISIBLE) board.setVisibility(INVISIBLE);
                else if (show && board.getVisibility() != VISIBLE) board.setVisibility(VISIBLE);
            }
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
        homeBox = new LinearLayout(host);
        homeBox.setOrientation(LinearLayout.VERTICAL);
        int hp = (int) (6 * s);
        homeBox.setPadding(hp, hp, hp, hp);
        homeScroll.addView(homeBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        contentHost.addView(homeScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refreshHome();

        listView = new LinearLayout(host);
        ((LinearLayout) listView).setOrientation(LinearLayout.VERTICAL);
        listHeader = text(host, "", 11f, Main.MUTED, false);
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

        StageLayout stage = new StageLayout(host, s);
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

        titleTv = rawText(host, "", 13f, Main.TEXT, true);
        titleTv.setSingleLine(false);
        titleTv.setMaxLines(2);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        titleTv.setLineSpacing(1 * s, 1f);
        infoBox.addView(titleTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        subTv = rawText(host, "", 10.5f, Main.MUTED, false);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        subTv.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = (int) (1 * s);
        infoBox.addView(subTv, slp);

        relatedLabel = text(host, "Up next", 11f, Main.SOFT, true);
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

        // 1.0.18: tablero de horarios de oración en el espacio que deja el video horizontal
        prayBoard = new LinearLayout(host);
        prayBoard.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable pbd = new GradientDrawable();
        pbd.setColor(Main.INNER);
        pbd.setCornerRadius(12 * s);
        pbd.setStroke(Math.max(1, (int) (1.2f * s)), (Main.RED & 0x00FFFFFF) | 0x5A000000);
        prayBoard.setBackground(pbd);
        int pbp = (int) (3 * s);
        prayBoard.setPadding((int) (7 * s), pbp, (int) (7 * s), pbp);
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0);
        pblp.topMargin = (int) (5 * s);
        stage.addView(prayBoard, pblp);
        stage.setBoard(prayBoard);

        prayHeadTv = rawText(host, "", 10.5f, Main.MUTED, false);
        prayHeadTv.setSingleLine(true);
        prayHeadTv.setEllipsize(TextUtils.TruncateAt.END);
        prayHeadTv.setGravity((ar ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        prayHeadTv.setVisibility(View.GONE);
        prayBoard.addView(prayHeadTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        prayRow = new LinearLayout(host);
        prayRow.setOrientation(LinearLayout.HORIZONTAL);
        prayRow.setGravity(Gravity.CENTER_VERTICAL);
        if (Build.VERSION.SDK_INT >= 17) prayRow.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        prayBoard.addView(prayRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        prayHiBg = bg(Main.RED_DARK, 9);
        int cpadH = (int) (3 * s), cpadV = (int) (5 * s);
        cellGapH = cpadH;
        for (int i = 0; i < 6; i++) {
            LinearLayout cell = new LinearLayout(host);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding((int) (4 * s), cpadV, (int) (4 * s), cpadV);
            prayCell[i] = cell;
            TextView nm = rawText(host, "", 10f, Main.MUTED, false);
            nm.setSingleLine(true);
            nm.setGravity(Gravity.CENTER);
            nm.setEllipsize(TextUtils.TruncateAt.END);
            shrink(nm, 8f, 10f);
            cell.addView(nm, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView tm = rawText(host, "", 14f, Main.TEXT, true);
            tm.setSingleLine(true);
            tm.setGravity(Gravity.CENTER);
            if (Build.VERSION.SDK_INT >= 17) tm.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            shrink(tm, 10.5f, 14f);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tl.topMargin = (int) (1 * s);
            cell.addView(tm, tl);
            prayNameTv[i] = nm;
            prayTimeTv[i] = tm;
            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cellLp.leftMargin = cpadH;
            cellLp.rightMargin = cpadH;
            prayRow.addView(cell, cellLp);
        }
    }

    private void refreshHome() {
        if (homeBox == null) return;
        Context c = getContext();
        if (c == null) return;
        homeBox.removeAllViews();
        if (isNative() && current != null && resumeAtMs > 0) {
            homeBox.addView(resultRow(c, currentVid(), false));
        }
        TextView hint = text(c, "Search YouTube or paste a link", 12.5f, Main.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        hint.setSingleLine(false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = (int) (10 * s);
        hlp.leftMargin = hlp.rightMargin = (int) (12 * s);
        homeBox.addView(hint, hlp);
        if (isNative()) addLiveChannels(c);
    }

    private void addLiveChannels(Context c) {
        boolean ar = isAr();
        TextView hdr = text(c, "Kuwait TV channels", 11f, Main.SOFT, true);
        hdr.setSingleLine(true);
        hdr.setGravity((ar ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = (int) (10 * s);
        hp.bottomMargin = (int) (4 * s);
        homeBox.addView(hdr, hp);
        LinearLayout row = null;
        for (int i = 0; i < LIVE_CHANNELS.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                if (Build.VERSION.SDK_INT >= 17) row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = (int) (4 * s);
                homeBox.addView(row, rlp);
            }
            final String name = LIVE_CHANNELS[i][0];
            final String url = LIVE_CHANNELS[i][1];
            TextView b = text(c, name, 11.5f, Main.TEXT, true);
            b.setGravity(Gravity.CENTER);
            b.setSingleLine(true);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setBackground(bg(Main.INNER, 10));
            int bp = (int) (7 * s);
            b.setPadding((int) (4 * s), bp, (int) (4 * s), bp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { playLive(name, url, true); }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 2 == 1) {
                if (Build.VERSION.SDK_INT >= 17) blp.setMarginStart((int) (4 * s)); else blp.leftMargin = (int) (4 * s);
            }
            row.addView(b, blp);
        }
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
        TextView t = rawText(host, v.title.length() > 0 ? v.title : v.id, 11.5f, cur ? Main.RED : Main.TEXT, true);
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(ar ? Gravity.RIGHT : Gravity.LEFT);
        t.setLineSpacing(1 * s, 1f);
        col.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        String sub = v.uploader == null ? "" : v.uploader;
        if (v.durSec > 0) sub = sub.length() > 0 ? sub + " · " + fmtTime(v.durSec * 1000L) : fmtTime(v.durSec * 1000L);
        TextView s2 = rawText(host, sub, 10f, Main.MUTED, false);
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
        if (mode == 2) startTicker();
        if (mode != 2 && controlsBar != null) { cancelControlsHide(); controlsBar.setVisibility(View.VISIBLE); }
        if (mode != 2) videoSizeKnown = false;
        if (userFull && isNative()) applyUserFull();
        if (dockFit && isNative()) applyStageMode();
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
    }

    private void leavePlayer() {
        pauseAndLeavePlayerSilently();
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
        if (!isNative() || (current == null && !isLive)) return;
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
    }

    // ------------------------- 1.0.18: botones multimedia del coche -------------------------

    /** true si la ventana tiene algo que los botones del coche puedan controlar (video, en vivo o página web). */
    boolean carActive() {
        if (destroyed) return false;
        if (isNative()) return current != null || isLive;
        return web != null;
    }

    /** Botones del coche: siguiente/anterior recorren resultados, historial o relacionados; play-pausa alterna. */
    void carMediaKey(int keyCode) {
        if (destroyed) return;
        boolean next = keyCode == KeyEvent.KEYCODE_MEDIA_NEXT || keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
        boolean prev = keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS || keyCode == KeyEvent.KEYCODE_MEDIA_REWIND;
        if (!isNative()) {
            carWebKey(next ? KeyEvent.KEYCODE_MEDIA_NEXT : prev ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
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

    /** Motor web (YouTube web / TikTok): play-pausa sobre el video y siguiente/anterior con los botones de la página. */
    private void carWebKey(int keyCode) {
        if (web == null) return;
        String js;
        if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
            js = tiktok
                    ? "(function(){try{var b=document.querySelector('[data-e2e=\"arrow-right\"]')||document.querySelector('[data-e2e=\"watch-next\"]');if(b)b.click();}catch(e){}})()"
                    : "(function(){try{var b=document.querySelector('.next-button');if(b)b.click();}catch(e){}})()";
        } else if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
            js = tiktok
                    ? "(function(){try{var b=document.querySelector('[data-e2e=\"arrow-left\"]');if(b)b.click();}catch(e){}})()"
                    : "(function(){try{var b=document.querySelector('.previous-button');if(b)b.click();}catch(e){}})()";
        } else {
            js = "(function(){try{var v=document.querySelector('video');if(!v)return;if(v.paused){var p=v.play();if(p&&p.catch)p.catch(function(){});}else v.pause();}catch(e){}})()";
        }
        try {
            if (Build.VERSION.SDK_INT >= 19) web.evaluateJavascript(js, null);
            else web.loadUrl("javascript:" + js);
        } catch (Throwable ignored) { }
    }

    private void playLive(final String name, final String url, final boolean autoPlay) {
        if (!isNative() || url == null) return;
        ++opGen;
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
            player.setPlayWhenReady(autoPlay);
            updatePlayIcon();
            if (viewMode == 2) startTicker();
        } catch (Throwable t) {
            showPlayError();
        }
    }

    private void retryPlay() {
        if (!isNative()) return;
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
            player.setPlayWhenReady(autoPlay);
            updatePlayIcon();
            updateProgress();
            if (viewMode == 2) startTicker();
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
                @Override public void onIsPlayingChanged(boolean isPlaying) { YouTubePane.this.updatePlayIcon(); if (isPlaying) YouTubePane.this.showControls(); }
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
        videoSizeKnown = true;
        if (dockFit && isNative()) applyStageMode();
    }

    private void resetVideoFit() {
        videoRatio = 16f / 9f;
        if (aspect != null) aspect.setRatio(videoRatio);
        if (stageLayout != null) stageLayout.setRatio(videoRatio);
        videoSizeKnown = false;
        if (dockFit && isNative()) applyStageMode();
    }

    /** 1.0.18: modo del escenario en la ventana pegada al mapa: video vertical -> escenario en dos columnas (video a su ancho + oraciones al lado) y la ventana pide angostarse. */
    private void applyStageMode() {
        if (!dockFit || !isNative()) return;
        boolean side = !userFull && videoSizeKnown && viewMode == 2 && videoRatio < 1.0f
                && playerView != null && playerView.getVisibility() == View.VISIBLE;
        if (stageLayout != null) stageLayout.setSide(side);
        setBoardVertical(side);
        requestDockWidth(side);
    }

    private void requestDockWidth(boolean side) {
        if (listener == null || !dockFit || userFull) return;
        float want = 0f;
        if (side) {
            int H = getHeight();
            int hh = header != null ? header.getHeight() : 0;
            int m = Math.round(4 * s);
            int contentH = H - hh - m;
            if (contentH <= 0) return;
            int vw = Math.round(contentH * videoRatio);
            int bw = Math.round(132 * s);
            int gap = Math.round(6 * s);
            want = (2 * m + vw + gap + bw) / s;
            if (want < 190f) want = 190f;
        }
        if (dockWant < 0f) {
            dockWant = want;
            if (want <= 0f) return;
        } else if (Math.abs(want - dockWant) < 10f) {
            return;
        }
        dockWant = want;
        try { listener.onDockWidth(want); } catch (Throwable ignored) { }
    }

    /** 1.0.18: con el video vertical el tablero de horarios se vuelve una columna (una oración por fila). */
    private void setBoardVertical(boolean vertical) {
        if (boardVertical == vertical) return;
        boardVertical = vertical;
        if (prayRow != null) prayRow.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        int vg = Math.max(1, Math.round(1.5f * s));
        for (int i = 0; i < 6; i++) {
            if (prayCell[i] == null) continue;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    vertical ? ViewGroup.LayoutParams.MATCH_PARENT : 0,
                    vertical ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (vertical) {
                lp.topMargin = vg;
                lp.bottomMargin = vg;
            } else {
                lp.leftMargin = cellGapH;
                lp.rightMargin = cellGapH;
            }
            prayCell[i].setLayoutParams(lp);
        }
        for (int i = 0; i < 6; i++) {
            if (prayNameTv[i] != null) shrink(prayNameTv[i], vertical ? 9f : 8f, vertical ? 11.5f : 10f);
            if (prayTimeTv[i] != null) shrink(prayTimeTv[i], vertical ? 11f : 10.5f, vertical ? 16f : 14f);
        }
        if (prayHeadTv != null) {
            prayHeadTv.setSingleLine(!vertical);
            prayHeadTv.setMaxLines(vertical ? 2 : 1);
            prayHeadTv.setEllipsize(TextUtils.TruncateAt.END);
        }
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

    // ------------------------- search bar actions -------------------------

    private void go() {
        String q = input != null && input.getText() != null ? input.getText().toString().trim() : "";
        if (!isNative()) {
            if (q.length() == 0) { load(homeUrl); return; }
            if (q.matches("(?i)^https?://\\S+$")) { load(q); return; }
            if (tiktok) {
                try { load("https://www.tiktok.com/search?q=" + URLEncoder.encode(q, "UTF-8")); }
                catch (Throwable e) { load(homeUrl); }
                return;
            }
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
            if (viewMode == 1) {
                ++opGen;
                refreshHome();
                showView(0);
            }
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
        if (web == null) return;
        try { web.reload(); } catch (Throwable ignored) { }
    }

    private void openExternal() {
        Context c = getContext();
        if (c == null) return;
        String url;
        if (isNative()) {
            if (current == null) return;
            url = "https://www.youtube.com/watch?v=" + current.id;
        } else {
            url = curUrl != null ? curUrl : homeUrl;
        }
        Uri u = Uri.parse(url);
        if (tiktok) {
            for (String pkg : new String[]{"com.zhiliaoapp.musically", "com.ss.android.ugc.trill"}) {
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
                try { android.widget.Toast.makeText(c, I18n.t("TikTok is not installed"), android.widget.Toast.LENGTH_LONG).show(); } catch (Throwable ignored) { }
            }
            return;
        }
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
        prefs.edit().putInt("yt_prayer_page", prayerPage).apply();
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
        if (Build.VERSION.SDK_INT >= 17 && prayRow != null)
            prayRow.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        if (prayHeadTv != null) prayHeadTv.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
    }

    /** Horarios de oración del tablero bajo el video: encabezado (lugar · fecha hijri), 6 nombres, 6 horas y la próxima oración resaltada. */
    void setPrayerBoard(String head, String[] names, String[] times, int next) {
        if (prayHeadTv != null) {
            String h = head == null ? "" : head;
            prayHeadTv.setText(h);
            prayHeadTv.setVisibility(h.length() > 0 ? View.VISIBLE : View.GONE);
        }
        for (int i = 0; i < 6; i++) {
            boolean nx = i == next;
            if (prayNameTv[i] != null) {
                prayNameTv[i].setText(names != null && i < names.length && names[i] != null ? names[i] : "");
                prayNameTv[i].setTextColor(nx ? Main.RED : Main.MUTED);
                prayNameTv[i].setTypeface(Typeface.create(nx ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
            }
            if (prayTimeTv[i] != null) {
                prayTimeTv[i].setText(times != null && i < times.length && times[i] != null ? times[i] : "");
                prayTimeTv[i].setTextColor(nx ? Main.RED : Main.TEXT);
            }
            if (prayCell[i] != null) prayCell[i].setBackground(nx ? prayHiBg : null);
        }
    }

    // ------------------------- lifecycle -------------------------

    void onPause() {
        paused = true;
        if (isNative()) {
            cancelControlsHide();
            if (isNative()) {
                savePos(true);
                if (player != null) {
                    try {
                        int st = player.getPlaybackState();
                        playedBeforePause = player.getPlayWhenReady() && st != Player.STATE_IDLE && st != Player.STATE_ENDED;
                        player.setPlayWhenReady(false);
                    } catch (Throwable ignored) { }
                }
            }
            stopTicker();
            return;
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
        if (isNative()) {
            paused = false;
            if (playedBeforePause && viewMode == 2 && player != null) {
                try {
                    int st = player.getPlaybackState();
                    if (st != Player.STATE_IDLE && st != Player.STATE_ENDED) player.setPlayWhenReady(true);
                } catch (Throwable ignored) { }
                updatePlayIcon();
            }
            playedBeforePause = false;
            if (viewMode == 2) startTicker();
            if (controlsBar != null && immersiveFull()) showControls();
            return;
        }
        if (web == null) return;
        paused = false;
        try {
            web.resumeTimers();
            web.onResume();
        } catch (Throwable ignored) { }
    }

    void destroy() {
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
        stopTicker();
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
