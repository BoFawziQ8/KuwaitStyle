package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Adorno de la celda «خانة التلاوة»: sello de ocho puntas en esmeralda con filo dorado, un mushaf abierto
 * en el centro y el anillo de avance de la sura alrededor. Mientras suena, el borde respira y el punto del
 * avance brilla; mientras carga, el anillo gira. Todo se dibuja a mano en onDraw.
 */
final class TilawaArt extends View {
    private static final int GOLD = 0xFFEFD08D, GOLD_SOFT = 0xFFE7C684, INK = 0xFF0A2C25;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path star = new Path(), pages = new Path(), lines = new Path();
    private final RectF arcBox = new RectF();
    private Shader starShader;
    private int builtW = -1, builtH = -1;
    private float progress = -1f;
    private boolean playing;

    TilawaArt(Context c) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        halo.setStyle(Paint.Style.STROKE);
    }

    /** Avance de la sura (0..1); -1 = sin duración. */
    void setProgress(float p) {
        if (Math.abs(p - progress) < 0.002f) return;
        progress = p;
        invalidate();
    }

    void setPlaying(boolean on) {
        if (playing == on) return;
        playing = on;
        invalidate();
    }

    private static int al(int color, float a) {
        int v = Math.max(0, Math.min(255, Math.round(a * 255f)));
        return (color & 0x00FFFFFF) | (v << 24);
    }

    private void build(float cx, float cy, float R) {
        star.reset();
        for (int i = 0; i < 16; i++) {
            double ang = Math.toRadians(-90 + i * 22.5);
            float r = R * ((i % 2 == 0) ? 1f : 0.7654f);
            float x = cx + (float) Math.cos(ang) * r, y = cy + (float) Math.sin(ang) * r;
            if (i == 0) star.moveTo(x, y); else star.lineTo(x, y);
        }
        star.close();
        starShader = new LinearGradient(cx - R, cy - R, cx + R, cy + R,
                new int[]{0xFF217660, 0xFF135342, 0xFF0A332A}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f, cy = h / 2f;
        float R = Math.min(w, h) * 0.455f;
        float u = Math.max(0.55f, R / 44f);
        float pulse = playing ? 0.5f + 0.5f * (float) Math.sin(System.nanoTime() / 1000000.0 * 0.0042) : 0f;

        // halo que respira alrededor del sello mientras suena
        if (playing) {
            for (int i = 0; i < 3; i++) {
                halo.setStrokeWidth(R * (0.045f + 0.035f * i));
                halo.setColor(al(GOLD, (0.20f - 0.05f * i) * (0.45f + 0.55f * pulse)));
                c.drawCircle(cx, cy, R * (1.0f + 0.045f * i) + pulse * R * 0.022f * (i + 1), halo);
            }
        }

        c.save();
        float sc = 1f + 0.018f * pulse;
        c.translate(cx, cy);
        c.scale(sc, sc);
        c.translate(-cx, -cy);

        if (builtW != (int) w || builtH != (int) h) {
            builtW = (int) w; builtH = (int) h;
            build(cx, cy, R);
        }

        // sello de ocho puntas
        fill.setShader(starShader);
        fill.setAlpha(255);
        c.drawPath(star, fill);
        fill.setShader(null);
        stroke.setColor(al(GOLD_SOFT, 0.92f));
        stroke.setStrokeWidth(1.5f * u);
        c.drawPath(star, stroke);

        // medallón interior
        float rm = R * 0.60f;
        fill.setColor(0xFF07261F);
        fill.setAlpha(255);
        c.drawCircle(cx, cy, rm, fill);
        stroke.setColor(al(GOLD_SOFT, 0.85f));
        stroke.setStrokeWidth(1.3f * u);
        c.drawCircle(cx, cy, rm, stroke);
        stroke.setColor(al(GOLD, 0.28f));
        stroke.setStrokeWidth(Math.max(1f, 0.8f * u));
        c.drawCircle(cx, cy, rm * 0.90f, stroke);

        // mushaf abierto
        float b = rm * 1.04f, bh = rm * 0.64f;
        pages.reset();
        pages.moveTo(cx, cy - bh * 0.36f);
        pages.quadTo(cx - b * 0.24f, cy - bh * 0.56f, cx - b * 0.50f, cy - bh * 0.40f);
        pages.lineTo(cx - b * 0.50f, cy + bh * 0.40f);
        pages.quadTo(cx - b * 0.24f, cy + bh * 0.28f, cx, cy + bh * 0.46f);
        pages.close();
        pages.moveTo(cx, cy - bh * 0.36f);
        pages.quadTo(cx + b * 0.24f, cy - bh * 0.56f, cx + b * 0.50f, cy - bh * 0.40f);
        pages.lineTo(cx + b * 0.50f, cy + bh * 0.40f);
        pages.quadTo(cx + b * 0.24f, cy + bh * 0.28f, cx, cy + bh * 0.46f);
        pages.close();
        fill.setColor(GOLD);
        fill.setAlpha(242);
        c.drawPath(pages, fill);
        lines.reset();
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 3; k++) {
                float y = cy - bh * 0.16f + k * bh * 0.20f;
                lines.moveTo(cx + side * b * 0.11f, y);
                lines.lineTo(cx + side * b * 0.40f, y);
            }
        }
        stroke.setColor(al(INK, 0.78f));
        stroke.setStrokeWidth(Math.max(0.9f, 0.9f * u));
        c.drawPath(lines, stroke);
        stroke.setColor(al(INK, 0.90f));
        stroke.setStrokeWidth(Math.max(1f, 1.0f * u));
        c.drawLine(cx, cy - bh * 0.34f, cx, cy + bh * 0.44f, stroke);

        // anillo de avance de la sura
        float rp = R * 0.705f;
        float sw = Math.max(1.8f, R * 0.052f);
        arcBox.set(cx - rp, cy - rp, cx + rp, cy + rp);
        stroke.setStrokeWidth(sw);
        stroke.setColor(al(0xFFF7EEDB, 0.20f));
        c.drawArc(arcBox, 0f, 360f, false, stroke);
        if (progress >= 0f) {
            float p = Math.max(0f, Math.min(1f, progress));
            if (p > 0.001f) {
                stroke.setColor(0xFFF4D993);
                c.drawArc(arcBox, -90f, p * 360f, false, stroke);
            }
            double ang = Math.toRadians(-90 + p * 360.0);
            float tx = cx + (float) Math.cos(ang) * rp, ty = cy + (float) Math.sin(ang) * rp;
            if (playing) {
                fill.setColor(al(0xFFF4D993, 0.30f + 0.25f * pulse));
                c.drawCircle(tx, ty, sw * (1.4f + 0.5f * pulse), fill);
            }
            fill.setColor(0xFFFFF6DC);
            c.drawCircle(tx, ty, sw * 0.78f, fill);
        } else if (playing) {
            // cargando: un tramo dorado da vueltas al anillo
            stroke.setColor(0xFFF4D993);
            c.drawArc(arcBox, (System.nanoTime() / 1000000.0f * 0.22f) % 360f, 64f, false, stroke);
        }
        c.restore();
        if (playing) postInvalidateOnAnimation();
    }
}
