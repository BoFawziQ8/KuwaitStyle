package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Tema «Punisher» (بنشر): mapa nocturno azul marino a pantalla completa con viñeta, tarjetas de vidrio oscuro con
 * bordes dorados finos, velocímetro redondo con aro dorado, tarjeta de oraciones con la mezquita y la próxima oración
 * en dorado, tarjeta de reloj y clima, reproductor con forma de onda dorada y volumen, riel de mapa y barra inferior.
 */
final class Punisher {
    private Punisher() { }

    static final String ID = "pun";

    static int gold(boolean l) { return l ? 0xFFA5791F : 0xFFE3BE72; }
    static int goldHi(boolean l) { return l ? 0xFFC79B3E : 0xFFF7E2B0; }
    static int goldDeep(boolean l) { return l ? 0xFF8A6218 : 0xFF9A6E2A; }
    static int amber(boolean l) { return l ? 0xFFB0691E : 0xFFE9A23F; }
    static int green(boolean l) { return l ? 0xFF1E9E6E : 0xFF6FE0A0; }
    static int red(boolean l) { return l ? 0xFFDA2A3A : 0xFFFF4A55; }
    static int txt(boolean l) { return l ? 0xFF141B2A : 0xFFF5F7FB; }
    static int mut(boolean l) { return l ? 0xFF5D6B82 : 0xFF8B98AE; }
    static int soft(boolean l) { return l ? 0xFF34435C : 0xFFC3CCDB; }
    static int base(boolean l) { return l ? 0xFFEAEFF6 : 0xFF050A13; }
    static int glass(boolean l) { return l ? 0xF2FFFFFF : 0xF00D1626; }
    static int glassEdge(boolean l) { return l ? 0x3D9C7B38 : 0x40C8B27E; }
    static int pill(boolean l) { return l ? 0xFFFFFFFF : 0xF00D1626; }
    static int pillEdge(boolean l) { return l ? 0x459C7B38 : 0x52C8B27E; }
    static int pillIcon(boolean l) { return l ? 0xFF34435C : 0xFFEAD9B0; }
    static int softCol(boolean l) { return l ? 0x141B2436 : 0x1FFFFFFF; }
    static float mapAlpha(boolean l) { return l ? 0.98f : 1f; }
    static int grain(boolean l) { return l ? 3 : 5; }

