package com.stradaos.launcher;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.SimpleExoPlayer;
import com.google.android.exoplayer2.audio.AudioAttributes;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.hls.HlsMediaSource;
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource;

import java.io.InputStream;

/**
 * KuwaitStyle: Radio 51. Las diez estaciones de radio de https://51.com.kw/radio-live, reproducidas desde sus
 * transmisiones públicas en vivo (HLS AAC de Mangomolo). Opción integrada del botón Radio / función de Radio.
 */
final class Radio51 {
    static final String[][] STATIONS = {
        {"Main Program", "k1rdo"},
        {"EASY 92.5", "eardo"},
        {"Kuwait FM", "kfmrdo"},
        {"Al Dana", "ofmrdo"},
        {"Super Station", "suprdo"},
        {"Old Arabic Audio", "olrdo"},
        {"Holy Quran", "qrrdo"},
        {"Al Dhikr Al Hakim", "daraerdo"},
        {"Second Program", "k2rdo"},
        {"Dar Al Itha'a", "shrdo"},
    };
    private static final String BASE = "https://kwtkrdota.cdn.mangomolo.com/";
    private static final String UA = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
    private static final int ERR = 0xFFFF5A4F;

    private final Main a;
    private SimpleExoPlayer player;
    private AlertDialog dlg;
    private View[] rows;
    private ImageView[] rowIcons;
    private TextView[] rowNames, rowStates;
    private TextView statusTv;
    private Bitmap playBmp, pauseBmp;
    private float sc = 1f;
    private int current = -1, playState = Player.STATE_IDLE;
    private boolean error, dead, paused, callHeld;
    private int callResumeGen;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());

    Radio51(Main activity) {
        a = activity;
    }

    void open() {
        if (dead) return;
        if (dlg != null && dlg.isShowing()) { refresh(); return; }
        show();
    }

    boolean isOn() { return player != null && current >= 0 && current < STATIONS.length; }
    String stationName() { return isOn() ? STATIONS[current][0] : null; }
    int stationIndex() { return current; }
    boolean shown(int i) { return i >= 0 && i < STATIONS.length && !a.radioHidden().contains(STATIONS[i][1]); }
    int stationCount() {
        int c = 0;
        for (int i = 0; i < STATIONS.length; i++) if (shown(i)) c++;
        return c;
    }
    /** Posición (1..N) de la emisora actual entre las visibles. */
    int stationOrder() {
        int c = 0;
        for (int i = 0; i < STATIONS.length; i++) {
            if (!shown(i)) continue;
            c++;
            if (i == current) return c;
        }
        return 0;
    }
    boolean isError() { return isOn() && error; }
    boolean isPaused() { return isOn() && (paused || callHeld); }
    boolean isLive() { return isOn() && !error && !paused && !callHeld && playState == Player.STATE_READY; }
    boolean isConnecting() { return isOn() && !error && !paused && !callHeld && playState != Player.STATE_READY; }

    void stopPlayback() {
        SimpleExoPlayer p = player;
        player = null;
        if (p != null) {
            try { p.stop(); } catch (Throwable ignored) { }
            try { p.release(); } catch (Throwable ignored) { }
        }
        current = -1;
        error = false;
        paused = false;
        callHeld = false;
        callResumeGen++;
        playState = Player.STATE_IDLE;
        refresh();
    }

    void togglePause() {
        SimpleExoPlayer p = player;
        if (p == null || current < 0 || error || callHeld) return;
        callResumeGen++;
        paused = !paused;
        p.setPlayWhenReady(!paused);
        refresh();
    }

    /** 1.0.30: hay una llamada en curso: pausa la emisora si estaba sonando. */
    void callPause() {
        if (callHeld) return;
        SimpleExoPlayer p = player;
        if (p == null || current < 0 || error || paused) return;
        boolean want;
        try { want = p.getPlayWhenReady(); } catch (Throwable ignored) { want = false; }
        if (!want) return;
        callHeld = true;
        callResumeGen++;
        try { p.setPlayWhenReady(false); } catch (Throwable ignored) { }
        refresh();
    }

    /** 1.0.30: terminó la llamada: reanuda solo si la llamada pausó la emisora. */
    void callResume() {
        if (!callHeld) return;
        callHeld = false;
        callResumeGen++;
        SimpleExoPlayer p = player;
        if (p == null || error || paused) { refresh(); return; }
        try {
            p.setPlayWhenReady(true);
            // 1.0.30: si el foco aún estaba en el teléfono, ExoPlayer se queda en pausa; se reintenta al recibirlo
            retryCallResumeLater(callResumeGen, 400);
            retryCallResumeLater(callResumeGen, 1200);
            retryCallResumeLater(callResumeGen, 2600);
        } catch (Throwable ignored) { }
        refresh();
    }

    private void retryCallResumeLater(final int gen, long delayMs) {
        h.postDelayed(new Runnable() {
            public void run() {
                if (gen != callResumeGen || dead || callHeld || paused || Main.callAudioOn) return;
                SimpleExoPlayer p = player;
                if (p == null || error || current < 0) return;
                try {
                    if (p.getPlaybackState() == Player.STATE_ENDED) return;
                    if (!p.getPlayWhenReady()) {
                        p.setPlayWhenReady(true);
                        refresh();
                    }
                } catch (Throwable ignored) { }
            }
        }, delayMs);
    }

    void step(int dir) {
        if (!isOn()) return;
        int n = STATIONS.length;
        for (int k = 1; k <= n; k++) {
            int j = ((current + dir * k) % n + n) % n;
            if (j == current) break;
            if (shown(j)) { play(j); return; }
        }
    }

    void destroy() {
        dead = true;
        stopPlayback();
        if (dlg != null) {
            try { dlg.dismiss(); } catch (Throwable ignored) { }
            dlg = null;
        }
        rows = null;
        rowIcons = null;
        rowNames = null;
        rowStates = null;
        statusTv = null;
    }

    private void toggle(int i) {
        if (i == current && player != null && !error) {
            if (paused) togglePause();
            else stopPlayback();
        } else play(i);
    }

    void play(final int i) {
        stopPlayback();
        current = i;
        error = false;
        paused = false;
        callHeld = false;
        playState = Player.STATE_BUFFERING;
        try {
            SimpleExoPlayer.Builder b = new SimpleExoPlayer.Builder(a);
            b.setAudioAttributes(AudioAttributes.DEFAULT, true);
            b.setHandleAudioBecomingNoisy(true);
            final SimpleExoPlayer p = b.build();
            player = p;
            p.addListener(new Player.Listener() {
                @Override public void onPlaybackStateChanged(int st) {
                    if (p != player) return;
                    playState = st;
                    refresh();
                }
                @Override public void onPlayerError(PlaybackException e) {
                    if (p != player) return;
                    error = true;
                    refresh();
                }
            });
            DefaultHttpDataSource.Factory dsf = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(20000)
                .setUserAgent(UA);
            String code = STATIONS[i][1];
            String url = BASE + code + "/" + code + ".stream_aac/chunklist.m3u8";
            MediaSource src = new HlsMediaSource.Factory(dsf).createMediaSource(MediaItem.fromUri(url));
            if (p != player) return;
            p.setMediaSource(src);
            p.prepare();
            if (Main.callAudioOn) { callHeld = true; p.setPlayWhenReady(false); }
            else p.setPlayWhenReady(true);
        } catch (Throwable t) {
            error = true;
        }
        refresh();
    }

    private void show() {
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        int sw = dm.widthPixels, sh = dm.heightPixels;
        float q = sw >= sh ? Math.min(sw / 1024f, sh / 600f) : Math.min(sw / 600f, sh / 1024f);
        sc = q > 0 ? q : 1f;

        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(p(16), 0, p(16), p(4));

        TextView sub = text(12.5f, Main.MUTED, false);
        sub.setText(I18n.t("Live radio · 51.com.kw"));
        sub.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = p(2);
        slp.bottomMargin = p(8);
        wrap.addView(sub, slp);

        int n = STATIONS.length;
        rows = new View[n];
        rowIcons = new ImageView[n];
        rowNames = new TextView[n];
        rowStates = new TextView[n];
        playBmp = asset("play_arrow");
        pauseBmp = asset("pause");
        boolean rtl = "ar".equals(I18n.lang);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        if (stationCount() == 0) {
            TextView none = text(13.5f, Main.MUTED, false);
            none.setText(I18n.t("No channels shown — choose them in Settings"));
            none.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nlp0 = new LinearLayout.LayoutParams(-1, -2);
            nlp0.topMargin = p(10);
            nlp0.bottomMargin = p(12);
            box.addView(none, nlp0);
        }
        for (int i = 0; i < n; i++) {
            if (!shown(i)) continue;
            final int idx = i;
            LinearLayout r = new LinearLayout(a);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(p(37));
            r.setPadding(p(14), 0, p(14), 0);
            ImageView ic = new ImageView(a);
            ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iclp = new LinearLayout.LayoutParams(p(24), p(24));
            TextView name = text(16, Main.TEXT, true);
            name.setText(I18n.t(STATIONS[i][0]));
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER_VERTICAL | (rtl ? Gravity.RIGHT : Gravity.LEFT));
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1);
            nlp.leftMargin = p(12);
            nlp.rightMargin = p(12);
            TextView st = text(12.5f, Main.MUTED, false);
            st.setSingleLine(true);
            LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(-2, -2);
            // la app no declara supportsRtl: en árabe el orden de la fila se invierte a mano (ícono a la derecha)
            if (rtl) {
                r.addView(st, slp2);
                r.addView(name, nlp);
                r.addView(ic, iclp);
            } else {
                r.addView(ic, iclp);
                r.addView(name, nlp);
                r.addView(st, slp2);
            }
            r.setClickable(true);
            r.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { toggle(idx); }
            });
            box.addView(r, new LinearLayout.LayoutParams(-1, -2));
            rows[i] = r;
            rowIcons[i] = ic;
            rowNames[i] = name;
            rowStates[i] = st;
        }
        wrap.addView(box, new LinearLayout.LayoutParams(-1, -2));

        statusTv = text(13, ERR, false);
        statusTv.setGravity(Gravity.CENTER_HORIZONTAL);
        statusTv.setMaxLines(2);
        statusTv.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = p(4);
        wrap.addView(statusTv, elp);

        dlg = new TB(a, Main.dlg())
            .setTitle("Radio 51")
            .setView(wrap)
            .setNeutralButton("Stop", new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int w) { stopPlayback(); }
            })
            .setNegativeButton("Close", null)
            .show();
        refresh();
    }

    private void refresh() {
        a.onRadio51Changed();
        if (dlg == null || !dlg.isShowing() || rows == null || current >= STATIONS.length) return;
        boolean pz = paused || callHeld;
        for (int i = 0; i < rows.length; i++) {
            if (rows[i] == null) continue;
            boolean active = i == current && !error && player != null;
            rowNames[i].setTextColor(active ? Main.RED : Main.TEXT);
            ImageView ic = rowIcons[i];
            if (active) {
                ic.setImageBitmap(pz ? playBmp : pauseBmp);
                ic.setColorFilter(Main.RED);
            } else {
                ic.setImageBitmap(playBmp);
                ic.setColorFilter(Main.MUTED);
            }
            if (active) {
                rowStates[i].setText(I18n.t(pz ? "Paused" : playState == Player.STATE_READY ? "Playing" : "Connecting…"));
                GradientDrawable g = new GradientDrawable();
                g.setColor(Main.INNER);
                g.setCornerRadius(p(12));
                rows[i].setBackground(g);
            } else {
                rowStates[i].setText("");
                rows[i].setBackground(null);
            }
        }
        if (error) {
            statusTv.setText(I18n.t("Could not play this station. Check the connection and try again"));
            statusTv.setVisibility(View.VISIBLE);
        } else {
            statusTv.setVisibility(View.GONE);
        }
    }

    private int p(float v) { return (int) (v * sc); }

    private TextView text(float size, int color, boolean medium) {
        TextView v = new TextView(a);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * sc * Main.FONT);
        v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    private Bitmap asset(String name) {
        try {
            InputStream in = a.getAssets().open("ic/" + name + ".png");
            Bitmap b = BitmapFactory.decodeStream(in);
            in.close();
            return b;
        } catch (Throwable e) {
            return null;
        }
    }
}
