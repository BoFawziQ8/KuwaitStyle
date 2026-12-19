package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** 1.0.16: barra de cuenta atrás hasta la próxima iqama; se vacía a medida que pasa el tiempo. */
final class IqamaBar extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float progress;
    private boolean rtl;

    IqamaBar(Context c) {
        super(c);
        track.setStyle(Paint.Style.FILL);
        fill.setStyle(Paint.Style.FILL);
    }

    /** La app no declara supportsRtl: getLayoutDirection() siempre diría LTR, así que se indica a mano. */
    void setRtl(boolean r) {
        if (rtl != r) { rtl = r; invalidate(); }
    }

    void setColors(int accent, int trackColor) {
        fill.setColor(accent);
        track.setColor(trackColor);
        invalidate();
    }

    /** 0..1: parte ya pasada entre la iqama anterior y la próxima; el relleno muestra lo que falta. */
    void setProgress(float p) {
        p = p < 0 ? 0 : p > 1 ? 1 : p;
        if (Math.abs(p - progress) > 0.001f) { progress = p; invalidate(); }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float rad = h / 2f;
        rect.set(0, 0, w, h);
        c.drawRoundRect(rect, rad, rad, track);
        float fw = w * (1f - progress);
        if (fw > 0.5f) {
            if (rtl) rect.set(w - fw, 0, w, h);
            else rect.set(0, 0, fw, h);
            c.drawRoundRect(rect, rad, rad, fill);
        }
    }
}