    private static int mix(int c1, int c2, float t) {
        float u = 1f - t;
        int r = Math.round(((c1 >> 16) & 255) * u + ((c2 >> 16) & 255) * t);
        int g = Math.round(((c1 >> 8) & 255) * u + ((c2 >> 8) & 255) * t);
        int b = Math.round((c1 & 255) * u + (c2 & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Filtro del mapa: azul noche profundo (oscuro) o azul suave (claro). */
    static ColorMatrixColorFilter mapTone(boolean l) {
        ColorMatrix m = new ColorMatrix();
        if (l) {
            m.setSaturation(0.55f);
            ColorMatrix t = new ColorMatrix();
            t.setScale(0.98f, 1.0f, 1.03f, 1f);
            m.postConcat(t);
        } else {
            m.setSaturation(0f);
            ColorMatrix inv = new ColorMatrix(new float[]{
                -0.072f, -0.072f, -0.072f, 0, 68,
                -0.090f, -0.090f, -0.090f, 0, 92,
                -0.114f, -0.114f, -0.114f, 0, 132,
                0, 0, 0, 1, 0});
            m.postConcat(inv);
        }
        return new ColorMatrixColorFilter(m);
    }

    /** Fondo: azul marino profundo con resplandor dorado arriba a la derecha y azul a la izquierda; en claro, perla. */
    static void paint(Canvas c, float w, float h, boolean light, int accent) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        if (light) {
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFFF6F8FC, 0xFFECF0F7, 0xFFDFE6F0}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.84f, h * 0.22f, w * 0.42f, new int[]{0x22D4A84A, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.12f, h * 0.6f, w * 0.36f, new int[]{0x1A3B6FB8, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            return;
        }
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF0C1626, 0xFF081120, 0xFF050B16, 0xFF03070E}, new float[]{0f, 0.35f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.84f, h * 0.20f, w * 0.40f, new int[]{0x30E0B866, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.10f, h * 0.55f, w * 0.34f, new int[]{0x382A6FB8, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
    }

    static GradientDrawable box(float radPx, float strokePx, boolean light, int top, int bot) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bot});
        d.setCornerRadius(radPx);
        if (strokePx > 0) d.setStroke(Math.max(1, Math.round(strokePx)), pillEdge(light));
        return d;
    }

    // ── tarjeta de vidrio azul noche con borde dorado ──

    static final class Card extends Drawable {
        private final float rad, m, k;
        private final boolean light;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final RectF box = new RectF(), rr = new RectF();

        Card(Context c, boolean light, float radPx, float marginPx, float scale) {
            this.light = light;
            rad = radPx;
            m = marginPx;
            k = scale;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            box.set(b.left + m, b.top + m, b.right - m, b.bottom - m);
            if (box.width() <= 0 || box.height() <= 0) return;
            p.setStyle(Paint.Style.FILL);
            if (!light) {
                p.setShader(null);
                p.setColor(0x88020308);
                rr.set(box);
                rr.offset(0, 2 * k);
                c.drawRoundRect(rr, rad, rad, p);
            }
            p.setAlpha(255);
            p.setShader(new LinearGradient(0, box.top, 0, box.bottom,
                light ? new int[]{0xFFFFFFFF, 0xFFF7FAFE, 0xFFECF1F8}
                      : new int[]{0xFA101B2D, 0xF80C1524, 0xF808111D},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, rad, rad, p);
            p.setShader(null);
            // brillo superior
            p.setStyle(Paint.Style.STROKE);
            rr.set(box);
            rr.inset(Math.max(1f, 1.1f * k), Math.max(1f, 1.1f * k));
            p.setStrokeWidth(Math.max(1f, 1.1f * k));
            p.setColor(light ? 0xCCFFFFFF : 0x24FFF2D0);
            c.drawRoundRect(rr, Math.max(1f, rad - 1.1f * k), Math.max(1f, rad - 1.1f * k), p);
            // halo dorado tenue
            p.setStrokeWidth(5 * k);
            p.setColor(Aurora.a(gold(light), light ? 0.07f : 0.08f));
            rr.set(box);
            rr.inset(-2.4f * k, -2.4f * k);
            c.drawRoundRect(rr, rad + 2.4f * k, rad + 2.4f * k, p);
            // borde dorado nítido
            p.setStrokeWidth(Math.max(1.1f * k, 1.25f * k));
            p.setColor(glassEdge(light));
            c.drawRoundRect(box, rad, rad, p);
        }

        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Oscurecido suave arriba y abajo sobre el mapa a pantalla completa (no intercepta toques). */
    static final class Vignette extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean light;

        Vignette(Context c, boolean light) {
            super(c);
            this.light = light;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            p.setShader(new LinearGradient(0, 0, 0, h * 0.16f,
                light ? new int[]{0x550B1830, 0x000B1830} : new int[]{0xCC040914, 0x00040914},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.16f, p);
            p.setShader(new LinearGradient(0, h * 0.78f, 0, h,
                new int[]{0x00040914, light ? 0x88081324 : 0xE603070D}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, h * 0.78f, w, h, p);
            p.setShader(null);
        }
    }

    // ── velocímetro circular con aro dorado, coche y hojas verdes ──

    static final class Gauge extends View {
        private static final float START = 135f, SWEEP = 270f, TAU = 0.16f;
        private final float k;
        private boolean light, mph, ar;
        private boolean ok;
        private float target, val;
        private long lastT;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path car = new Path(), leaf = new Path();

        Gauge(Context c, float scale) {
            super(c);
            k = scale;
            tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        void setTheme(boolean light) { this.light = light; invalidate(); }
        void setUnit(boolean mph) { if (this.mph != mph) { this.mph = mph; invalidate(); } }
        void setArabic(boolean a) { if (ar != a) { ar = a; invalidate(); } }
        void setSpeed(float v, boolean hasFix) {
            boolean chg = ok != hasFix;
            ok = hasFix;
            float mx = mph ? 120f : 200f;
            float t = hasFix ? Math.max(0f, Math.min(mx, v)) : 0f;
            if (chg || Math.abs(t - target) > 0.01f || !hasFix) {
                target = t;
                if (lastT == 0) lastT = SystemClock.uptimeMillis() - 16;
                postInvalidateOnAnimation();
            }
        }

        private Shader arcShader(float cx, float cy, boolean glow) {
            int[] cols = {goldDeep(light), gold(light), goldHi(light), gold(light), goldDeep(light)};
            float[] pos = {0f, 0.30f, 0.55f, 0.80f, 1f};
            if (glow) for (int i = 0; i < cols.length; i++) cols[i] = (cols[i] & 0x00FFFFFF) | 0x5A000000;
            return new SweepGradient(cx, cy, cols, pos);
        }

        private void leafPath(float lx, float ly, float sgn, float R) {
            leaf.reset();
            leaf.moveTo(lx, ly);
            leaf.quadTo(lx + sgn * R * 0.10f, ly - R * 0.02f, lx + sgn * R * 0.13f, ly - R * 0.11f);
            leaf.quadTo(lx + sgn * R * 0.02f, ly - R * 0.09f, lx, ly);
            leaf.close();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            long now = SystemClock.uptimeMillis();
            if (lastT == 0) lastT = now - 16;
            float dt = Math.min(0.1f, (now - lastT) / 1000f);
            lastT = now;
            val += (target - val) * Math.min(1f, dt / TAU);
            if (Math.abs(target - val) > 0.12f) postInvalidateOnAnimation();
            else val = target;

            float R = Math.min(w, h) * 0.465f;
            float cx = w / 2f, cy = h / 2f;
            int txtCol = txt(light), mutCol = mut(light);
            // halo exterior dorado
            p.setShader(new RadialGradient(cx, cy, R * 1.14f,
                new int[]{light ? 0x14A5791F : 0x34C8A45A, 0x00000000}, new float[]{0.72f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * 1.14f, p);
            p.setShader(null);
            // cara
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, R * 0.985f,
                light ? new int[]{0xFFFBFCFE, 0xFFEEF2F8, 0xFFDCE4EF} : new int[]{0xFF16233A, 0xFF0C1524, 0xFF070D18},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * 0.985f, p);
            p.setShader(null);
            // aro fino exterior
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.1f * k, R * 0.015f));
            p.setColor(Aurora.a(gold(light), 0.55f));
            c.drawCircle(cx, cy, R * 0.965f, p);
            // marcas finas
            p.setStrokeCap(Paint.Cap.BUTT);
            for (int i = 0; i <= 36; i++) {
                float ang = START + (SWEEP * i / 36f);
                double a = Math.toRadians(ang);
                float r0 = R * 0.815f, r1 = R * (i % 3 == 0 ? 0.775f : 0.795f);
                p.setStrokeWidth(Math.max(1f * k, R * 0.008f));
                p.setColor(Aurora.a(gold(light), i % 3 == 0 ? 0.55f : 0.30f));
                c.drawLine(cx + (float) (r0 * Math.cos(a)), cy + (float) (r0 * Math.sin(a)),
                    cx + (float) (r1 * Math.cos(a)), cy + (float) (r1 * Math.sin(a)), p);
            }
            // aro dorado: pista + avance
            float ra = R * 0.885f, aw = R * 0.078f;
            r.set(cx - ra, cy - ra, cx + ra, cy + ra);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(light ? 0x33A5791F : 0x33C8B27E);
            p.setStrokeWidth(aw);
            c.drawArc(r, START, SWEEP, false, p);
            if (ok) {
                float mx = mph ? 120f : 200f;
                float sweep = SWEEP * (Math.max(0f, Math.min(mx, val)) / mx);
                if (sweep > 0.5f) {
                    p.setShader(arcShader(cx, cy, true));
                    p.setStrokeWidth(aw * 2.4f);
                    c.drawArc(r, START, sweep, false, p);
                    p.setShader(arcShader(cx, cy, false));
                    p.setStrokeWidth(aw);
                    c.drawArc(r, START, sweep, false, p);
                    p.setShader(null);
                }
            }
            // aro interior fino
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStrokeWidth(Math.max(1f * k, R * 0.011f));
            p.setColor(Aurora.a(gold(light), 0.45f));
            c.drawCircle(cx, cy, R * 0.70f, p);
            // número grande
            tp.setStyle(Paint.Style.FILL);
            tp.setTextAlign(Paint.Align.CENTER);
            String num = ok ? String.valueOf(Math.round(val)) : "--";
            tp.setTextSize(R * 0.42f);
            tp.setColor(txtCol);
            c.drawText(num, cx, cy - R * 0.08f - (tp.descent() + tp.ascent()) / 2f, tp);
            // unidad
            tp.setTextSize(R * 0.115f);
            tp.setColor(mutCol);
            c.drawText(mph ? "mph" : (ar ? "كم/س" : "km/h"), cx, cy + R * 0.15f - (tp.descent() + tp.ascent()) / 2f, tp);
            // coche con hojas verdes
            float by = cy + R * 0.455f, ry = cy + R * 0.335f, side = R * 0.215f;
            car.reset();
            car.moveTo(cx - side, by);
            car.lineTo(cx - side, by - R * 0.045f);
            car.quadTo(cx - side, by - R * 0.070f, cx - side * 0.78f, by - R * 0.078f);
            car.lineTo(cx - side * 0.62f, ry + R * 0.018f);
            car.quadTo(cx - side * 0.55f, ry, cx - side * 0.40f, ry);
            car.lineTo(cx + side * 0.40f, ry);
            car.quadTo(cx + side * 0.55f, ry, cx + side * 0.62f, ry + R * 0.018f);
            car.lineTo(cx + side * 0.78f, by - R * 0.078f);
            car.quadTo(cx + side, by - R * 0.070f, cx + side, by - R * 0.045f);
            car.lineTo(cx + side, by);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(1.4f * k, R * 0.020f));
            p.setColor(light ? 0xFF6B5A32 : 0xFFE3BE72);
            c.drawPath(car, p);
            // ruedas
            p.setStyle(Paint.Style.FILL);
            int wheelC = light ? 0xFF6B5A32 : 0xFFE3BE72;
            p.setColor(wheelC);
            c.drawCircle(cx - side * 0.55f, by, R * 0.030f, p);
            c.drawCircle(cx + side * 0.55f, by, R * 0.030f, p);
            // hojas
            p.setColor(green(light));
            leafPath(cx - side - R * 0.075f, by - R * 0.035f, -1f, R);
            c.drawPath(leaf, p);
            leafPath(cx + side + R * 0.075f, by - R * 0.035f, 1f, R);
            c.drawPath(leaf, p);
        }
    }

    // ── escudo circular con la bandera de Kuwait (marca de la cabecera) ──

    static final class Emblem extends View {
        private final float k;
        private boolean light;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path shield = new Path(), tail = new Path();

        Emblem(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
        }

        void setTheme(boolean l) { light = l; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float sz = Math.min(w, h);
            float cx = w / 2f, R = sz * 0.38f, cy = R + sz * 0.03f;
            // cola de pin
            tail.reset();
            tail.moveTo(cx - R * 0.34f, cy + R * 0.80f);
            tail.lineTo(cx + R * 0.34f, cy + R * 0.80f);
            tail.lineTo(cx, cy + R * 1.26f);
            tail.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(gold(light));
            c.drawPath(tail, p);
            // placa
            p.setShader(new RadialGradient(cx, cy, R,
                light ? new int[]{0xFFFFFFFF, 0xFFE6ECF5} : new int[]{0xFF1A2A42, 0xFF0A1322},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.3f * k, R * 0.075f));
            p.setColor(gold(light));
            c.drawCircle(cx, cy, R * 0.94f, p);
            // bandera dentro del escudo
            float fw = R * 0.50f, fh = R * 0.60f, fx = cx, fy = cy + R * 0.02f;
            shield.reset();
            shield.moveTo(fx - fw * 0.70f, fy - fh * 0.72f);
            shield.lineTo(fx + fw * 0.70f, fy - fh * 0.72f);
            shield.lineTo(fx + fw * 0.70f, fy + fh * 0.18f);
            shield.cubicTo(fx + fw * 0.70f, fy + fh * 0.62f, fx + fw * 0.30f, fy + fh * 0.86f, fx, fy + fh * 0.96f);
            shield.cubicTo(fx - fw * 0.30f, fy + fh * 0.86f, fx - fw * 0.70f, fy + fh * 0.62f, fx - fw * 0.70f, fy + fh * 0.18f);
            shield.close();
            c.save();
            c.clipPath(shield);
            float t3 = fh * 2.6f / 3f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF1E9E4A);
            c.drawRect(fx - fw, fy - fh, fx + fw, fy - fh + t3, p);
            p.setColor(0xFFF7F9FC);
            c.drawRect(fx - fw, fy - fh + t3, fx + fw, fy - fh + t3 * 2, p);
            p.setColor(0xFFD6283A);
            c.drawRect(fx - fw, fy - fh + t3 * 2, fx + fw, fy + fh, p);
            Path trap = new Path();
            trap.moveTo(fx - fw, fy - fh);
            trap.lineTo(fx - fw * 0.42f, fy - fh + fh * 0.22f);
            trap.lineTo(fx - fw * 0.42f, fy - fh + fh * 0.92f);
            trap.lineTo(fx - fw, fy + fh);
            trap.close();
            p.setColor(0xFF101418);
            c.drawPath(trap, p);
            c.restore();
        }
    }

    // ── glifos vectoriales (brújula, capas, barajar, repetir, oraciones…) ──

    static final class Glyph extends View {
        static final int SHUFFLE = 1, REPEAT = 2, LIST = 3, COMPASS = 4, LAYERS = 5, CLOCK = 6, ROUTE = 7, PIN = 8,
            SUNRISE = 9, SUNSET = 10, SUN = 11, CLOUD = 12, MOON = 13, MOONSTAR = 14;
        private final float k;
        private int type;
        private int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path(), path2 = new Path();
        private final RectF rf = new RectF();

        Glyph(Context c, int type, float scale, int color) {
            super(c);
            k = scale;
            this.type = type;
            this.color = color;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tp.setTextAlign(Paint.Align.CENTER);
        }

        void setColor(int c) { if (color != c) { color = c; invalidate(); } }
        void setType(int t) { if (type != t) { type = t; invalidate(); } }

        private float u, cx, cy;

        private float X(float t) { return cx + t * u; }
        private float Y(float t) { return cy + t * u; }
        private void line(Canvas c, float x1, float y1, float x2, float y2) { c.drawLine(X(x1), Y(y1), X(x2), Y(y2), p); }

        private void star(float sx, float sy, float ro, float ri) {
            path2.reset();
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(i * 45 - 90);
                float rr = (i % 2 == 0) ? ro : ri;
                float x = X(sx) + (float) (rr * u * Math.cos(a)), y = Y(sy) + (float) (rr * u * Math.sin(a));
                if (i == 0) path2.moveTo(x, y); else path2.lineTo(x, y);
            }
            path2.close();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float sz = Math.min(w, h);
            u = sz * 0.5f;
            cx = w / 2f;
            cy = h / 2f;
            p.setColor(color);
            float sw = Math.max(1.5f * k, sz * 0.075f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(sw);
            switch (type) {
                case SHUFFLE:
                    path.reset();
                    path.moveTo(X(-0.62f), Y(-0.30f));
                    path.lineTo(X(-0.18f), Y(-0.30f));
                    path.lineTo(X(0.34f), Y(0.30f));
                    path.lineTo(X(0.58f), Y(0.30f));
                    c.drawPath(path, p);
                    path.reset();
                    path.moveTo(X(-0.62f), Y(0.30f));
                    path.lineTo(X(-0.18f), Y(0.30f));
                    path.lineTo(X(0.34f), Y(-0.30f));
                    path.lineTo(X(0.58f), Y(-0.30f));
                    c.drawPath(path, p);
                    line(c, 0.40f, -0.48f, 0.62f, -0.30f); line(c, 0.62f, -0.30f, 0.40f, -0.12f);
                    line(c, 0.40f, 0.48f, 0.62f, 0.30f); line(c, 0.62f, 0.30f, 0.40f, 0.12f);
                    break;
                case REPEAT:
                    path.reset();
                    path.moveTo(X(0.20f), Y(-0.34f));
                    path.lineTo(X(-0.22f), Y(-0.34f));
                    path.quadTo(X(-0.46f), Y(-0.34f), X(-0.46f), Y(-0.10f));
                    path.lineTo(X(-0.46f), Y(0.06f));
                    c.drawPath(path, p);
                    path.reset();
                    path.moveTo(X(-0.20f), Y(0.34f));
                    path.lineTo(X(0.22f), Y(0.34f));
                    path.quadTo(X(0.46f), Y(0.34f), X(0.46f), Y(0.10f));
                    path.lineTo(X(0.46f), Y(-0.06f));
                    c.drawPath(path, p);
                    p.setStyle(Paint.Style.FILL);
                    path.reset();
                    path.moveTo(X(-0.46f), Y(0.24f)); path.lineTo(X(-0.64f), Y(0.02f)); path.lineTo(X(-0.28f), Y(0.02f)); path.close();
                    c.drawPath(path, p);
                    path.reset();
                    path.moveTo(X(0.46f), Y(-0.24f)); path.lineTo(X(0.64f), Y(-0.02f)); path.lineTo(X(0.28f), Y(-0.02f)); path.close();
                    c.drawPath(path, p);
                    break;
                case LIST:
                    p.setStyle(Paint.Style.FILL);
                    for (int i = -1; i <= 1; i++) {
                        c.drawCircle(X(-0.44f), Y(i * 0.30f), sz * 0.055f, p);
                    }
                    p.setStyle(Paint.Style.STROKE);
                    for (int i = -1; i <= 1; i++) line(c, -0.24f, i * 0.30f, 0.46f, i * 0.30f);
                    break;
                case COMPASS:
                    tp.setStyle(Paint.Style.FILL);
                    tp.setColor(color);
                    tp.setTextSize(sz * 0.34f);
                    c.drawText("N", cx, Y(-0.14f), tp);
                    p.setStyle(Paint.Style.FILL);
                    path.reset();
                    path.moveTo(X(0f), Y(0.02f)); path.lineTo(X(0.20f), Y(0.38f)); path.lineTo(X(-0.20f), Y(0.38f)); path.close();
                    c.drawPath(path, p);
                    path.reset();
                    path.moveTo(X(0f), Y(0.78f)); path.lineTo(X(0.14f), Y(0.50f)); path.lineTo(X(-0.14f), Y(0.50f)); path.close();
                    p.setAlpha(120);
                    c.drawPath(path, p);
                    p.setAlpha(255);
                    break;
                case LAYERS:
                    p.setStyle(Paint.Style.FILL);
                    path.reset();
                    path.moveTo(X(0f), Y(-0.52f)); path.lineTo(X(0.48f), Y(-0.16f)); path.lineTo(X(0f), Y(0.20f)); path.lineTo(X(-0.48f), Y(-0.16f));
                    path.close();
                    c.drawPath(path, p);
                    p.setStyle(Paint.Style.STROKE);
                    line(c, -0.48f, 0.02f, 0f, 0.38f); line(c, 0f, 0.38f, 0.48f, 0.02f);
                    p.setAlpha(170);
                    line(c, -0.48f, 0.24f, 0f, 0.60f); line(c, 0f, 0.60f, 0.48f, 0.24f);
                    p.setAlpha(255);
                    break;
                case CLOCK:
                    c.drawCircle(cx, cy, u * 0.78f, p);
                    line(c, 0f, -0.42f, 0f, 0f); line(c, 0f, 0f, 0.28f, 0.16f);
                    break;
                case ROUTE:
                    c.drawCircle(X(-0.42f), Y(0.38f), u * 0.16f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(X(-0.42f), Y(0.38f), sz * 0.045f, p);
                    p.setStyle(Paint.Style.STROKE);
                    path.reset();
                    path.moveTo(X(-0.42f), Y(0.20f));
                    path.quadTo(X(-0.42f), Y(-0.06f), X(-0.14f), Y(-0.06f));
                    path.quadTo(X(0.30f), Y(-0.06f), X(0.30f), Y(-0.30f));
                    c.drawPath(path, p);
                    c.drawCircle(X(0.34f), Y(-0.44f), u * 0.16f, p);
                    break;
                case PIN:
                    path.reset();
                    path.addCircle(X(0f), Y(-0.14f), u * 0.36f, Path.Direction.CW);
                    path.addCircle(X(0f), Y(-0.14f), u * 0.15f, Path.Direction.CW);
                    path.setFillType(Path.FillType.EVEN_ODD);
                    p.setStyle(Paint.Style.FILL);
                    c.drawPath(path, p);
                    path.reset();
                    path.moveTo(X(-0.23f), Y(0.06f)); path.lineTo(X(0.23f), Y(0.06f)); path.lineTo(X(0f), Y(0.58f)); path.close();
                    c.drawPath(path, p);
                    break;
                case SUNRISE:
                case SUNSET: {
                    float hy = 0.34f;
                    line(c, -0.56f, hy, 0.56f, hy);
                    rf.set(X(-0.30f), Y(hy - 0.30f), X(0.30f), Y(hy + 0.30f));
                    c.drawArc(rf, 180f, 180f, false, p);
                    if (type == SUNRISE) {
                        line(c, 0f, -0.10f, 0f, -0.50f);
                        line(c, -0.16f, -0.32f, 0f, -0.50f); line(c, 0.16f, -0.32f, 0f, -0.50f);
                    } else {
                        line(c, 0f, -0.50f, 0f, -0.12f);
                        line(c, -0.16f, -0.28f, 0f, -0.12f); line(c, 0.16f, -0.28f, 0f, -0.12f);
                    }
                    break;
                }
                case SUN:
                    c.drawCircle(cx, cy, u * 0.38f, p);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.toRadians(i * 45);
                        float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
                        c.drawLine(cx + cs * u * 0.56f, cy + sn * u * 0.56f, cx + cs * u * 0.80f, cy + sn * u * 0.80f, p);
                    }
                    break;
                case CLOUD:
                    p.setStyle(Paint.Style.FILL);
                    path.reset();
                    path.addCircle(X(-0.18f), Y(0.14f), u * 0.26f, Path.Direction.CW);
                    path.addCircle(X(0.10f), Y(-0.02f), u * 0.34f, Path.Direction.CW);
                    path.addCircle(X(0.36f), Y(0.18f), u * 0.22f, Path.Direction.CW);
                    rf.set(X(-0.44f), Y(0.14f), X(0.58f), Y(0.40f));
                    path.addRoundRect(rf, u * 0.13f, u * 0.13f, Path.Direction.CW);
                    c.drawPath(path, p);
                    c.drawCircle(X(0.30f), Y(-0.44f), u * 0.12f, p);
                    break;
                case MOON:
                    path.reset();
                    path.setFillType(Path.FillType.EVEN_ODD);
                    path.addCircle(X(-0.06f), Y(0.04f), u * 0.62f, Path.Direction.CW);
                    path.addCircle(X(0.24f), Y(-0.10f), u * 0.52f, Path.Direction.CW);
                    p.setStyle(Paint.Style.FILL);
                    c.drawPath(path, p);
                    break;
                case MOONSTAR:
                    p.setStyle(Paint.Style.FILL);
                    path.reset();
                    path.setFillType(Path.FillType.EVEN_ODD);
                    path.addCircle(X(-0.14f), Y(0.06f), u * 0.62f, Path.Direction.CW);
                    path.addCircle(X(0.16f), Y(-0.08f), u * 0.52f, Path.Direction.CW);
                    c.drawPath(path, p);
                    star(0.46f, -0.34f, 0.26f, 0.09f);
                    c.drawPath(path2, p);
                    break;
            }
        }
    }

    // ── forma de onda del reproductor (dorado lo reproducido, plata el resto) ──

    static final class Viz extends View {
        private final float k;
        private final boolean light;
        private boolean active;
        private float frac;
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);

        Viz(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
            glow.setStyle(Paint.Style.STROKE);
            glow.setStrokeCap(Paint.Cap.ROUND);
            core.setStyle(Paint.Style.STROKE);
            core.setStrokeCap(Paint.Cap.ROUND);
        }

        void setActive(boolean on) {
            if (active != on) { active = on; invalidate(); }
        }

        void setFrac(float f) {
            float c2 = Math.max(0f, Math.min(1f, f));
            if (Math.abs(c2 - frac) > 0.004f) { frac = c2; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            int n = Math.max(17, Math.round(w / (5.6f * k)));
            float bw = Math.max(1.7f * k, w / (n * 2.05f));
            float cy = h / 2f;
            double t = System.nanoTime() / 1000000.0;
            int gd = gold(light), gh = goldHi(light), sil = light ? 0xFF8A98AC : 0xFF56657C;
            for (int i = 0; i < n; i++) {
                float x = (i + 0.5f) * w / n;
                float f = (i + 0.5f) / n;
                float e = (float) Math.sin(Math.PI * f);
                float env = (float) Math.pow(Math.max(0f, e), 0.85);
                float hv;
                if (active) {
                    float ph = i * 0.58f;
                    float a = Math.abs((float) Math.sin(t * 0.0045 + ph));
                    float b = Math.abs((float) Math.sin(t * 0.0079 + ph * 1.7 + 1.3));
                    hv = env * (0.22f + 0.78f * (0.6f * a + 0.4f * b));
                } else {
                    float s1 = 0.5f + 0.5f * (float) Math.sin(i * 0.83 + 0.6);
                    float s2 = 0.5f + 0.5f * (float) Math.sin(i * 1.9 + 2.2);
                    hv = env * (0.16f + 0.60f * s1 * s2);
                }
                float bh = Math.max(2f * k, hv * h * 0.92f);
                boolean played = f <= frac;
                int col = played ? mix(gd, gh, Math.min(1f, f / Math.max(0.15f, frac))) : sil;
                core.setStrokeWidth(bw);
                core.setColor(col);
                if (played) {
                    glow.setStrokeWidth(bw * 2.6f);
                    glow.setColor(Aurora.a(gh, light ? 0.20f : 0.28f));
                    c.drawLine(x, cy - bh / 2f, x, cy + bh / 2f, glow);
                }
                c.drawLine(x, cy - bh / 2f, x, cy + bh / 2f, core);
            }
            if (active) postInvalidateOnAnimation();
        }
    }

    // ── control de volumen deslizable ──

    static final class VolSlider extends View {
        interface OnFrac { void onFrac(float f); }

        private final float k;
        private final boolean light;
        private float frac = 0.5f;
        private OnFrac cb;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        VolSlider(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
            setClickable(true);
        }

        void setListener(OnFrac l) { cb = l; }
        void setFrac(float f) {
            float c2 = Math.max(0f, Math.min(1f, f));
            if (Math.abs(c2 - frac) > 0.001f) { frac = c2; invalidate(); }
        }
        float frac() { return frac; }

        private void apply(float x) {
            float pad = getHeight() * 0.42f;
            float f = Math.max(0f, Math.min(1f, (x - pad) / Math.max(1f, getWidth() - 2 * pad)));
            frac = f;
            invalidate();
            if (cb != null) cb.onFrac(f);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
                apply(e.getX());
                if (a == MotionEvent.ACTION_DOWN && getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            if (a == MotionEvent.ACTION_UP) { performClick(); return true; }
            return super.onTouchEvent(e);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float pad = h * 0.42f, cy = h / 2f, th = Math.max(2.2f * k, h * 0.13f);
            float x0 = pad, x1 = w - pad;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(th);
            p.setColor(light ? 0xFFC9D4E4 : 0xFF2B3A52);
            c.drawLine(x0, cy, x1, cy, p);
            float fx = x0 + (x1 - x0) * frac;
            if (fx > x0 + 0.5f) {
                p.setShader(new LinearGradient(x0, 0, x1, 0, new int[]{goldDeep(light), goldHi(light)}, null, Shader.TileMode.CLAMP));
                c.drawLine(x0, cy, fx, cy, p);
                p.setShader(null);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0x33000000 : 0x66000000);
            c.drawCircle(fx, cy + 0.8f * k, h * 0.30f, p);
            p.setColor(0xFFFDFEFF);
            c.drawCircle(fx, cy, h * 0.26f, p);
        }
    }

    // ── miniatura de la galería de temas ──

    static final class Thumb extends View {
        final boolean portrait, light;
        boolean selected;
        private final float s;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path route = new Path();

        Thumb(Context c, float s, boolean portrait, boolean light) {
            super(c);
            this.s = s;
            this.portrait = portrait;
            this.light = light;
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            setMeasuredDimension(w, (int) (w * (portrait ? 1.42f : 0.586f)));
        }

        private void rr(Canvas c, float x, float y, float w, float h, float rad, int fill, int stroke, float sw) {
            r.set(x, y, x + w, y + h);
            if (fill != 0) { p.setStyle(Paint.Style.FILL); p.setColor(fill); c.drawRoundRect(r, rad, rad, p); }
            if (stroke != 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1f, sw)); p.setColor(stroke); c.drawRoundRect(r, rad, rad, p); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float k = s;
            int bgA = light ? 0xFFDCE6F2 : 0xFF0C1626, bgB = light ? 0xFFB9C8DC : 0xFF050B16;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{bgA, bgB}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.82f, h * 0.2f, w * 0.45f, new int[]{light ? 0x22D4A84A : 0x30E0B866, 0}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            int card = light ? 0xF4FFFFFF : 0xF20E1828, edge = light ? 0x559C7B38 : 0x55C8B27E;
            int txtC = light ? 0xFF141B2A : 0xFFF5F7FB, goldC = light ? 0xFFA5791F : 0xFFE3BE72, mutC = light ? 0xFF5D6B82 : 0xFF8B98AE;
            // ruta dorada
            route.reset();
            route.moveTo(-w * 0.02f, h * 0.72f);
            route.cubicTo(w * 0.20f, h * 0.44f, w * 0.38f, h * 0.86f, w * 0.58f, h * 0.46f);
            route.cubicTo(w * 0.72f, h * 0.20f, w * 0.84f, h * 0.30f, w * 1.02f, h * 0.10f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(4.2f * k);
            p.setColor(Aurora.a(0xFFE3BE72, 0.25f));
            c.drawPath(route, p);
            p.setStrokeWidth(1.8f * k);
            p.setColor(0xFFE3BE72);
            c.drawPath(route, p);
            p.setStrokeCap(Paint.Cap.BUTT);
            if (!portrait) {
                // marca arriba a la izquierda
                rr(c, w * 0.03f, h * 0.05f, w * 0.075f, h * 0.11f, 6 * k, 0xFF12203A, goldC, 1.2f * k);
                rr(c, w * 0.12f, h * 0.065f, w * 0.10f, h * 0.035f, 2 * k, txtC, 0, 0);
                rr(c, w * 0.12f, h * 0.11f, w * 0.08f, h * 0.03f, 2 * k, goldC, 0, 0);
                // tarjeta de navegación
                rr(c, w * 0.03f, h * 0.22f, w * 0.25f, h * 0.25f, 5 * k, card, edge, 1.2f * k);
                rr(c, w * 0.05f, h * 0.265f, w * 0.065f, h * 0.16f, 3 * k, 0x33E3BE72, goldC, 1 * k);
                rr(c, w * 0.13f, h * 0.28f, w * 0.13f, h * 0.05f, 2 * k, txtC, 0, 0);
                rr(c, w * 0.13f, h * 0.36f, w * 0.12f, h * 0.03f, 2 * k, mutC, 0, 0);
                // velocímetro
                float gr = Math.min(w * 0.10f, h * 0.27f), gx = w * 0.12f, gy = h * 0.72f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(light ? 0xFFF2F6FB : 0xFF0B1422);
                c.drawCircle(gx, gy, gr, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(gr * 0.16f);
                p.setColor(Aurora.a(0xFFE3BE72, 0.30f));
                c.drawCircle(gx, gy, gr * 0.86f, p);
                p.setColor(0xFFE3BE72);
                c.drawArc(new RectF(gx - gr * 0.86f, gy - gr * 0.86f, gx + gr * 0.86f, gy + gr * 0.86f), 135f, 160f, false, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(txtC);
                c.drawCircle(gx, gy - gr * 0.08f, gr * 0.12f, p);
                // píldora de ruta
                rr(c, w * 0.24f, h * 0.78f, w * 0.18f, h * 0.09f, 4 * k, card, edge, 1 * k);
                // columna derecha: clima, oraciones, audio
                float cx0 = w * 0.62f, cw0 = w * 0.35f;
                rr(c, cx0, h * 0.06f, cw0, h * 0.28f, 5 * k, card, edge, 1.2f * k);
                rr(c, cx0 + cw0 * 0.52f, h * 0.10f, cw0 * 0.38f, h * 0.07f, 2 * k, txtC, 0, 0);
                rr(c, cx0 + cw0 * 0.52f, h * 0.20f, cw0 * 0.30f, h * 0.035f, 2 * k, goldC, 0, 0);
                rr(c, cx0 + cw0 * 0.08f, h * 0.11f, cw0 * 0.28f, h * 0.12f, 3 * k, light ? 0x22A5791F : 0x22E3BE72, 0, 0);
                rr(c, cx0 + cw0 * 0.08f, h * 0.26f, cw0 * 0.8f, h * 0.025f, 2 * k, mutC, 0, 0);
                rr(c, cx0, h * 0.38f, cw0, h * 0.32f, 5 * k, card, edge, 1.2f * k);
                rr(c, cx0 + cw0 * 0.55f, h * 0.42f, cw0 * 0.32f, h * 0.05f, 2 * k, txtC, 0, 0);
                rr(c, cx0 + cw0 * 0.10f, h * 0.52f, cw0 * 0.16f, h * 0.13f, 3 * k, 0xFFE3BE72, goldC, 1 * k);
                for (int i = 0; i < 5; i++) rr(c, cx0 + cw0 * (0.30f + 0.13f * i), h * 0.545f, cw0 * 0.10f, h * 0.025f, 2 * k, i == 1 ? goldC : mutC, 0, 0);
                rr(c, cx0 + cw0 * 0.08f, h * 0.60f, cw0 * 0.84f, h * 0.025f, 2 * k, goldC, 0, 0);
                rr(c, cx0, h * 0.74f, cw0, h * 0.20f, 5 * k, card, edge, 1.2f * k);
                rr(c, cx0 + cw0 * 0.68f, h * 0.77f, cw0 * 0.24f, h * 0.14f, 3 * k, light ? 0xFFC8D4E6 : 0xFF22304A, 0, 0);
                for (int i = 0; i < 11; i++) {
                    float bh = h * (0.02f + 0.035f * Math.abs((float) Math.sin(i * 0.95 + 0.4)));
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.5f * k);
                    p.setColor(i < 5 ? goldC : (light ? 0xFF8A98AC : 0xFF56657C));
                    c.drawLine(cx0 + cw0 * (0.08f + 0.05f * i), h * 0.83f - bh, cx0 + cw0 * (0.08f + 0.05f * i), h * 0.83f + bh, p);
                }
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx0 + cw0 * 0.30f, h * 0.90f, h * 0.022f, p);
                // barra inferior
                rr(c, w * 0.02f, h * 0.955f, w * 0.96f, h * 0.04f, 4 * k, card, edge, 1f * k);
                rr(c, w * 0.80f, h * 0.962f, w * 0.12f, h * 0.026f, 3 * k, 0xFFE3BE72, 0, 0);
            } else {
                rr(c, w * 0.04f, h * 0.03f, w * 0.16f, h * 0.05f, 5 * k, 0xFF12203A, goldC, 1.2f * k);
                float gr = Math.min(w * 0.17f, h * 0.13f), gx = w * 0.20f, gy = h * 0.17f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(light ? 0xFFF2F6FB : 0xFF0B1422);
                c.drawCircle(gx, gy, gr, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(gr * 0.16f);
                p.setColor(0xFFE3BE72);
                p.setShader(new SweepGradient(gx, gy, new int[]{0xFF9A6E2A, 0xFFE3BE72, 0xFFF7E2B0, 0xFF9A6E2A}, null));
                c.drawArc(new RectF(gx - gr * 0.86f, gy - gr * 0.86f, gx + gr * 0.86f, gy + gr * 0.86f), 135f, 270f, false, p);
                p.setShader(null);
                rr(c, w * 0.44f, h * 0.06f, w * 0.53f, h * 0.11f, 5 * k, card, edge, 1.2f * k);
                rr(c, w * 0.44f, h * 0.18f, w * 0.53f, h * 0.14f, 5 * k, card, edge, 1.2f * k);
                rr(c, w * 0.04f, h * 0.32f, w * 0.92f, h * 0.30f, 5 * k, card, edge, 1.2f * k);
                rr(c, w * 0.08f, h * 0.36f, w * 0.84f, h * 0.07f, 3 * k, 0xFFE3BE72, goldC, 1 * k);
                for (int i = 0; i < 5; i++) rr(c, w * 0.09f, h * (0.46f + 0.028f * i), w * 0.82f, h * 0.014f, 1 * k, mutC, 0, 0);
                rr(c, w * 0.04f, h * 0.64f, w * 0.92f, h * 0.26f, 5 * k, card, edge, 1.2f * k);
                rr(c, w * 0.80f, h * 0.67f, w * 0.13f, h * 0.2f, 3 * k, light ? 0xFFC8D4E6 : 0xFF22304A, 0, 0);
                for (int i = 0; i < 12; i++) {
                    float bh = h * (0.014f + 0.024f * Math.abs((float) Math.sin(i * 0.95 + 0.4)));
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.6f * k);
                    p.setColor(i < 6 ? goldC : (light ? 0xFF8A98AC : 0xFF56657C));
                    c.drawLine(w * (0.09f + 0.052f * i), h * 0.77f - bh, w * (0.09f + 0.052f * i), h * 0.77f + bh, p);
                }
                rr(c, w * 0.06f, h * 0.94f, w * 0.88f, h * 0.05f, 4 * k, card, edge, 1f * k);
                rr(c, w * 0.72f, h * 0.948f, w * 0.18f, h * 0.034f, 3 * k, 0xFFE3BE72, 0, 0);
            }
            if (selected) rr(c, 0, 0, w, h, 6 * k, 0, 0xFFFF3B4E, 2.4f * k);
        }
    }
}
