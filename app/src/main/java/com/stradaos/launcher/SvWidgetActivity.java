package com.stradaos.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * KuwaitStyle 1.0.44: «بيانات الصلاة والجو والصوتيات», the widget side of the One-button split.
 * Its half of the split hosts Main's live services pane (prayer times, recitation, audio player and weather),
 * rendered by the same Main instance in this process while Main's own home screen is paused behind.
 * If the process was restarted and Main is gone, it shows the widget name and retries.
 */
public class SvWidgetActivity extends Activity {
    static SvWidgetActivity current;
    private final Handler h = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private FrameLayout root, pane;
    private int lastW = -1, lastH = -1, lastPad = -1;
    private boolean started, fallback;

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!started || pane == null) return;
            Main m = Main.inst;
            if (m == null || m.svPane() != pane) { finish(); return; }
            try { m.svWidgetTick(); } catch (Throwable e) { Guard.log("Widget de la división: " + e); }
            h.postDelayed(this, 1000);
        }
    };

    private final Runnable retry = new Runnable() {
        public void run() {
            if (!started || !fallback) return;
            if (Main.inst == null) { h.postDelayed(this, 1500); return; }
            fallback = false;
            rebuild();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        current = this;
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        try { I18n.init(this, prefs); } catch (Throwable ignored) { }
        getWindow().setBackgroundDrawable(new ColorDrawable(0xFF0E1014));
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0E1014);
        setContentView(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            public void onGlobalLayout() {
                int w = root.getWidth(), hgt = root.getHeight();
                if (w <= 0 || hgt <= 0) return;
                int pad = Math.max(2, Math.round(5 * getResources().getDisplayMetrics().density));
                if (pane != null && w == lastW && hgt == lastH && pad == lastPad) return;
                lastW = w; lastH = hgt; lastPad = pad;
                rebuild();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (pane != null) {
            h.removeCallbacks(tick);
            h.post(tick);
        } else if (fallback) {
            h.removeCallbacks(retry);
            h.post(retry);
        }
    }

    @Override
    protected void onStop() {
        started = false;
        h.removeCallbacks(tick);
        h.removeCallbacks(retry);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        started = false;
        h.removeCallbacksAndMessages(null);
        if (current == this) current = null;
        FrameLayout p = pane;
        pane = null;
        Main m = Main.inst;
        if (p != null && m != null) {
            try { m.svWidgetGone(p); } catch (Throwable ignored) { }
        }
        super.onDestroy();
    }

    /** Lays the live pane out again for the current bounds (first layout, split resize, rotation). */
    private void rebuild() {
        if (lastW <= 0 || lastH <= 0) return;
        h.removeCallbacks(tick);
        h.removeCallbacks(retry);
        Main m = Main.inst;
        if (m == null) { showFallback(); return; }
        int pw = lastW - 2 * lastPad, ph = lastH - 2 * lastPad;
        if (pw <= 0 || ph <= 0) return;
        if (pane != null) { try { root.removeView(pane); } catch (Throwable ignored) { } pane = null; }
        float sc = m.boardScale();
        FrameLayout fresh = null;
        try { fresh = m.buildSvWidgetPane(pw / sc, ph / sc); } catch (Throwable e) { Guard.log("Widget de la división: " + e); }
        if (fresh == null) { showFallback(); return; }
        pane = fresh;
        root.removeAllViews();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(pw, ph, Gravity.CENTER);
        lp.leftMargin = lastPad; lp.topMargin = lastPad;
        root.addView(fresh, lp);
        if (started) h.post(tick);
    }

    private void showFallback() {
        h.removeCallbacks(tick);
        fallback = true;
        if (pane != null) { try { root.removeView(pane); } catch (Throwable ignored) { } pane = null; }
        root.removeAllViews();
        TextView t = new TextView(this);
        t.setText(I18n.t("Prayer, weather and audio"));
        t.setTextColor(0xFFE8EAED);
        t.setTextSize(18);
        t.setGravity(Gravity.CENTER);
        int p = Math.round(16 * getResources().getDisplayMetrics().density);
        t.setPadding(p, p, p, p);
        t.setOnClickListener(new android.view.View.OnClickListener() {
            public void onClick(android.view.View v) {
                if (Main.inst != null) { openHome(true); return; }
                try {
                    startActivity(new Intent(SvWidgetActivity.this, Main.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
                } catch (Throwable ignored) { }
                finish();
            }
        });
        root.addView(t, new FrameLayout.LayoutParams(-1, -1));
        if (started) h.post(retry);
    }

    /** Brings KuwaitStyle back in front (paused game/the app's own settings); closes the widget side first. */
    static void openHome(boolean closeWidget) {
        if (closeWidget && current != null) { try { current.finish(); } catch (Throwable ignored) { } }
        Main m = Main.inst;
        if (m == null) return;
        try {
            m.startActivity(new Intent(m, Main.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        } catch (Throwable ignored) { }
    }
}
