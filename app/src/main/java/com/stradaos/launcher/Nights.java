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
 * Tema «OTIS Nights» (أوتيس الليالي): mapa nocturno a pantalla completa, tarjetas de vidrio azul noche con detalles
 * dorados; velocímetro circular con aro degradado (cian → verde → oro → naranja), tarjeta de oraciones con arco dorado,
 * mezquita y cuenta atrás de la iqama, tarjeta de filtro y aceite, reproductor con volumen deslizable y barra de apps
 * en píldora. Las lecturas (velocidad, clima, oraciones, mantenimiento, canción) llegan de Main.
 */
final class Nights {
    private Nights() { }

    static final String ID = "otisn";

    static int teal(boolean l) { return l ? 0xFF0E8FA8 : 0xFF45D4DC; }
    static int tealHi(boolean l) { return l ? 0xFF17A9C6 : 0xFF8FF0EE; }
    static int green(boolean l) { return l ? 0xFF1E9E6E : 0xFF6FE0A0; }
    static int gold(boolean l) { return l ? 0xFFB07A1E : 0xFFF2B54B; }
    static int goldHi(boolean l) { return l ? 0xFFCC9A3A : 0xFFF8D58C; }
    static int amber(boolean l) { return l ? 0xFFB0691E : 0xFFE9A23F; }
    static int orange(boolean l) { return l ? 0xFFC9602A : 0xFFEE8238; }
    static int red(boolean l) { return l ? 0xFFDA2A3A : 0xFFFF4A55; }
    static int txt(boolean l) { return l ? 0xFF15233D : 0xFFF4F7FC; }
    static int mut(boolean l) { return l ? 0xFF5E6F8C : 0xFF93A4C0; }
    static int soft(boolean l) { return l ? 0xFF33445F : 0xFFC9D4E6; }
    static int base(boolean l) { return l ? 0xFFEAF0F8 : 0xFF071120; }
    static int glass(boolean l) { return l ? 0xE8FFFFFF : 0xEB122033; }
    static int glassEdge(boolean l) { return l ? 0x33405C82 : 0x33B9CBE6; }
    static int pill(boolean l) { return l ? 0xFFFFFFFF : 0xEB0E1A2C; }
    static int pillEdge(boolean l) { return l ? 0x40405C82 : 0x38B9CBE6; }
    static int pillIcon(boolean l) { return l ? 0xFF33445F : 0xFFDCE6F5; }
    static int softCol(boolean l) { return l ? 0x14152235 : 0x1FFFFFFF; }
    static float mapAlpha(boolean l) { return l ? 0.98f : 1f; }
    static int grain(boolean l) { return l ? 3 : 5; }

