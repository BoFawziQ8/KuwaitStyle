package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/**
 * 1.0.9: anillo del contador de la iqama (con el nombre de la mezquita encima, en el cuadro).
 * Dibuja el avance del tiempo entre la iqama anterior y la siguiente, con la cuenta atrás dentro.
 */
final class RingView extends View {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF oval = new RectF();
    private float progress;
    private String text = "--:--:--";

    RingView(Context c) {
        super(c);
        bg.setStyle(Paint.Style.STROKE);
        fg.setStyle(Paint.Style.STROKE);
        fg.setStrokeCap(Paint.Cap.ROUND);
        tx.setTextAlign(Paint.Align.CENTER);
        tx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    void setColors(int accent, int track) { fg.setColor(accent); bg.setColor(track); invalidate(); }

    void setTextColor(int c) { tx.setColor(c); invalidate(); }

    void setTextSizePx(float px) { tx.setTextSize(px); invalidate(); }

    /** 0..1: parte ya pasada entre la iqama anterior y la próxima. */
    void setProgress(float p) {
        p = p < 0 ? 0 : p > 1 ? 1 : p;
        if (Math.abs(p - progress) > 0.002f) { progress = p; invalidate(); }
    }

    void setCenter(String s) {
        if (s == null || s.equals(text)) return;
        text = s;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float sw = Math.max(2f, Math.min(w, h) * 0.065f);
        fg.setStrokeWidth(sw);
        bg.setStrokeWidth(sw);
        float pad = sw / 2f + 1f;
        oval.set(pad, pad, w - pad, h - pad);
        c.drawArc(oval, 0f, 360f, false, bg);
        if (progress > 0f) c.drawArc(oval, -90f, 360f * progress, false, fg);
        float cy = h / 2f - (tx.descent() + tx.ascent()) / 2f;
        c.drawText(text, w / 2f, cy, tx);
    }
}
