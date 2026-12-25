package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;

/**
 * Prayer times and iqama strip: page 1 shows the five prayer times and the countdown to the next prayer,
 * page 2 the next iqama and the nearest mosque (with a refresh button). Swipe it sideways or tap it to switch.
 * It lives at the top of the YouTube window, or pinned at the top of the home screen (YouTube theme).
 */
final class PrayerBar extends LinearLayout {

    interface Mover {
        void beginDrag();
        void drag(float dx, float dy);
        void endDrag(boolean moved);
    }

    private final float s;
    private final SharedPreferences prefs;
    private final Mover mover;
    private final FrameLayout prayerPages;
    private final LinearLayout prayerPage1, prayerPage2, prayerDots;
    private final View prayerDot1, prayerDot2;
    private final TextView timesTv, remainTv, iqamaTv, mosqueTv;
    private int prayerPage, swipeSign = 1;
    private boolean rtlDone, rtlNow;

    PrayerBar(Context c, float s, SharedPreferences prefs, final Runnable onRefresh, Mover mover) {
        super(c);
        this.s = s;
        this.prefs = prefs;
        this.mover = mover;
        setOrientation(VERTICAL);
        setBackground(bg(Main.INNER, 12));
        int pp = (int) (9 * s);
        setPadding(pp, (int) (5 * s), pp, (int) (5 * s));

        prayerPages = new FrameLayout(c);
        prayerPage1 = new LinearLayout(c);
        prayerPage1.setOrientation(VERTICAL);
        timesTv = text(c, "", 11.5f, Main.TEXT, false);
        timesTv.setSingleLine(true);
        timesTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(timesTv, 7.5f, 11.5f);
        prayerPage1.addView(timesTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        remainTv = text(c, "", 14.5f, Main.RED, true);
        remainTv.setSingleLine(true);
        remainTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(remainTv, 9.5f, 14.5f);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = (int) (2 * s);
        prayerPage1.addView(remainTv, rlp);

        prayerPage2 = new LinearLayout(c);
        prayerPage2.setOrientation(LinearLayout.HORIZONTAL);
        prayerPage2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout iqCol = new LinearLayout(c);
        iqCol.setOrientation(LinearLayout.VERTICAL);
        iqamaTv = text(c, "", 11.5f, Main.TEXT, false);
        iqamaTv.setSingleLine(true);
        iqamaTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(iqamaTv, 7.5f, 11.5f);
        iqCol.addView(iqamaTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mosqueTv = text(c, "", 14.5f, Main.RED, true);
        mosqueTv.setSingleLine(true);
        mosqueTv.setEllipsize(TextUtils.TruncateAt.END);
        shrink(mosqueTv, 9.5f, 14.5f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = (int) (2 * s);
        iqCol.addView(mosqueTv, mlp);
        prayerPage2.addView(iqCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout rf = new FrameLayout(c);
        GradientDrawable rbg = new GradientDrawable();
        rbg.setShape(GradientDrawable.OVAL);
        rbg.setColor(Main.BTN);
        rf.setBackground(rbg);
        ImageView rIcon = new ImageView(c);
        Bitmap rbmp = asset(c, "autorenew");
        if (rbmp != null) rIcon.setImageBitmap(rbmp);
        rIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (Main.ICON != 0xFFFFFFFF) rIcon.setColorFilter(Main.ICON);
        int rsz = (int) (14 * s);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(rsz, rsz);
        rp.gravity = Gravity.CENTER;
        rf.addView(rIcon, rp);
        rf.setContentDescription(I18n.t("Refresh the nearest mosque"));
        rf.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (onRefresh != null) onRefresh.run(); }
        });
        LinearLayout.LayoutParams rflp = new LinearLayout.LayoutParams((int) (24 * s), (int) (24 * s));
        if (Build.VERSION.SDK_INT >= 17) rflp.setMarginStart((int) (6 * s));
        else rflp.leftMargin = (int) (6 * s);
        prayerPage2.addView(rf, rflp);
        prayerPage2.setVisibility(View.GONE);

        prayerPages.addView(prayerPage1, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        prayerPages.addView(prayerPage2, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int ds = Math.max(3, (int) (5 * s));
        prayerDots = new LinearLayout(c);
        prayerDots.setOrientation(LinearLayout.HORIZONTAL);
        prayerDots.setGravity(Gravity.CENTER_VERTICAL);
        prayerDot1 = dotView(c, ds);
        prayerDot2 = dotView(c, ds);
        LinearLayout.LayoutParams d1 = new LinearLayout.LayoutParams(ds, ds);
        prayerDots.addView(prayerDot1, d1);
        LinearLayout.LayoutParams d2 = new LinearLayout.LayoutParams(ds, ds);
        d2.leftMargin = Math.max(2, (int) (3 * s));
        prayerDots.addView(prayerDot2, d2);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.RIGHT);
        dlp.bottomMargin = (int) (2 * s);
        prayerPages.addView(prayerDots, dlp);
        addView(prayerPages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        prayerPage = prefs.getInt("yt_prayer_page", 0) == 1 ? 1 : 0;
        normalizePrayerPages();
        attachTouch();
    }

    private View dotView(Context c, int size) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return v;
    }

    /** Deslizar la barra (o tocarla) alterna entre horarios y la iqama / la mezquita más cercana. */
    private void attachTouch() {
        final float slop = Math.max(6f, 7f * s);
        setOnTouchListener(new View.OnTouchListener() {
            float downRawX, downRawY, downX, downY;
            boolean moved, swiping, decided;
            long downTime;
            int startPage;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        normalizePrayerPages();
                        downRawX = Main.tlx(e); downRawY = Main.tly(e);
                        downX = e.getX(); downY = e.getY();
                        moved = false; swiping = false; decided = false;
                        startPage = prayerPage;
                        downTime = System.currentTimeMillis();
                        if (mover != null) mover.beginDrag();
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = e.getX() - downX, dy = e.getY() - downY;
                        if (!decided) {
                            if (Math.abs(dx) > slop || Math.abs(dy) > slop) {
                                decided = true;
                                if (mover == null) {
                                    if (Math.abs(dx) > Math.abs(dy) * 1.2f) {
                                        swiping = true;
                                        beginSwipe(dx >= 0 ? 1 : -1);
                                    } else {
                                        moved = true;
                                    }
                                }
                            }
                        }
                        if (mover != null) {
                            if (decided) {
                                mover.drag(Main.tlx(e) - downRawX, Main.tly(e) - downRawY);
                                moved = true;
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
                        if (mover != null) {
                            if (moved) mover.endDrag(!cancel);
                            if (!cancel && !moved && System.currentTimeMillis() - downTime < 450) togglePrayerPage();
                            return true;
                        }
                        if (swiping && !cancel) {
                            float dx = e.getX() - downX;
                            int w = prayerPages.getWidth();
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
        int w = Math.max(1, prayerPages.getWidth());
        float d = swipeSign > 0 ? Math.max(0, Math.min(w, dx)) : Math.min(0, Math.max(-w, dx));
        View cur = pageView(prayerPage);
        View other = pageView(prayerPage == 0 ? 1 : 0);
        cur.setTranslationX(d);
        other.setTranslationX((swipeSign > 0 ? -w : w) + d);
    }

    private void settlePrayerPages(final int targetPage, int dir) {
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
        if (times != null) timesTv.setText(times);
        if (remain != null) remainTv.setText(remain);
    }

    void setPrayerExtra(String iqama, String mosque) {
        if (iqama != null) iqamaTv.setText(iqama);
        if (mosque != null) mosqueTv.setText(mosque);
    }

    /** Ajusta las letras al ancho disponible (k entre 0.72 y 1). */
    void setTextScale(float k) {
        shrinkScaled(timesTv, 7.5f, 11.5f, k);
        shrinkScaled(remainTv, 9.5f, 14.5f, k);
        shrinkScaled(iqamaTv, 7.5f, 11.5f, k);
        shrinkScaled(mosqueTv, 9.5f, 14.5f, k);
    }

    void setRtl(boolean rtl) {
        if (rtlDone && rtl == rtlNow) return;
        rtlDone = true;
        rtlNow = rtl;
        if (Build.VERSION.SDK_INT >= 17)
            setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        int g = (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL;
        timesTv.setGravity(g);
        remainTv.setGravity(g);
        iqamaTv.setGravity(g);
        mosqueTv.setGravity(g);
        int pad = Math.max(8, (int) (14 * s));
        prayerPage1.setPadding(rtl ? pad : 0, 0, rtl ? 0 : pad, 0);
        prayerPage2.setPadding(rtl ? pad : 0, 0, rtl ? 0 : pad, 0);
        if (prayerDots.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams dlp = (FrameLayout.LayoutParams) prayerDots.getLayoutParams();
            dlp.gravity = Gravity.BOTTOM | (rtl ? Gravity.LEFT : Gravity.RIGHT);
            prayerDots.setLayoutParams(dlp);
        }
    }

    // ---- helpers (same look as the YouTube window) ----

    private TextView text(Context c, String raw, float size, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setText(raw == null ? "" : raw);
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

    private void shrinkScaled(TextView v, float min, float max, float k) {
        float mn = min * k * s, mx = max * k * s;
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                v.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1, (int) mn), Math.max(2, (int) mx), 1, TypedValue.COMPLEX_UNIT_PX);
            } catch (Throwable ignored) { }
        } else {
            v.setTextSize(TypedValue.COMPLEX_UNIT_PX, mx);
        }
    }

    private GradientDrawable bg(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(r * s);
        return d;
    }

    private Bitmap asset(Context c, String name) {
        try {
            InputStream in = c.getAssets().open("ic/" + name + ".png");
            Bitmap b = BitmapFactory.decodeStream(in);
            in.close();
            return b;
        } catch (Throwable e) { return null; }
    }
}
