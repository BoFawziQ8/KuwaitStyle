package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Carátula circular con anillo de progreso (estilo de la referencia). */
public class PlayerArt extends View {
    private final float s;
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint prog = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private Bitmap bitmap, placeholder;
    private float progress = -1f; // -1 = sin duración
    /** Tema Aurora: carátula cuadrada con esquinas redondas y el avance alrededor, con la misma forma. */
    private boolean square;
    private final android.graphics.Path sqPath = new android.graphics.Path(), sqSeg = new android.graphics.Path();
    private final float[] sqPos = new float[2];
    private float sqW, sqH;

    public PlayerArt(Context c, float scale, Bitmap placeholderIcon) {
        super(c);
        s = scale;
        placeholder = placeholderIcon;
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(Main.BTN);
        ring.setStrokeWidth(4 * s);
        prog.setStyle(Paint.Style.STROKE);
        prog.setColor(Main.RED);
        prog.setStrokeWidth(4 * s);
        prog.setStrokeCap(Paint.Cap.ROUND);
        knob.setColor(Main.RED);
        bg.setColor(Main.INNER);
    }

    /** Tema Faro: carátula cuadrada con esquinas redondas que llena la vista, sin anillo (el avance va aparte). */
    private boolean tile;
    void setTile(int fill) {
        tile = true;
        bg.setColor(fill);
        invalidate();
    }

    /** OTIS Style: sin carátula, una onda viva (degradado turquesa → dorado) que se mueve mientras suena. */
    private boolean sampleArt, sampleOn;
    private final Paint smpBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smpGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smpCore = new Paint(Paint.ANTI_ALIAS_FLAG);
    void setSampleArt(boolean on) {
        sampleArt = on;
        invalidate();
    }
    void setSampleOn(boolean on) {
        if (sampleOn != on) {
            sampleOn = on;
            invalidate();
        }
    }

