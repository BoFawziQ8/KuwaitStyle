package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/**
 * 1.0.40: mini-mapa de la ventanita flotante que imita el PiP de Google Maps. Se dibuja a mano (no es un mapa real):
 * fondo claro, calles menores, avenida con la ruta morada, la flecha azul de posición y la etiqueta de la calle que
 * llega en la indicación de la navegación. Todo se calcula como fracción del ancho para que escale con la ventana.
 */
final class GmPipMap extends View {
    private static final int BG = 0xFFFAFAF8, ROAD = 0xFFFFFFFF, CASE = 0xFFD9DFE9, ROUTE = 0xFF4610FB, REDGE = 0xFF1D0A6E,
            PUCK = 0xFF2E6FF2, LABEL = 0xFF48566F, HALO = 0xFFF6F7FA;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private String label = "";

    GmPipMap(Context c) {
        super(c);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    void setLabel(String l) {
        String s = l == null ? "" : l;
        if (s.equals(label)) return;
        label = s;
        invalidate();
    }

    private void minor(Canvas c, float w, float h) {
        path.reset();
        // calle de arriba (donde flota la etiqueta), ligeramente inclinada
        path.moveTo(-0.05f * w, 0.135f * h);
        path.lineTo(1.05f * w, 0.095f * h);
        // manzanas de la izquierda
        path.moveTo(0.10f * w, 0.34f * h); path.lineTo(0.30f * w, 0.34f * h); path.lineTo(0.30f * w, 0.60f * h); path.lineTo(0.04f * w, 0.60f * h);
        path.moveTo(0.13f * w, 0.60f * h); path.lineTo(0.13f * w, 0.86f * h); path.lineTo(0.33f * w, 0.86f * h);
        path.moveTo(-0.05f * w, 0.93f * h); path.lineTo(0.33f * w, 0.93f * h);
        // manzanas de la derecha
        path.moveTo(0.72f * w, 0.28f * h); path.lineTo(0.72f * w, 0.58f * h); path.lineTo(0.96f * w, 0.58f * h);
        path.moveTo(0.72f * w, 0.28f * h); path.lineTo(0.97f * w, 0.24f * h);
        path.moveTo(0.80f * w, 0.02f * h); path.lineTo(0.99f * w, 0.21f * h);
        path.moveTo(0.68f * w, 0.82f * h); path.lineTo(0.68f * w, 1.05f * h);
        path.moveTo(0.68f * w, 0.82f * h); path.lineTo(0.94f * w, 0.82f * h); path.lineTo(0.94f * w, 1.05f * h);
        path.moveTo(0.68f * w, 0.45f * h); path.lineTo(0.95f * w, 0.45f * h);
        c.drawPath(path, p);
    }

    private void avenue(Canvas c, float w, float h) {
        path.reset();
        // horizontal que cruza donde está la flecha azul
        path.moveTo(-0.05f * w, 0.745f * h);
        path.lineTo(1.05f * w, 0.725f * h);
        // avenida de la ruta: sube desde abajo y se inclina a la izquierda
        path.moveTo(0.545f * w, 1.08f * h);
        path.lineTo(0.535f * w, 0.735f * h);
        path.quadTo(0.525f * w, 0.48f * h, 0.445f * w, -0.10f * h);
        c.drawPath(path, p);
    }

    private void route(Canvas c, float w, float h) {
        path.reset();
        path.moveTo(0.545f * w, 1.08f * h);
        path.lineTo(0.535f * w, 0.735f * h);
        path.quadTo(0.525f * w, 0.48f * h, 0.445f * w, -0.10f * h);
        c.drawPath(path, p);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w < 8 || h < 8) return;
        c.drawColor(BG);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        // 1) calles menores: borde gris y relleno blanco
        p.setStyle(Paint.Style.STROKE);
        p.setColor(CASE); p.setStrokeWidth(w * 0.058f); minor(c, w, h);
        p.setColor(ROAD); p.setStrokeWidth(w * 0.042f); minor(c, w, h);

        // 2) avenidas: borde, relleno blanco y encima la ruta morada
        p.setColor(CASE); p.setStrokeWidth(w * 0.108f); avenue(c, w, h);
        p.setColor(ROAD); p.setStrokeWidth(w * 0.086f); avenue(c, w, h);
        p.setColor(REDGE); p.setStrokeWidth(w * 0.094f); route(c, w, h);
        p.setColor(ROUTE); p.setStrokeWidth(w * 0.060f); route(c, w, h);

        // 3) etiqueta de la calle (con halo claro como Google)
        if (label.length() > 0) {
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            float ts = w * 0.098f;
            p.setTextSize(ts);
            float tw = p.measureText(label);
            if (tw > w * 0.76f) {
                ts = Math.max(w * 0.06f, ts * (w * 0.76f) / tw);
                p.setTextSize(ts);
            }
            float lx = w * 0.5f, ly = h * 0.185f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(w * 0.026f);
            p.setColor(HALO); c.drawText(label, lx, ly, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(LABEL); c.drawText(label, lx, ly, p);
            p.setTextAlign(Paint.Align.LEFT);
        }

        // 4) flecha azul de la ruta dentro de un halo blanco, en el cruce
        float cx = w * 0.535f, cy = h * 0.735f, r = w * 0.100f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF); c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, w * 0.008f));
        p.setColor(0xFFE1E6EE); c.drawCircle(cx, cy, r, p);
        float a = w * 0.072f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(PUCK);
        path.reset();
        path.moveTo(cx, cy - a * 1.30f);
        path.lineTo(cx + a, cy + a * 0.95f);
        path.lineTo(cx, cy + a * 0.42f);
        path.lineTo(cx - a, cy + a * 0.95f);
        path.close();
        c.drawPath(path, p);
    }
}