    private static int mix(int c1, int c2, float t) {
        float u = 1f - t;
        int r = Math.round(((c1 >> 16) & 255) * u + ((c2 >> 16) & 255) * t);
        int g = Math.round(((c1 >> 8) & 255) * u + ((c2 >> 8) & 255) * t);
        int b = Math.round((c1 & 255) * u + (c2 & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Filtro del mapa: tono noche azulado (oscuro) o azul suave (claro), igual que OTIS. */
    static ColorMatrixColorFilter mapTone(boolean l) {
        ColorMatrix m = new ColorMatrix();
        if (l) {
            m.setSaturation(0.55f);
            ColorMatrix t = new ColorMatrix();
            t.setScale(0.96f, 0.99f, 1.04f, 1f);
            m.postConcat(t);
        } else {
            m.setSaturation(0f);
            ColorMatrix inv = new ColorMatrix(new float[]{
                -0.085f, -0.085f, -0.085f, 0, 84,
                -0.105f, -0.105f, -0.105f, 0, 112,
                -0.130f, -0.130f, -0.130f, 0, 156,
                0, 0, 0, 1, 0});
            m.postConcat(inv);
        }
        return new ColorMatrixColorFilter(m);
    }

    /** Fondo: azul noche profundo con resplandor cian (izquierda) y ámbar (derecha); en claro, perla. */
    static void paint(Canvas c, float w, float h, boolean light, int accent) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        if (light) {
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFFF3F7FC, 0xFFE9EFF8, 0xFFDDE6F2}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.16f, h * 0.5f, w * 0.40f, new int[]{0x2245C4D4, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.86f, h * 0.3f, w * 0.34f, new int[]{0x22E0A94C, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            return;
        }
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF0A1526, 0xFF071120, 0xFF040A14, 0xFF03070E}, new float[]{0f, 0.35f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.14f, h * 0.46f, w * 0.32f, new int[]{0x3838C6D8, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.86f, h * 0.36f, w * 0.30f, new int[]{0x26E0A94C, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
    }

    static GradientDrawable box(float radPx, float strokePx, boolean light, int top, int bot) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bot});
        d.setCornerRadius(radPx);
        if (strokePx > 0) d.setStroke(Math.max(1, Math.round(strokePx)), pillEdge(light));
        return d;
    }

    // ── tarjeta de vidrio azul noche ──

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
                p.setColor(0x7702050C);
                rr.set(box);
                rr.offset(0, 2 * k);
                c.drawRoundRect(rr, rad, rad, p);
            }
            p.setShader(new LinearGradient(0, box.top, 0, box.bottom,
                light ? new int[]{0xFFFFFFFF, 0xFFF4F8FD, 0xFFE8EFF8}
                      : new int[]{0xFA132238, 0xF80E1A2C, 0xF80B1524},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, rad, rad, p);
            p.setShader(null);
            // brillo superior
            p.setStyle(Paint.Style.STROKE);
            rr.set(box);
            rr.inset(Math.max(1f, 1.1f * k), Math.max(1f, 1.1f * k));
            p.setStrokeWidth(Math.max(1f, 1.1f * k));
            p.setColor(light ? 0xCCFFFFFF : 0x1FFFFFFF);
            c.drawRoundRect(rr, Math.max(1f, rad - 1.1f * k), Math.max(1f, rad - 1.1f * k), p);
            // halo tenue
            p.setStrokeWidth(5 * k);
            p.setColor(Aurora.a(teal(light), light ? 0.06f : 0.07f));
            rr.set(box);
            rr.inset(-2.4f * k, -2.4f * k);
            c.drawRoundRect(rr, rad + 2.4f * k, rad + 2.4f * k, p);
            // borde nítido
            p.setStrokeWidth(Math.max(1.1f * k, 1.2f * k));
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
            p.setShader(new LinearGradient(0, 0, 0, h * 0.15f,
                light ? new int[]{0x660B1830, 0x000B1830} : new int[]{0xCC050B15, 0x00050B15},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.15f, p);
            p.setShader(new LinearGradient(0, h * 0.80f, 0, h,
                new int[]{0x00050B15, light ? 0x88081324 : 0xDD040912}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, h * 0.80f, w, h, p);
            p.setShader(null);
        }
    }

    // ── velocímetro circular con aro degradado y aguja ──

    static final class Gauge extends View {
        private static final float START = 132f, SWEEP = 274f, TAU = 0.16f;
        private final float k;
        private boolean light, mph;
        private boolean ok;
        private float target, val;
        private long lastT;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF(), br = new RectF();
        private final Path shield = new Path();

        Gauge(Context c, float scale) {
            super(c);
            k = scale;
            tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        void setTheme(boolean light) { this.light = light; invalidate(); }
        void setUnit(boolean mph) { if (this.mph != mph) { this.mph = mph; invalidate(); } }
        void setLimit(int l) { }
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
            int[] cols = {orange(light), teal(light), tealHi(light), green(light), gold(light), amber(light), orange(light)};
            float[] pos = {0f, 0.366f, 0.45f, 0.55f, 0.72f, 0.88f, 1f};
            if (glow) for (int i = 0; i < cols.length; i++) cols[i] = (cols[i] & 0x00FFFFFF) | 0x55000000;
            return new SweepGradient(cx, cy, cols, pos);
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
            // halo exterior
            p.setShader(new RadialGradient(cx, cy, R * 1.16f,
                new int[]{light ? 0x1A0E8FA8 : 0x2E45C8D8, 0x00000000}, new float[]{0.72f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * 1.16f, p);
            p.setShader(null);
            // cara
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, R * 0.985f,
                light ? new int[]{0xFFF7FAFE, 0xFFE7EEF8, 0xFFD5E0EF} : new int[]{0xFF15243B, 0xFF0C1829, 0xFF081120},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * 0.985f, p);
            p.setShader(null);
            // aro exterior gris
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.2f * k, R * 0.018f));
            p.setColor(light ? 0x8890A0B8 : 0x99707C90);
            c.drawCircle(cx, cy, R * 0.972f, p);
            // aro de color (degradado) con resplandor
            float ra = R * 0.845f, aw = R * 0.072f;
            r.set(cx - ra, cy - ra, cx + ra, cy + ra);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setShader(arcShader(cx, cy, true));
            p.setStrokeWidth(aw * 3.0f);
            c.drawArc(r, START, SWEEP, false, p);
            p.setShader(arcShader(cx, cy, false));
            p.setStrokeWidth(aw);
            c.drawArc(r, START, SWEEP, false, p);
            p.setShader(null);
            // marcas interiores
            p.setStrokeCap(Paint.Cap.BUTT);
            for (int i = 0; i <= 20; i++) {
                float ang = START + 3 + (SWEEP - 6) * (i / 20f);
                double rr2 = Math.toRadians(ang);
                boolean major = i % 4 == 0;
                float r0 = R * 0.780f, r1 = R * (major ? 0.722f : 0.750f);
                p.setStrokeWidth(major ? Math.max(1.5f * k, R * 0.014f) : Math.max(1f * k, R * 0.009f));
                p.setColor(Aurora.a(light ? 0xFF2C425E : 0xFFFFFFFF, major ? 0.80f : 0.42f));
                c.drawLine(cx + (float) (r0 * Math.cos(rr2)), cy + (float) (r0 * Math.sin(rr2)),
                    cx + (float) (r1 * Math.cos(rr2)), cy + (float) (r1 * Math.sin(rr2)), p);
            }
            // cubo interior
            float Rh = R * 0.515f;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, Rh,
                light ? new int[]{0xFFF2F6FC, 0xFFDFE8F4} : new int[]{0xFF152439, 0xFF0B1626},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, Rh, p);
            p.setShader(null);
            // aro del cubo: mitad cian (izquierda) y mitad ámbar (derecha)
            float rh2 = Rh * 0.985f, hw = R * 0.030f;
            r.set(cx - rh2, cy - rh2, cx + rh2, cy + rh2);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            int c1 = teal(light), c2 = amber(light);
            p.setStrokeWidth(hw * 2.6f);
            p.setColor(Aurora.a(c1, light ? 0.10f : 0.16f));
            c.drawArc(r, 100, 160, false, p);
            p.setColor(Aurora.a(c2, light ? 0.10f : 0.16f));
            c.drawArc(r, 280, 160, false, p);
            p.setStrokeWidth(hw);
            p.setColor(c1);
            c.drawArc(r, 100, 160, false, p);
            p.setColor(c2);
            c.drawArc(r, 280, 160, false, p);
            // aguja (desde el borde del cubo hacia el aro)
            float mx = mph ? 120f : 200f;
            float ang = START + SWEEP * (Math.max(0f, Math.min(mx, val)) / mx);
            double ra2 = Math.toRadians(ang);
            float cs = (float) Math.cos(ra2), sn = (float) Math.sin(ra2);
            float n0 = Rh * 0.98f, n1 = R * 0.735f;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(R * 0.048f);
            p.setColor(Aurora.a(light ? 0xFF0FA3D8 : 0xFFBFF2FF, 0.22f));
            c.drawLine(cx + n0 * cs, cy + n0 * sn, cx + n1 * cs, cy + n1 * sn, p);
            p.setStrokeWidth(R * 0.018f);
            p.setColor(light ? 0xFF1B2C44 : 0xFFF7FAFF);
            c.drawLine(cx + n0 * cs, cy + n0 * sn, cx + n1 * cs, cy + n1 * sn, p);
            // anilla de la aguja
            float kx = cx + Rh * 0.93f * cs, ky = cy + Rh * 0.93f * sn;
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0xFFE3EBF5 : 0xFF0C1727);
            c.drawCircle(kx, ky, R * 0.030f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(R * 0.012f);
            p.setColor(light ? 0xFF33445F : 0xFFF0F5FC);
            c.drawCircle(kx, ky, R * 0.030f, p);
            // número grande
            tp.setStyle(Paint.Style.FILL);
            tp.setTextAlign(Paint.Align.CENTER);
            String num = ok ? String.valueOf(Math.round(val)) : "--";
            tp.setTextSize(R * 0.46f);
            tp.setColor(txtCol);
            c.drawText(num, cx, cy - R * 0.06f - (tp.descent() + tp.ascent()) / 2f, tp);
            tp.setTextSize(R * 0.11f);
            tp.setColor(mutCol);
            c.drawText(mph ? "mph" : "km/h", cx, cy + R * 0.19f - (tp.descent() + tp.ascent()) / 2f, tp);
            // fila inferior: ícono de crucero, «D» y escudo de Kuwait
            float fy = cy + R * 0.60f;
            int sc = light ? 0xFF3A4D69 : 0xFFC9D6E8;
            // pequeño velocímetro (crucero)
            float ix = cx - R * 0.30f, ir = R * 0.058f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.2f * k, R * 0.012f));
            p.setColor(sc);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawCircle(ix, fy, ir, p);
            for (int i = 0; i < 5; i++) {
                double t = Math.toRadians(150 + i * 60);
                c.drawLine(ix + (float) (ir * 0.74 * Math.cos(t)), fy + (float) (ir * 0.74 * Math.sin(t)),
                    ix + (float) (ir * 0.96 * Math.cos(t)), fy + (float) (ir * 0.96 * Math.sin(t)), p);
            }
            c.drawLine(ix, fy, ix + ir * 0.52f, fy - ir * 0.46f, p);
            // «D»
            tp.setTextSize(R * 0.155f);
            tp.setColor(txtCol);
            c.drawText("D", cx, fy - (tp.descent() + tp.ascent()) / 2f, tp);
            // escudo con la bandera de Kuwait
            float fx = cx + R * 0.30f, fw = R * 0.125f, fh = R * 0.155f;
            shield.reset();
            shield.moveTo(fx - fw, fy - fh * 0.72f);
            shield.lineTo(fx + fw, fy - fh * 0.72f);
            shield.lineTo(fx + fw, fy + fh * 0.18f);
            shield.cubicTo(fx + fw, fy + fh * 0.66f, fx + fw * 0.42f, fy + fh * 0.92f, fx, fy + fh);
            shield.cubicTo(fx - fw * 0.42f, fy + fh * 0.92f, fx - fw, fy + fh * 0.66f, fx - fw, fy + fh * 0.18f);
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
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.2f * k, R * 0.013f));
            p.setColor(light ? 0xFFB8862A : 0xFFE0B25E);
            c.drawPath(shield, p);
        }
    }

    // ── anillo del filtro/aceite con embudo y gota ──

    static final class OilRing extends View {
        private final float k;
        private final boolean light;
        private float prog = 0.82f;
        private boolean warn;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path funnel = new Path(), drop = new Path();

        OilRing(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
        }

        void setProgress(float f) { float c = Math.max(0f, Math.min(1f, f)); if (c != prog) { prog = c; invalidate(); } }
        void setWarn(boolean w) { if (warn != w) { warn = w; invalidate(); } }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float R = Math.min(w, h) * 0.5f, cx = w / 2f, cy = h / 2f;
            float sw = R * 0.17f, rr = R - sw * 0.75f;
            r.set(cx - rr, cy - rr, cx + rr, cy + rr);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(sw);
            p.setColor(light ? 0x33203048 : 0xFF23324A);
            c.drawCircle(cx, cy, rr, p);
            int col = warn ? red(light) : gold(light), hi = warn ? red(light) : goldHi(light);
            float sweep = 360f * Math.max(0.02f, prog);
            p.setShader(new SweepGradient(cx, cy, new int[]{col, hi, col}, new float[]{0f, 0.5f, 1f}));
            p.setStrokeWidth(sw * 2.4f);
            p.setColor(Aurora.a(col, light ? 0.10f : 0.16f));
            p.setShader(null);
            c.drawArc(r, -90f, sweep, false, p);
            p.setShader(new SweepGradient(cx, cy, new int[]{col, hi, col}, new float[]{0f, 0.5f, 1f}));
            p.setStrokeWidth(sw);
            c.drawArc(r, -90f, sweep, false, p);
            p.setShader(null);
            // embudo (líneas blancas)
            int ic = light ? 0xFF33445F : 0xFFEAF1FB;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(1.6f * k, R * 0.075f));
            p.setColor(ic);
            funnel.reset();
            funnel.moveTo(cx - R * 0.30f, cy - R * 0.24f);
            funnel.lineTo(cx - R * 0.07f, cy + R * 0.02f);
            funnel.lineTo(cx - R * 0.07f, cy + R * 0.20f);
            funnel.lineTo(cx + R * 0.07f, cy + R * 0.20f);
            funnel.lineTo(cx + R * 0.07f, cy + R * 0.02f);
            funnel.lineTo(cx + R * 0.30f, cy - R * 0.24f);
            funnel.close();
            c.drawPath(funnel, p);
            c.drawLine(cx - R * 0.22f, cy - R * 0.11f, cx + R * 0.22f, cy - R * 0.11f, p);
            // gota ámbar
            float dx = cx + R * 0.27f, dy = cy + R * 0.20f, dr = R * 0.115f;
            drop.reset();
            drop.moveTo(dx, dy - dr * 1.25f);
            drop.cubicTo(dx + dr * 0.25f, dy - dr * 0.55f, dx + dr, dy - dr * 0.10f, dx + dr, dy + dr * 0.30f);
            drop.cubicTo(dx + dr, dy + dr * 0.80f, dx + dr * 0.55f, dy + dr, dx, dy + dr);
            drop.cubicTo(dx - dr * 0.55f, dy + dr, dx - dr, dy + dr * 0.80f, dx - dr, dy + dr * 0.30f);
            drop.cubicTo(dx - dr, dy - dr * 0.10f, dx - dr * 0.25f, dy - dr * 0.55f, dx, dy - dr * 1.25f);
            drop.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(warn ? red(light) : amber(light));
            c.drawPath(drop, p);
        }
    }

    // ── señal de límite de velocidad ──

    static final class Sign extends View {
        private final float k;
        private int limit;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);

        Sign(Context c, float scale) {
            super(c);
            k = scale;
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        void setLimit(int l) {
            if (limit != l) { limit = l; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0 || limit <= 0) return;
            float R = Math.min(w, h) * 0.5f, cx = w / 2f, cy = h / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x55000000);
            c.drawCircle(cx, cy + 1.5f * k, R * 0.96f, p);
            p.setColor(0xFFF7F8FA);
            c.drawCircle(cx, cy, R * 0.94f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(R * 0.235f);
            p.setColor(0xFFD6283A);
            c.drawCircle(cx, cy, R * 0.80f, p);
            String s = String.valueOf(limit);
            tp.setStyle(Paint.Style.FILL);
            tp.setColor(0xFF15181D);
            float sz = R * (s.length() > 2 ? 0.60f : 0.72f);
            tp.setTextSize(sz);
            while (tp.measureText(s) > R * 1.30f && sz > R * 0.3f) { sz *= 0.92f; tp.setTextSize(sz); }
            c.drawText(s, cx, cy - R * 0.06f - (tp.descent() + tp.ascent()) / 2f, tp);
            tp.setTextSize(R * 0.22f);
            c.drawText("km/h", cx, cy + R * 0.40f - (tp.descent() + tp.ascent()) / 2f, tp);
        }
    }

    // ── adorno de la tarjeta de oraciones: media luna dorada y celosía tenue ──

    static final class PrayerDecor extends View {
        private final float k;
        private final boolean light, rtl;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path crescent = new Path(), clip = new Path();

        PrayerDecor(Context c, float scale, boolean light, boolean rtl) {
            super(c);
            k = scale;
            this.light = light;
            this.rtl = rtl;
            lp.setStyle(Paint.Style.STROKE);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            clip.reset();
            clip.addRoundRect(new RectF(0, 0, w, h), 9 * k, 9 * k, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            if (!rtl) { c.translate(w, 0); c.scale(-1f, 1f); }
            int gl = light ? 0xFFB8862A : 0xFFE0B25E;
            // celosía: rombos y estrellas de ocho puntas muy tenues
            lp.setStrokeWidth(Math.max(1f, 0.9f * k));
            lp.setColor(Aurora.a(gl, light ? 0.20f : 0.16f));
            float g = Math.max(10 * k, h * 0.26f);
            for (int n = -2; n <= Math.ceil(w / g) + 1; n++) {
                float x = n * g;
                c.drawLine(x, 0, x + h, h, lp);
                c.drawLine(x + h, 0, x, h, lp);
            }
            // media luna
            float cr = Math.min(w, h) * 0.17f;
            float ccx = w * 0.28f, ccy = h * 0.36f;
            crescent.reset();
            crescent.setFillType(Path.FillType.EVEN_ODD);
            crescent.addCircle(ccx, ccy, cr, Path.Direction.CW);
            crescent.addCircle(ccx + cr * 0.42f, ccy - cr * 0.06f, cr * 0.86f, Path.Direction.CW);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Aurora.a(gl, 0.22f));
            c.drawCircle(ccx, ccy, cr * 1.35f, p);
            p.setShader(new LinearGradient(0, ccy - cr, 0, ccy + cr,
                new int[]{light ? 0xFFE9C67A : 0xFFFBE6B0, gl, light ? 0xFFC8963A : 0xFFD9A441},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            p.setColor(0xFFFFFFFF);
            c.drawPath(crescent, p);
            p.setShader(null);
            c.restore();
        }
    }

    // ── batería de la barra de estado ──

    static final class Battery extends View {
        private final float k;
        private final boolean light;
        private int pct = 80;
        private boolean charging;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Battery(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
        }

        void setLevel(int p, boolean ch) {
            int c2 = Math.max(0, Math.min(100, p));
            if (pct != c2 || charging != ch) { pct = c2; charging = ch; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            int col = light ? 0xFF33445F : 0xFFC9D6E8;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.3f * k, h * 0.10f));
            p.setColor(col);
            float bw = w - h * 0.20f;
            r.set(h * 0.05f, h * 0.10f, bw, h * 0.90f);
            c.drawRoundRect(r, h * 0.24f, h * 0.24f, p);
            p.setStyle(Paint.Style.FILL);
            c.drawRoundRect(new RectF(bw + h * 0.04f, h * 0.34f, w - h * 0.02f, h * 0.66f), h * 0.10f, h * 0.10f, p);
            float in = Math.max(0f, (bw - h * 0.34f) * pct / 100f);
            if (in > 0.5f) {
                p.setColor(pct <= 15 ? red(light) : (charging ? amber(light) : col));
                c.drawRoundRect(new RectF(h * 0.18f, h * 0.24f, h * 0.18f + in, h * 0.76f), h * 0.12f, h * 0.12f, p);
            }
        }
    }

    // ── visualizador de ondas (ámbar → blanco cálido → gris plata) ──

    static final class Viz extends View {
        private final float k;
        private final boolean light;
        private boolean active;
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

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            int n = Math.max(13, Math.round(w / (6.4f * k)));
            float bw = Math.max(1.7f * k, w / (n * 1.9f));
            float cy = h / 2f;
            double t = System.nanoTime() / 1000000.0;
            int am = amber(light), warm = light ? 0xFF8A6A3A : 0xFFF6E7C8, sil = light ? 0xFF6E7F98 : 0xFF9FB0C8;
            for (int i = 0; i < n; i++) {
                float x = (i + 0.5f) * w / n;
                float f = i / (n - 1f);
                float e = (float) Math.sin(Math.PI * (i + 0.5f) / n);
                float env = (float) Math.pow(Math.max(0f, e), 1.15);
                float hv;
                if (active) {
                    float ph = i * 0.62f;
                    float a = Math.abs((float) Math.sin(t * 0.0045 + ph));
                    float b = Math.abs((float) Math.sin(t * 0.0079 + ph * 1.7 + 1.3));
                    hv = env * (0.18f + 0.82f * (0.6f * a + 0.4f * b));
                } else {
                    float s1 = 0.5f + 0.5f * (float) Math.sin(i * 0.87 + 0.5);
                    float s2 = 0.5f + 0.5f * (float) Math.sin(i * 2.1 + 1.8);
                    hv = env * (0.14f + 0.56f * s1 * s2);
                }
                float bh = Math.max(2f * k, hv * h * 0.90f);
                int col = f < 0.34f ? am : f < 0.62f ? mix(am, warm, (f - 0.34f) / 0.28f) : mix(warm, sil, (f - 0.62f) / 0.38f);
                core.setStrokeWidth(bw);
                core.setColor(col);
                glow.setStrokeWidth(bw * 2.8f);
                glow.setColor(Aurora.a(col, light ? 0.16f : 0.24f));
                c.drawLine(x, cy - bh / 2f, x, cy + bh / 2f, glow);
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
            float pad = h * 0.42f, cy = h / 2f, th = Math.max(2.4f * k, h * 0.15f);
            float x0 = pad, x1 = w - pad;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(th);
            p.setColor(light ? 0xFFC9D4E4 : 0xFF33435C);
            c.drawLine(x0, cy, x1, cy, p);
            float fx = x0 + (x1 - x0) * frac;
            if (fx > x0 + 0.5f) {
                p.setShader(new LinearGradient(x0, 0, x1, 0, new int[]{amber(light), goldHi(light)}, null, Shader.TileMode.CLAMP));
                c.drawLine(x0, cy, fx, cy, p);
                p.setShader(null);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0x33000000 : 0x66000000);
            c.drawCircle(fx, cy + 0.8f * k, h * 0.30f, p);
            p.setColor(light ? 0xFFFFFFFF : 0xFFF7FAFF);
            c.drawCircle(fx, cy, h * 0.27f, p);
        }
    }

    // ── miniatura de la galería de temas ──

    static final class Thumb extends View {
        final boolean portrait, light;
        boolean selected;
        private final float s;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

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
            if (stroke != 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw); p.setColor(stroke); c.drawRoundRect(r, rad, rad, p); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float k = s;
            int bgA = light ? 0xFFDCE6F2 : 0xFF0C1A2E, bgB = light ? 0xFFBFD0E4 : 0xFF13294A;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{bgA, bgB}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.18f, h * 0.5f, w * 0.3f, new int[]{light ? 0x2245C4D4 : 0x3345C4D4, 0}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            int card = light ? 0xF0FFFFFF : 0xF2142338, edge = light ? 0x33405C82 : 0x40B9CBE6;
            int txtC = light ? 0xFF15233D : 0xFFF4F7FC, goldC = light ? 0xFFB07A1E : 0xFFF2B54B;
            if (!portrait) {
                // barra superior
                rr(c, w * 0.02f, h * 0.05f, w * 0.12f, h * 0.09f, 4 * k, card, edge, 1 * k);
                rr(c, w * 0.76f, h * 0.06f, w * 0.12f, h * 0.05f, 2 * k, txtC, 0, 0);
                rr(c, w * 0.90f, h * 0.055f, w * 0.05f, h * 0.055f, 2 * k, txtC, 0, 0);
                // velocímetro
                float gr = Math.min(w * 0.115f, h * 0.30f), gx = w * 0.13f, gy = h * 0.44f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(light ? 0xFFE9F0F9 : 0xFF0E1B2E);
                c.drawCircle(gx, gy, gr, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(gr * 0.16f);
                r.set(gx - gr * 0.86f, gy - gr * 0.86f, gx + gr * 0.86f, gy + gr * 0.86f);
                p.setShader(new SweepGradient(gx, gy, new int[]{0xFFEE8238, 0xFF45D4DC, 0xFF6FE0A0, 0xFFF2B54B, 0xFFEE8238}, null));
                c.drawArc(r, 132f, 274f, false, p);
                p.setShader(null);
                p.setStyle(Paint.Style.FILL);
                p.setColor(txtC);
                c.drawCircle(gx, gy, gr * 0.13f, p);
                // tarjeta aceite
                rr(c, w * 0.02f, h * 0.70f, w * 0.22f, h * 0.19f, 6 * k, card, edge, 1 * k);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(gr * 0.10f);
                p.setColor(goldC);
                c.drawCircle(w * 0.07f, h * 0.795f, h * 0.055f, p);
                // clima y buscador
                rr(c, w * 0.27f, h * 0.10f, w * 0.16f, h * 0.13f, 4 * k, card, edge, 1 * k);
                rr(c, w * 0.60f, h * 0.10f, w * 0.15f, h * 0.12f, 4 * k, card, edge, 1 * k);
                // oraciones
                rr(c, w * 0.78f, h * 0.08f, w * 0.20f, h * 0.50f, 6 * k, card, edge, 1 * k);
                rr(c, w * 0.795f, h * 0.16f, w * 0.17f, h * 0.13f, 4 * k, light ? 0x33F2B54B : 0x33F2B54B, goldC, 1 * k);
                for (int i = 0; i < 5; i++) rr(c, w * 0.80f, h * (0.33f + 0.04f * i), w * 0.16f, h * 0.018f, 1 * k, light ? 0xFFD4DEEC : 0xFF2E4262, 0, 0);
                // audio
                rr(c, w * 0.78f, h * 0.62f, w * 0.20f, h * 0.22f, 6 * k, card, edge, 1 * k);
                rr(c, w * 0.80f, h * 0.65f, w * 0.06f, h * 0.16f, 3 * k, light ? 0xFFC8D4E6 : 0xFF2A3B55, 0, 0);
                for (int i = 0; i < 7; i++) {
                    float bh = h * (0.012f + 0.020f * Math.abs((float) Math.sin(i * 0.9 + 0.5)));
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.4f * k);
                    p.setColor(i < 3 ? goldC : (light ? 0xFF8A9AB0 : 0xFFC8D4E6));
                    c.drawLine(w * (0.875f + 0.013f * i), h * 0.72f - bh, w * (0.875f + 0.013f * i), h * 0.72f + bh, p);
                }
                // dock
                rr(c, w * 0.30f, h * 0.88f, w * 0.40f, h * 0.09f, 5 * k, card, edge, 1 * k);
                for (int i = 0; i < 8; i++) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(i == 1 ? 0xFF2F8BF5 : light ? 0xFF5A7196 : 0xFFB9C8DE);
                    c.drawCircle(w * (0.345f + 0.037f * i), h * 0.925f, h * 0.030f, p);
                }
            } else {
                rr(c, w * 0.02f, h * 0.02f, w * 0.16f, h * 0.035f, 4 * k, card, edge, 1 * k);
                rr(c, w * 0.64f, h * 0.025f, w * 0.34f, h * 0.035f, 3 * k, card, edge, 1 * k);
                float gr = Math.min(w * 0.17f, h * 0.14f), gx = w * 0.20f, gy = h * 0.19f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(light ? 0xFFE9F0F9 : 0xFF0E1B2E);
                c.drawCircle(gx, gy, gr, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(gr * 0.16f);
                r.set(gx - gr * 0.86f, gy - gr * 0.86f, gx + gr * 0.86f, gy + gr * 0.86f);
                p.setShader(new SweepGradient(gx, gy, new int[]{0xFFEE8238, 0xFF45D4DC, 0xFF6FE0A0, 0xFFF2B54B, 0xFFEE8238}, null));
                c.drawArc(r, 132f, 274f, false, p);
                p.setShader(null);
                rr(c, w * 0.44f, h * 0.08f, w * 0.54f, h * 0.07f, 4 * k, card, edge, 1 * k);
                rr(c, w * 0.44f, h * 0.17f, w * 0.54f, h * 0.11f, 5 * k, card, edge, 1 * k);
                rr(c, w * 0.03f, h * 0.30f, w * 0.94f, h * 0.34f, 6 * k, card, edge, 1 * k);
                rr(c, w * 0.06f, h * 0.345f, w * 0.88f, h * 0.08f, 4 * k, 0x33F2B54B, goldC, 1 * k);
                for (int i = 0; i < 5; i++) rr(c, w * 0.07f, h * (0.47f + 0.032f * i), w * 0.86f, h * 0.014f, 1 * k, light ? 0xFFD4DEEC : 0xFF2E4262, 0, 0);
                rr(c, w * 0.03f, h * 0.67f, w * 0.94f, h * 0.14f, 6 * k, card, edge, 1 * k);
                rr(c, w * 0.055f, h * 0.70f, w * 0.14f, h * 0.08f, 3 * k, light ? 0xFFC8D4E6 : 0xFF2A3B55, 0, 0);
                for (int i = 0; i < 9; i++) {
                    float bh = h * (0.012f + 0.018f * Math.abs((float) Math.sin(i * 0.9 + 0.5)));
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.6f * k);
                    p.setColor(i < 4 ? goldC : (light ? 0xFF8A9AB0 : 0xFFC8D4E6));
                    c.drawLine(w * (0.30f + 0.024f * i), h * 0.74f - bh, w * (0.30f + 0.024f * i), h * 0.74f + bh, p);
                }
                rr(c, w * 0.10f, h * 0.86f, w * 0.80f, h * 0.085f, 5 * k, card, edge, 1 * k);
                for (int i = 0; i < 8; i++) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(i == 1 ? 0xFF2F8BF5 : light ? 0xFF5A7196 : 0xFFB9C8DE);
                    c.drawCircle(w * (0.20f + 0.085f * i), h * 0.902f, h * 0.020f, p);
                }
            }
            if (selected) rr(c, 0, 0, w, h, 6 * k, 0, 0xFFFF3B4E, 2.4f * k);
        }
    }
}