    private void drawSample(Canvas c, float side, float k) {
        boolean light = Main.LIGHT;
        float l = box.left, t = box.top, r = box.right, b = box.bottom;
        smpBg.setShader(new LinearGradient(l, t, r, b,
            light ? new int[]{0xFF2AA7BC, 0xFF1B6C8C, 0xFF17405E, 0xFFB98A47} : new int[]{0xFF1FA3B8, 0xFF0F5876, 0xFF0B2B46, 0xFFC08C48},
            new float[]{0f, 0.36f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, k, k, smpBg);
        smpBg.setShader(new RadialGradient(l + (r - l) * 0.22f, t + (b - t) * 0.18f, side * 0.75f, new int[]{0x66A8F0FF, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, k, k, smpBg);
        smpBg.setShader(new RadialGradient(l + (r - l) * 0.86f, t + (b - t) * 0.62f, side * 0.62f, new int[]{0x77FFD98A, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, k, k, smpBg);
        smpBg.setShader(null);
        float cy = box.centerY() + side * 0.02f;
        smpCore.setStyle(Paint.Style.STROKE);
        smpCore.setStrokeCap(Paint.Cap.ROUND);
        smpCore.setStrokeWidth(Math.max(1f, side * 0.006f));
        smpCore.setColor(0x66FFE7B0);
        c.drawLine(l + side * 0.14f, cy, l + side * 0.86f, cy, smpCore);
        float[] hs = {0.10f, 0.20f, 0.33f, 0.18f, 0.26f, 0.13f, 0.07f};
        float step = side * 0.085f, bw = side * 0.030f;
        float x0 = box.centerX() - step * (hs.length - 1) / 2f;
        double now = System.nanoTime() / 1000000.0;
        for (int i = 0; i < hs.length; i++) {
            float amp = 1f;
            if (sampleOn) {
                float a = (float) Math.abs(Math.sin(now * 0.0052 + i * 0.95));
                float b2 = (float) Math.abs(Math.sin(now * 0.0031 + i * 1.7 + 0.6));
                amp = 0.35f + 0.95f * (0.6f * a + 0.4f * b2);
            }
            float bh = Math.max(2f, hs[i] * side * amp);
            float x = x0 + i * step;
            smpGlow.setStyle(Paint.Style.STROKE);
            smpGlow.setStrokeCap(Paint.Cap.ROUND);
            smpGlow.setStrokeWidth(bw * 2.4f);
            smpGlow.setColor(0x33FFE7B0);
            c.drawLine(x, cy - bh, x, cy + bh, smpGlow);
            smpCore.setStrokeWidth(bw);
            smpCore.setColor(i == 2 || i == 4 ? 0xFFFBE7B4 : 0xFFE9C680);
            c.drawLine(x, cy - bh, x, cy + bh, smpCore);
        }
        if (sampleOn) postInvalidateOnAnimation();
    }

    private void drawTile(Canvas c, float w, float h) {
        float side = Math.min(w, h), k = side * 0.18f;
        box.set((w - side) / 2, (h - side) / 2, (w + side) / 2, (h + side) / 2);
        if (bitmap != null && !bitmap.isRecycled()) {
            BitmapShader sh = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float scale = Math.max(box.width() / bitmap.getWidth(), box.height() / bitmap.getHeight());
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(box.centerX() - bitmap.getWidth() * scale / 2f, box.centerY() - bitmap.getHeight() * scale / 2f);
            sh.setLocalMatrix(m);
            art.setShader(sh);
            c.drawRoundRect(box, k, k, art);
        } else if (sampleArt) {
            drawSample(c, side, k);
        } else {
            c.drawRoundRect(box, k, k, bg);
            if (placeholder != null && !viz) {
                float sz = box.width() * 0.46f;
                RectF d = new RectF(box.centerX() - sz / 2, box.centerY() - sz / 2, box.centerX() + sz / 2, box.centerY() + sz / 2);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                p.setAlpha(150);
                if (Main.LIGHT) p.setColorFilter(new android.graphics.PorterDuffColorFilter(Main.MUTED, android.graphics.PorterDuff.Mode.SRC_IN));
                c.drawBitmap(placeholder, null, d, p);
            }
        }
    }

    /** Sport Cockpit: carátula redonda que llena la vista, con un resplandor del acento alrededor (sin anillo). */
    private boolean disc;
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int glowColor;
    private float glowR = -1;
    void setDisc(int fill, int glowCol) {
        disc = true;
        bg.setColor(fill);
        glowColor = glowCol;
        glowR = -1;
        invalidate();
    }

    private void drawDisc(Canvas c, float w, float h) {
        float cx = w / 2f, cy = h / 2f, R = Math.min(w, h) / 2f, ra = R * 0.80f;
        // resplandor con trazos cada vez más anchos y tenues (sin degradado: el emulador de Android 14 dibuja rayas
        // con los radiales que no empiezan en el centro y se ha llegado a caer)
        glow.setShader(null);
        glow.setStyle(Paint.Style.STROKE);
        float band = R - ra;
        for (int i = 0; i < 4; i++) {
            float wdt = band * (0.35f + 0.22f * i);
            glow.setStrokeWidth(wdt);
            glow.setColor(Aurora.a(glowColor, 0.30f - 0.065f * i));
            c.drawCircle(cx, cy, ra + wdt / 2, glow);
        }
        glow.setStyle(Paint.Style.FILL);
        if (bitmap != null && !bitmap.isRecycled()) {
            BitmapShader sh = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float scale = Math.max(2 * ra / bitmap.getWidth(), 2 * ra / bitmap.getHeight());
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(cx - bitmap.getWidth() * scale / 2f, cy - bitmap.getHeight() * scale / 2f);
            sh.setLocalMatrix(m);
            art.setShader(sh);
            c.drawCircle(cx, cy, ra, art);
        } else {
            c.drawCircle(cx, cy, ra, bg);
            if (placeholder != null && !viz) {
                float sz = ra * 0.8f;
                RectF d = new RectF(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                p.setAlpha(170);
                if (Main.LIGHT) p.setColorFilter(new android.graphics.PorterDuffColorFilter(Main.MUTED, android.graphics.PorterDuff.Mode.SRC_IN));
                c.drawBitmap(placeholder, null, d, p);
            }
        }
    }

    void setSquare(int track, int fill) {
        square = true;
        ring.setColor(track);
        bg.setColor(fill);
        invalidate();
    }

    public void setArt(Bitmap b) {
        bitmap = b;
        invalidate();
    }

    public void setProgress(float p) {
        progress = p;
        invalidate();
    }

    /** Visualizador (Radio 51): barras animadas en el centro; level 0 = quietas, 1 = emisión en directo. */
    protected boolean viz;
    protected float vizLevel;
    private final Paint vizP = new Paint(Paint.ANTI_ALIAS_FLAG);
    void setViz(boolean on, float level) {
        if (viz == on && vizLevel == level) return;
        viz = on;
        vizLevel = level;
        invalidate();
    }

    protected void drawViz(Canvas c, float w, float h) {
        float side = Math.min(w, h) * 0.44f;
        if (side <= 0) return;
        float cx = w / 2f, cy = h / 2f;
        int n = 5;
        float gap = side * 0.12f;
        float bw = (side - gap * (n - 1)) / n;
        float lvl = Math.max(0f, Math.min(1f, vizLevel));
        long t = System.nanoTime() / 1000000L;
        vizP.setStyle(Paint.Style.FILL);
        vizP.setColor(Main.RED);
        RectF b = new RectF();
        for (int i = 0; i < n; i++) {
            float ph = i * 1.7f;
            float wave = 0.55f + 0.45f * (float) Math.sin(t * 0.006f + ph) * (float) Math.sin(t * 0.0023f + ph * 2.1f);
            float v = lvl <= 0f ? 0.12f : Math.max(0.14f, wave) * (0.45f + 0.55f * lvl);
            float bh = side * Math.max(0.08f, Math.min(1f, v));
            float x = cx - side / 2f + i * (bw + gap);
            b.set(x, cy - bh / 2f, x + bw, cy + bh / 2f);
            c.drawRoundRect(b, bw * 0.35f, bw * 0.35f, vizP);
        }
        if (lvl > 0f) postInvalidateOnAnimation();
    }

    /** Contorno redondeado que empieza arriba al centro y va en el sentido del reloj (para medir el avance). */
    private void buildSquarePath(float l, float t, float r, float b, float k) {
        android.graphics.Path p = sqPath;
        p.reset();
        float cx = (l + r) / 2;
        p.moveTo(cx, t);
        p.lineTo(r - k, t);
        p.arcTo(new RectF(r - 2 * k, t, r, t + 2 * k), -90, 90);
        p.lineTo(r, b - k);
        p.arcTo(new RectF(r - 2 * k, b - 2 * k, r, b), 0, 90);
        p.lineTo(l + k, b);
        p.arcTo(new RectF(l, b - 2 * k, l + 2 * k, b), 90, 90);
        p.lineTo(l, t + k);
        p.arcTo(new RectF(l, t, l + 2 * k, t + 2 * k), 180, 90);
        p.lineTo(cx, t);
    }

    private void drawSquare(Canvas c, float w, float h) {
        // margen = radio del puntito + un poco: así el puntito del avance nunca se corta en el borde de la vista
        float in = 5.5f * s;
        float side = Math.min(w, h), l = (w - side) / 2 + in, t = (h - side) / 2 + in;
        float r = l + side - 2 * in, b = t + side - 2 * in, k = side * 0.22f;
        if (w != sqW || h != sqH) { buildSquarePath(l, t, r, b, k); sqW = w; sqH = h; }
        ring.setStrokeWidth(3 * s);
        prog.setStrokeWidth(3 * s);
        c.drawPath(sqPath, ring);
        if (progress >= 0) {
            android.graphics.PathMeasure pm = new android.graphics.PathMeasure(sqPath, false);
            float len = pm.getLength() * Math.max(0f, Math.min(1f, progress));
            sqSeg.reset();
            pm.getSegment(0, len, sqSeg, true);
            sqSeg.rLineTo(0, 0);   // Android 4.4 y antes: sin esto el tramo no se dibuja
            c.drawPath(sqSeg, prog);
            if (pm.getPosTan(len, sqPos, null)) c.drawCircle(sqPos[0], sqPos[1], 4f * s, knob);
        }
        float g = 6 * s, ik = Math.max(2 * s, k - g);
        box.set(l + g, t + g, r - g, b - g);
        if (bitmap != null && !bitmap.isRecycled()) {
            BitmapShader sh = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float scale = Math.max(box.width() / bitmap.getWidth(), box.height() / bitmap.getHeight());
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(box.centerX() - bitmap.getWidth() * scale / 2f, box.centerY() - bitmap.getHeight() * scale / 2f);
            sh.setLocalMatrix(m);
            art.setShader(sh);
            c.drawRoundRect(box, ik, ik, art);
        } else {
            c.drawRoundRect(box, ik, ik, bg);
            if (placeholder != null && !viz) {
                float sz = box.width() * 0.4f;
                RectF d = new RectF(box.centerX() - sz / 2, box.centerY() - sz / 2, box.centerX() + sz / 2, box.centerY() + sz / 2);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                p.setAlpha(150);
                if (Main.LIGHT) p.setColorFilter(new android.graphics.PorterDuffColorFilter(Main.MUTED, android.graphics.PorterDuff.Mode.SRC_IN));
                c.drawBitmap(placeholder, null, d, p);
            }
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (disc) drawDisc(c, w, h);
        else if (tile) drawTile(c, w, h);
        else if (square) drawSquare(c, w, h);
        else drawRound(c, w, h);
        if (viz && !sampleArt) drawViz(c, w, h);
    }

    private void drawRound(Canvas c, float w, float h) {
        float cx = w / 2f, cy = h / 2f;
        float rr = Math.min(w, h) / 2f - 8 * s;      // radio del anillo
        float ra = rr - 12 * s;                       // radio de la carátula

        box.set(cx - rr, cy - rr, cx + rr, cy + rr);
        c.drawCircle(cx, cy, rr, ring);
        if (progress >= 0) {
            float sweep = Math.max(0f, Math.min(1f, progress)) * 360f;
            c.drawArc(box, -90f, sweep, false, prog);
            double a = Math.toRadians(-90f + sweep);
            c.drawCircle(cx + (float) (rr * Math.cos(a)), cy + (float) (rr * Math.sin(a)), 6 * s, knob);
        }

        if (bitmap != null && !bitmap.isRecycled()) {
            BitmapShader sh = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float scale = Math.max(2 * ra / bitmap.getWidth(), 2 * ra / bitmap.getHeight());
            Matrix m = new Matrix();
            m.setScale(scale, scale);
            m.postTranslate(cx - bitmap.getWidth() * scale / 2f, cy - bitmap.getHeight() * scale / 2f);
            sh.setLocalMatrix(m);
            art.setShader(sh);
            c.drawCircle(cx, cy, ra, art);
        } else {
            c.drawCircle(cx, cy, ra, bg);
            if (placeholder != null && !viz) {
                float sz = ra * 0.8f;
                RectF d = new RectF(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                p.setAlpha(150);
                if (Main.LIGHT) p.setColorFilter(new android.graphics.PorterDuffColorFilter(Main.MUTED, android.graphics.PorterDuff.Mode.SRC_IN));
                c.drawBitmap(placeholder, null, d, p);
            }
        }
    }
}
