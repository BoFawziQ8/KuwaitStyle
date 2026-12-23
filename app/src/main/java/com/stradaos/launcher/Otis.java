package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

/**
 * Tema «OTIS Style» y sus dos variantes: fondo azul noche con una línea dorada arriba y una pestaña en trapecio con el
 * reloj; barra de apps a un costado; mapa con borde dorado; tarjeta de oraciones con la mezquita dorada, la próxima
 * oración y la iqama; reproductor con carátula, visualizador y controles; velocímetro neón y la caja del aceite.
 * «OTIS Style 1» y «OTIS Style 2» usan fibra de carbono, líneas rojas, un tacómetro 0–8 a la izquierda y piezas
 * propias (ver v()).
 */
final class Otis {
    private Otis() { }

    static final String ID = "otis", ID1 = "otis1", ID2 = "otis2", IDW = "jaw";
    static boolean owns(String id) { return ID.equals(id) || ID1.equals(id) || ID2.equals(id) || IDW.equals(id); }
    /** Tema «Kuwait Sky»: mismo armado que OTIS Style con el cielo vivo detrás y la paleta tomada del clima. */
    static boolean sky() { return IDW.equals(Prem.style); }
    /** Variante en uso: 0 = OTIS Style, 1 = OTIS Style 1, 2 = OTIS Style 2. */
    static int v() { return ID1.equals(Prem.style) ? 1 : ID2.equals(Prem.style) ? 2 : 0; }

    static final int GOLD = 0xFFE4BF7A, GOLD_HI = 0xFFF8E3AC, RED = 0xFFFF3B4E, CYAN = 0xFF38C6F4;
    static final int TXT_D = 0xFFF3F7FE, MUT_D = 0xFF93A4C0, SOFT_D = 0xFFC9D4E8;
    static final int TXT_L = 0xFF15233D, MUT_L = 0xFF5E6F8C, SOFT_L = 0xFF33445F;

    /** «Colores del tema» (opcional): usa el color de acento de Apariencia en vez de los colores propios de OTIS. */
    static boolean tint;
    static int acc = 0xFFFE3211;
    static void setTint(boolean on, int accent) { tint = on; acc = 0xFF000000 | accent; }

    private static int mix(int c1, int c2, float t) {
        float u = 1f - t;
        int r = Math.round(((c1 >> 16) & 255) * u + ((c2 >> 16) & 255) * t);
        int g = Math.round(((c1 >> 8) & 255) * u + ((c2 >> 8) & 255) * t);
        int b = Math.round((c1 & 255) * u + (c2 & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
    /** Tono principal: el acento tal cual en oscuro y algo más oscuro en claro para que se lea. */
    static int pri(boolean l) { return l ? mix(acc, 0xFF000000, 0.25f) : acc; }
    static int priHi(boolean l) { return l ? mix(acc, 0xFFFFFFFF, 0.30f) : mix(acc, 0xFFFFFFFF, 0.55f); }
    /** Segundo tono: el acento girado de matiz (lo que antes era cian). */
    private static int secHue() {
        float[] h = new float[3];
        android.graphics.Color.colorToHSV(acc, h);
        h[0] = (h[0] + 157f) % 360f;
        return android.graphics.Color.HSVToColor(h);
    }
    static int sec(boolean l) { return l ? mix(secHue(), 0xFF000000, 0.22f) : secHue(); }
    static int secHi(boolean l) { return l ? mix(secHue(), 0xFFFFFFFF, 0.30f) : mix(secHue(), 0xFFFFFFFF, 0.55f); }
    /** Resplandor de acento: el rojo propio de Style 1/2, el dorado de Style 0 o el acento. */
    static int glow() { return sky() ? Sky.acc(false) : tint ? acc : (v() > 0 ? 0xFFFF3344 : GOLD); }
    /** Fondo de la caja ámbar de la iqama (Style 2), teñida con el acento cuando está activado. */
    static int amberBg(boolean l, boolean top) {
        if (sky()) return top ? (l ? mix(Sky.acc(l), 0xFFFFFFFF, 0.86f) : mix(Sky.acc(false), 0x000000, 0.80f))
                              : (l ? mix(Sky.acc(l), 0xFFFFFFFF, 0.78f) : mix(Sky.acc(false), 0x000000, 0.86f));
        if (tint) return top ? (l ? mix(acc, 0xFFFFFFFF, 0.86f) : mix(acc, 0x000000, 0.82f))
                             : (l ? mix(acc, 0xFFFFFFFF, 0.78f) : mix(acc, 0x000000, 0.88f));
        return l ? (top ? 0xFFFFF6E3 : 0xFFFFEBC8) : (top ? 0xFF2B2213 : 0xFF1C150B);
    }

    static int gold(boolean l) { return sky() ? Sky.acc(l) : tint ? pri(l) : (l ? 0xFFA67B33 : 0xFFE4BF7A); }
    static int goldHi(boolean l) { return sky() ? Sky.accHi(l) : tint ? priHi(l) : (l ? 0xFFC99B45 : 0xFFF8E3AC); }
    static int amber(boolean l) { return sky() ? Sky.warn(l) : tint ? pri(l) : (l ? 0xFFB97A12 : 0xFFF2B14C); }
    static int frame(boolean l) {
        if (sky()) return Sky.frame(l);
        if (tint) {
            if (v() > 0) return l ? mix(acc, 0xFFFFFFFF, 0.45f) : mix(acc, 0xFF16181D, 0.42f);
            return l ? mix(acc, 0x000000, 0.30f) : mix(acc, 0xFFFFFFFF, 0.22f);
        }
        if (v() > 0) return l ? 0xFFB9C1CD : 0xFF3A404B;
        return l ? 0xFFB08A48 : 0xFFCFA961;
    }
    static int cyan(boolean l) { return sky() ? Sky.acc2(l) : tint ? sec(l) : (l ? 0xFF0E8FC4 : 0xFF38C6F4); }
    static int cyanHi(boolean l) { return sky() ? Sky.acc2Hi(l) : tint ? secHi(l) : (l ? 0xFF57C6EE : 0xFFB4ECFF); }
    static int red(boolean l) { return sky() ? Sky.red(l) : tint ? pri(l) : (l ? 0xFFE11D2E : 0xFFFF3B4E); }
    static int txt(boolean l) { return l ? TXT_L : TXT_D; }
    static int mut(boolean l) { return l ? MUT_L : (sky() ? 0xFFA9B9D4 : MUT_D); }
    static int soft(boolean l) { return l ? SOFT_L : SOFT_D; }

    // ── colores de tema (Prem los pide para la barra de eventos, las píldoras, etc.) ──
    static int base(boolean l) { if (sky()) return Sky.base(l); if (v() > 0) return l ? 0xFFECEEF2 : 0xFF08090B; return l ? 0xFFE8EEF6 : 0xFF050B16; }
    static int glass(boolean l) { if (sky()) return Sky.glass(l); if (v() > 0) return l ? 0xCCFFFFFF : 0xE6121418; return l ? 0xCCFFFFFF : 0xCC0E1A2E; }
    static int glassEdge(boolean l) { return frame(l); }
    static int pill(boolean l) { if (sky()) return Sky.pill(l); if (v() > 0) return l ? 0xFFFFFFFF : 0xFF111318; return l ? 0xFFFFFFFF : 0xFF0D1828; }
    static int pillEdge(boolean l) {
        if (sky()) return Sky.pillEdge(l);
        if (v() > 0) return l ? 0xFFC9CFD9 : 0xFF2B3038;
        return tint ? (l ? mix(acc, 0xFFFFFFFF, 0.55f) : mix(acc, 0xFF0D1828, 0.60f)) : (l ? 0xFFD9C08A : 0xFF4A3F2A);
    }
    static int pillIcon(boolean l) {
        if (sky()) return Sky.pillIcon(l);
        if (v() > 0) return l ? 0xFF4A5260 : 0xFFD5DAE2;
        return tint ? (l ? mix(acc, 0x000000, 0.30f) : mix(acc, 0xFFFFFFFF, 0.55f)) : (l ? 0xFF8C6A2C : 0xFFC9D3EA);
    }
    static int softCol(boolean l) { return l ? 0x0F1C2B47 : 0x14FFFFFF; }
    static float mapAlpha(boolean l) { return l ? 0.97f : 1f; }
    static int grain(boolean l) { return sky() ? (l ? 3 : 3) : (l ? 4 : 5); }

    /** Filtro del mapa: tono noche azulado (oscuro) o azul suave (claro). */
    static ColorMatrixColorFilter mapTone(boolean l) {
        ColorMatrix m = new ColorMatrix();
        if (l) {
            m.setSaturation(0.55f);
            ColorMatrix t = new ColorMatrix();
            t.setScale(0.96f, 0.99f, 1.04f, 1f);
            m.postConcat(t);
        } else {
            // mapa nocturno: blanco → azul noche, negro (calles y textos) → azul claro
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

    /** Fondo: degradado azul noche, resplandor azul detrás de la cabecera y cian detrás del velocímetro. */
    static void paint(Canvas c, float w, float h, boolean light, int accent) {
        if (sky()) { Sky.paint(c, w, h, light); return; }
        if (v() > 0) { paintCarbon(c, w, h, light); return; }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        if (light) {
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFFF3F7FC, 0xFFE9EFF8, 0xFFDDE6F2}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.5f, h * 0.08f, w * 0.45f, new int[]{tint ? Aurora.a(acc, 0.16f) : 0x2A9CC4E8, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.84f, h * 0.44f, w * 0.34f, new int[]{tint ? Aurora.a(secHue(), 0.13f) : 0x2218A0D0, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            return;
        }
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF081221, 0xFF0A1526, 0xFF050B16, 0xFF03070F}, new float[]{0f, 0.3f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.5f, h * 0.02f, w * 0.46f, new int[]{tint ? Aurora.a(acc, 0.33f) : 0x552A5C9E, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.84f, h * 0.44f, w * 0.36f, new int[]{tint ? Aurora.a(secHue(), 0.27f) : 0x4438C6F4, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new LinearGradient(0, h * 0.78f, 0, h, new int[]{0x00000000, 0x66000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.78f, w, h, p);
    }

    /** OTIS Style 1/2: fibra de carbono oscura con un resplandor rojo arriba; en modo claro, plata lisa. */
    private static void paintCarbon(Canvas c, float w, float h, boolean light) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        if (light) {
            p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFFF4F6F9, 0xFFE9ECF1, 0xFFDCE0E7}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.86f, h * 0.04f, w * 0.42f, new int[]{tint ? Aurora.a(acc, 0.10f) : 0x1AFF3344, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            weave(c, w, h, 0x0B000000, 0x0AFFFFFF);
            return;
        }
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF17191D, 0xFF0E1013, 0xFF08090B}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(v() == 2 ? w * 0.80f : w * 0.90f, h * 0.03f, w * 0.36f, new int[]{tint ? Aurora.a(acc, 0.20f) : 0x33FF2D3E, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w * 0.08f, h * 0.92f, w * 0.40f, new int[]{tint ? Aurora.a(secHue(), 0.14f) : 0x24123A66, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        weave(c, w, h, 0x14FFFFFF, 0x1A000000);
        p.setShader(new LinearGradient(0, h * 0.80f, 0, h, new int[]{0x00000000, 0x77000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.80f, w, h, p);
    }

    /** Tejido de fibra de carbono: dos familias de diagonales finas que se cruzan. */
    private static void weave(Canvas c, float w, float h, int hiCol, int loCol) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeWidth(2.0f);
        float step = 9f;
        int n = (int) ((w + h) / step) + 2;
        for (int i = 0; i < n; i++) {
            float x = i * step;
            p.setColor((i & 1) == 0 ? hiCol : loCol);
            c.drawLine(x, 0, x - h, h, p);
        }
        for (int i = 0; i < n; i++) {
            float x = i * step - h;
            p.setColor((i & 1) == 0 ? loCol : hiCol);
            c.drawLine(x, 0, x + h, h, p);
        }
    }

    static GradientDrawable box(float radPx, float strokePx, boolean light, int top, int bot, boolean goldEdge) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bot});
        d.setCornerRadius(radPx);
        if (strokePx > 0) d.setStroke(Math.max(1, Math.round(strokePx)), goldEdge ? frame(light) : (light ? 0x22304A70 : 0x33FFFFFF));
        return d;
    }

    // ── tarjeta redondeada con borde dorado ──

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
                p.setColor(0x66000000);
                rr.set(box);
                rr.offset(0, 2 * k);
                c.drawRoundRect(rr, rad, rad, p);
            }
            p.setShader(new LinearGradient(0, box.top, 0, box.bottom,
                light ? (sky() ? new int[]{0xE8FFFFFF, 0xDEEDF4FC, 0xD6E2EEFA}
                               : v() > 0 ? new int[]{0xFFFFFFFF, 0xFFF5F7FA, 0xFFE9EDF2} : new int[]{0xFFFFFFFF, 0xFFF3F7FC, 0xFFE6EDF7})
                      : (sky() ? new int[]{0xA6122748, 0xA80D1F3C, 0xB20A1830}
                               : v() > 0 ? new int[]{0xFF181B21, 0xFF111317, 0xFF0A0C0F} : new int[]{0xFF182B4D, 0xFF101E38, 0xFF0A1528}),
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, rad, rad, p);
            p.setShader(null);
            // brillo de arriba
            p.setStyle(Paint.Style.STROKE);
            rr.set(box);
            rr.inset(Math.max(1f, 1.1f * k), Math.max(1f, 1.1f * k));
            p.setStrokeWidth(Math.max(1f, 1.1f * k));
            p.setColor(light ? 0xCCFFFFFF : (sky() ? 0x26FFFFFF : 0x14FFFFFF));
            c.drawRoundRect(rr, Math.max(1f, rad - 1.1f * k), Math.max(1f, rad - 1.1f * k), p);
            // halo por fuera (dorado o rojo tenue)
            p.setStrokeWidth(5 * k);
            p.setColor(Aurora.a(glow(), v() > 0 ? (light ? 0.05f : 0.10f) : (light ? 0.09f : 0.15f)));
            rr.set(box);
            rr.inset(-2.4f * k, -2.4f * k);
            c.drawRoundRect(rr, rad + 2.4f * k, rad + 2.4f * k, p);
            // borde nítido
            p.setStrokeWidth(Math.max(1.2f * k, 1.15f * k));
            p.setColor(frame(light));
            c.drawRoundRect(box, rad, rad, p);
        }

        @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ── marco dorado sobre el mapa ──

    static final class Frame extends View {
        private final float k;
        private final boolean light;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Frame(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float rad = 20 * k;
            p.setStyle(Paint.Style.STROKE);
            r.set(1.6f * k, 1.6f * k, w - 1.6f * k, h - 1.6f * k);
            p.setStrokeWidth(5f * k);
            p.setColor(Aurora.a(glow(), v() > 0 ? (light ? 0.06f : 0.14f) : (light ? 0.10f : 0.16f)));
            c.drawRoundRect(r, rad, rad, p);
            r.set(1.2f * k, 1.2f * k, w - 1.2f * k, h - 1.2f * k);
            p.setStrokeWidth(Math.max(1.3f * k, 1.4f * k));
            p.setColor((tint || sky()) ? frame(light) : (v() > 0 ? (light ? 0xFFB9C1CD : 0xFF7C8492) : (light ? 0xFFB08A48 : 0xFFE2BE78)));
            c.drawRoundRect(r, rad, rad, p);
        }
    }

    // ── cabecera: línea dorada y pestaña en trapecio ──

    static final class Header extends View {
        private final float k;
        private final boolean light;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path trap = new Path();
        private final RectF r = new RectF();
        private final float[] pts = new float[2];

        Header(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth();
            if (w <= 0) return;
            if (v() > 0) { drawCarbon(c, w); return; }
            if (sky()) { drawSky(c, w); return; }
            float cx = w / 2f, ly = 30 * k;
            // línea dorada a todo lo ancho (se apaga en las puntas)
            int edge = Aurora.a(tint ? acc : GOLD, 0f), mid = tint ? mix(acc, priHi(light), 0.55f) : (light ? 0xFFD9B060 : 0xFFE8C684), hi = tint ? priHi(light) : (light ? 0xFFE6C47E : GOLD_HI);
            LinearGradient lg = new LinearGradient(0, 0, w, 0, new int[]{edge, mid, hi, mid, edge}, new float[]{0f, 0.16f, 0.5f, 0.84f, 1f}, Shader.TileMode.CLAMP);
            p.setStyle(Paint.Style.STROKE);
            p.setShader(lg);
            p.setStrokeWidth(9 * k);
            p.setAlpha(light ? 40 : 70);
            c.drawLine(0, ly, w, ly, p);
            p.setAlpha(255);
            p.setStrokeWidth(2.2f * k);
            c.drawLine(0, ly, w, ly, p);
            p.setShader(null);
            // resplandor bajo la pestaña
            float sc = Math.min(1f, w / (1024f * k) + 0.10f);
            float topW = 344 * k * sc, botW = 244 * k * sc, hh = 64 * k;
            float rad = 11 * k;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, ly + hh, 120 * k, new int[]{Aurora.a(tint ? priHi(light) : GOLD_HI, light ? 0.22f : 0.34f), 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, ly + hh, 120 * k, p);
            // trapecio
            float l0 = cx - topW / 2, r0 = cx + topW / 2, y0 = ly;
            float l1 = cx - botW / 2, r1 = cx + botW / 2, y1 = ly + hh;
            trap.reset();
            trap.moveTo(l0 + 3 * k, y0);
            trap.lineTo(r0 - 3 * k, y0);
            trap.quadTo(r0, y0, r0 - 1.5f * k, y0 + 3.5f * k);
            float rdx = r1 - r0, rdy = y1 - y0, rl = (float) Math.hypot(rdx, rdy);
            trap.lineTo(r1 - rdx / rl * rad, y1 - rdy / rl * rad);
            trap.quadTo(r1, y1, r1 - rad, y1);
            trap.lineTo(l1 + rad, y1);
            trap.quadTo(l1, y1, l1 + rdx / rl * rad, y1 - rdy / rl * rad);
            trap.lineTo(l0 + 1.5f * k, y0 + 3.5f * k);
            trap.quadTo(l0, y0, l0 + 3 * k, y0);
            trap.close();
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, y0, 0, y1,
                light ? new int[]{0xFFFDFEFF, 0xFFE9F0FA, 0xFFDCE6F4} : new int[]{0xFF34507C, 0xFF1E3255, 0xFF12203A},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(trap, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(8 * k);
            p.setColor(Aurora.a(tint ? priHi(light) : GOLD_HI, light ? 0.16f : 0.24f));
            c.drawPath(trap, p);
            p.setStrokeWidth(3.4f * k);
            p.setColor(Aurora.a(tint ? priHi(light) : GOLD_HI, light ? 0.34f : 0.48f));
            c.drawPath(trap, p);
            p.setStrokeWidth(Math.max(1.4f * k, 1.5f * k));
            final int hEdge = tint ? pri(light) : (light ? 0xFFB08A48 : 0xFFB8934E);
            p.setShader(new LinearGradient(l0, 0, r0, 0, new int[]{hEdge, hi, hEdge}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(trap, p);
            p.setShader(null);
        }

        /** OTIS Style 1/2: línea roja con resplandor y pestaña de vidrio oscuro. */
        private void drawCarbon(Canvas c, float w) {
            float cx = w / 2f, ly = 30 * k;
            int rd = tint ? acc : 0xFFFF3344, hi = tint ? priHi(light) : 0xFFFF8A94;
            LinearGradient lg = new LinearGradient(0, 0, w, 0,
                new int[]{Aurora.a(rd, 0f), Aurora.a(rd, light ? 0.55f : 0.85f), hi, Aurora.a(rd, light ? 0.55f : 0.85f), Aurora.a(rd, 0f)},
                new float[]{0f, 0.34f, 0.5f, 0.66f, 1f}, Shader.TileMode.CLAMP);
            p.setStyle(Paint.Style.STROKE);
            p.setShader(lg);
            p.setStrokeWidth(8 * k);
            p.setAlpha(light ? 30 : 52);
            c.drawLine(0, ly, w, ly, p);
            p.setAlpha(255);
            p.setStrokeWidth(1.8f * k);
            c.drawLine(0, ly, w, ly, p);
            p.setShader(null);
            float sc = Math.min(1f, w / (1024f * k) + 0.10f);
            float topW = 344 * k * sc, botW = 244 * k * sc, hh = (v() == 2 ? 54 : 62) * k, rad = 10 * k;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, ly + hh, 120 * k, new int[]{Aurora.a(rd, light ? 0.10f : 0.22f), 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, ly + hh, 120 * k, p);
            float l0 = cx - topW / 2, r0 = cx + topW / 2, y0 = ly;
            float l1 = cx - botW / 2, r1 = cx + botW / 2, y1 = ly + hh;
            trap.reset();
            trap.moveTo(l0 + 3 * k, y0);
            trap.lineTo(r0 - 3 * k, y0);
            trap.quadTo(r0, y0, r0 - 1.5f * k, y0 + 3.5f * k);
            float rdx = r1 - r0, rdy = y1 - y0, rl = (float) Math.hypot(rdx, rdy);
            trap.lineTo(r1 - rdx / rl * rad, y1 - rdy / rl * rad);
            trap.quadTo(r1, y1, r1 - rad, y1);
            trap.lineTo(l1 + rad, y1);
            trap.quadTo(l1, y1, l1 + rdx / rl * rad, y1 - rdy / rl * rad);
            trap.lineTo(l0 + 1.5f * k, y0 + 3.5f * k);
            trap.quadTo(l0, y0, l0 + 3 * k, y0);
            trap.close();
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, y0, 0, y1,
                light ? new int[]{0xFFFDFEFF, 0xFFEEF0F4, 0xFFE0E4EA} : new int[]{0xFF262A31, 0xFF17191E, 0xFF0D0F12},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(trap, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(7 * k);
            p.setColor(Aurora.a(rd, light ? 0.10f : 0.22f));
            c.drawPath(trap, p);
            p.setStrokeWidth(2.6f * k);
            p.setColor(Aurora.a(hi, light ? 0.20f : 0.36f));
            c.drawPath(trap, p);
            p.setStrokeWidth(Math.max(1.2f * k, 1.3f * k));
            p.setColor(tint ? frame(light) : (light ? 0xFFB9C1CD : 0xFF5A6170));
            c.drawPath(trap, p);
        }

        /** Kuwait Sky: línea del color del cielo y pestaña de vidrio que deja ver las nubes. */
        private void drawSky(Canvas c, float w) {
            float cx = w / 2f, ly = 30 * k;
            int sc0 = Sky.acc(light), shi = Sky.accHi(light);
            int edge = Aurora.a(sc0, 0f), mid = Sky.mix(sc0, 0xFFFFFFFF, light ? 0.15f : 0.25f);
            p.setStyle(Paint.Style.STROKE);
            p.setShader(new LinearGradient(0, 0, w, 0, new int[]{edge, mid, shi, mid, edge}, new float[]{0f, 0.16f, 0.5f, 0.84f, 1f}, Shader.TileMode.CLAMP));
            p.setStrokeWidth(9 * k);
            p.setAlpha(light ? 44 : 76);
            c.drawLine(0, ly, w, ly, p);
            p.setAlpha(255);
            p.setStrokeWidth(2.2f * k);
            c.drawLine(0, ly, w, ly, p);
            p.setShader(null);
            float sc = Math.min(1f, w / (1024f * k) + 0.10f);
            float topW = 344 * k * sc, botW = 244 * k * sc, hh = 64 * k;
            float rad = 11 * k;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, ly + hh, 120 * k, new int[]{Aurora.a(shi, light ? 0.22f : 0.32f), 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, ly + hh, 120 * k, p);
            float l0 = cx - topW / 2, r0 = cx + topW / 2, y0 = ly;
            float l1 = cx - botW / 2, r1 = cx + botW / 2, y1 = ly + hh;
            trap.reset();
            trap.moveTo(l0 + 3 * k, y0);
            trap.lineTo(r0 - 3 * k, y0);
            trap.quadTo(r0, y0, r0 - 1.5f * k, y0 + 3.5f * k);
            float rdx = r1 - r0, rdy = y1 - y0, rl = (float) Math.hypot(rdx, rdy);
            trap.lineTo(r1 - rdx / rl * rad, y1 - rdy / rl * rad);
            trap.quadTo(r1, y1, r1 - rad, y1);
            trap.lineTo(l1 + rad, y1);
            trap.quadTo(l1, y1, l1 + rdx / rl * rad, y1 - rdy / rl * rad);
            trap.lineTo(l0 + 1.5f * k, y0 + 3.5f * k);
            trap.quadTo(l0, y0, l0 + 3 * k, y0);
            trap.close();
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, y0, 0, y1,
                light ? new int[]{0xE8FFFFFF, 0xDCEBF4FD, 0xCEE0EDF9} : new int[]{0x9E1A3258, 0x960F2040, 0x8E0A1730},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(trap, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(8 * k);
            p.setColor(Aurora.a(shi, light ? 0.16f : 0.24f));
            c.drawPath(trap, p);
            p.setStrokeWidth(3.4f * k);
            p.setColor(Aurora.a(shi, light ? 0.32f : 0.44f));
            c.drawPath(trap, p);
            p.setStrokeWidth(Math.max(1.4f * k, 1.5f * k));
            p.setShader(new LinearGradient(l0, 0, r0, 0, new int[]{sc0, shi, sc0}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(trap, p);
            p.setShader(null);
        }
    }

    // ── barras de señal ──

    static final class Signal extends View {
        private final float k;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private int level = 0;
        private int color = Main.TEXT;

        Signal(Context c, float scale) {
            super(c);
            k = scale;
            p.setColor(color);
        }

        void setColor(int c) {
            if (color != c) { color = c; invalidate(); }
        }

        void setLevel(int l) {
            l = Math.max(0, Math.min(4, l));
            if (l != level) { level = l; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float gap = w * 0.10f, bw = (w - 3 * gap) / 4f, rad = bw * 0.4f;
            for (int i = 0; i < 4; i++) {
                float bh = h * (0.32f + 0.226f * i);
                float x = i * (bw + gap);
                r.set(x, h - bh, x + bw, h);
                p.setColor(color);
                p.setAlpha(i < level ? 255 : 70);
                c.drawRoundRect(r, rad, rad, p);
            }
        }
    }

    // ── icono de calendario dorado ──

    static final class Cal extends View {
        private final float k;
        private final int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Cal(Context c, float scale, int color) {
            super(c);
            k = scale;
            this.color = color;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            p.setColor(color);
            p.setStrokeWidth(Math.max(1.2f * k, 1.4f * k));
            r.set(1.2f * k, 2.6f * k, w - 1.2f * k, h - 1.2f * k);
            c.drawRoundRect(r, 2.4f * k, 2.4f * k, p);
            c.drawLine(1.6f * k, 5.2f * k, w - 1.6f * k, 5.2f * k, p);
            c.drawLine(w * 0.30f, 1.2f * k, w * 0.30f, 3.6f * k, p);
            c.drawLine(w * 0.70f, 1.2f * k, w * 0.70f, 3.6f * k, p);
            p.setStyle(Paint.Style.FILL);
            for (int row = 0; row < 2; row++) for (int col = 0; col < 3; col++) {
                c.drawCircle(w * (0.30f + 0.20f * col), h * (0.58f + 0.20f * row), 0.9f * k, p);
            }
        }
    }

    // ── brújula redonda ──

    static final class Compass extends View {
        private final float k;
        private final boolean light;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path n = new Path(), s = new Path();

        Compass(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f, rad = Math.min(w, h) / 2f - 1.5f * k;
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0xFFFFFFFF : 0xFF0E1A2E);
            c.drawCircle(cx, cy, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.3f * k, 1.5f * k));
            p.setColor(frame(light));
            c.drawCircle(cx, cy, rad, p);
            p.setStrokeWidth(1.3f * k);
            p.setColor(light ? 0xFF3A4C6A : 0xFFE6EEFA);
            c.drawCircle(cx, cy, rad * 0.70f, p);
            p.setStyle(Paint.Style.FILL);
            n.reset();
            n.moveTo(cx, cy - rad * 0.56f);
            n.lineTo(cx - rad * 0.17f, cy);
            n.lineTo(cx + rad * 0.17f, cy);
            n.close();
            p.setColor(red(light));
            c.drawPath(n, p);
            s.reset();
            s.moveTo(cx, cy + rad * 0.56f);
            s.lineTo(cx - rad * 0.17f, cy);
            s.lineTo(cx + rad * 0.17f, cy);
            s.close();
            p.setColor(light ? 0xFF8494AE : 0xFFDCE5F2);
            c.drawPath(s, p);
            p.setColor(light ? 0xFF15233D : 0xFFFFFFFF);
            c.drawCircle(cx, cy, 1.6f * k, p);
        }
    }

    // ── silueta de mezquita dorada con resplandor ──

    static final class Mosque extends View {
        private final float k;
        private final boolean light;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path sil = new Path(), tmp = new Path(), cres = new Path(), cre2 = new Path();
        private final RectF r = new RectF(), rc = new RectF(), rc2 = new RectF();

        Mosque(Context c, float scale, boolean light) {
            super(c);
            k = scale;
            this.light = light;
        }

        private void onion(float cx, float baseY, float half, float hi, Path dst) {
            dst.moveTo(cx - half, baseY);
            dst.cubicTo(cx - half * 1.32f, baseY - hi * 0.34f, cx - half * 0.96f, baseY - hi * 0.72f, cx, baseY - hi);
            dst.cubicTo(cx + half * 0.96f, baseY - hi * 0.72f, cx + half * 1.32f, baseY - hi * 0.34f, cx + half, baseY);
            dst.close();
        }

        private void minaret(float cx, float by, float bh, float mw) {
            tmp.reset();
            r.set(cx - mw / 2, by - bh * 0.86f, cx + mw / 2, by);
            tmp.addRoundRect(r, mw * 0.2f, mw * 0.2f, Path.Direction.CW);
            // balcón
            r.set(cx - mw * 0.78f, by - bh * 0.88f, cx + mw * 0.78f, by - bh * 0.81f);
            tmp.addRoundRect(r, mw * 0.15f, mw * 0.15f, Path.Direction.CW);
            // cúpula pequeña
            onion(cx, by - bh * 0.88f, mw * 0.62f, bh * 0.13f, tmp);
            sil.addPath(tmp);
            // aguja
            r.set(cx - 0.7f * k, by - bh * 1.06f, cx + 0.7f * k, by - bh * 0.96f);
            sil.addRect(r, Path.Direction.CW);
            r.set(cx - 1.5f * k, by - bh * 1.09f, cx + 1.5f * k, by - bh * 1.06f);
            sil.addRect(r, Path.Direction.CW);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w / 2f, by = h - 2 * k, hh = h - 4 * k;
            sil.reset();
            tmp.reset();
            // plataforma
            r.set(w * 0.05f, by - hh * 0.10f, w * 0.95f, by);
            sil.addRoundRect(r, 2 * k, 2 * k, Path.Direction.CW);
            // cuerpo central
            r.set(cx - w * 0.23f, by - hh * 0.42f, cx + w * 0.23f, by - hh * 0.10f);
            sil.addRect(r, Path.Direction.CW);
            // cúpula central
            onion(cx, by - hh * 0.42f, w * 0.185f, hh * 0.36f, sil);
            // cúpulas laterales
            onion(cx - w * 0.275f, by - hh * 0.40f, w * 0.070f, hh * 0.17f, sil);
            onion(cx + w * 0.275f, by - hh * 0.40f, w * 0.070f, hh * 0.17f, sil);
            // alminares
            minaret(cx - w * 0.40f, by - hh * 0.10f, hh * 0.82f, w * 0.050f);
            minaret(cx + w * 0.40f, by - hh * 0.10f, hh * 0.82f, w * 0.050f);
            // media luna y asta
            float topY = by - hh * 0.78f;
            r.set(cx - 0.7f * k, topY - hh * 0.09f, cx + 0.7f * k, topY + 1 * k);
            sil.addRect(r, Path.Direction.CW);
            float cr = Math.max(2.4f * k, hh * 0.050f);
            float ccx = cx, ccy = topY - hh * 0.13f;
            cres.reset();
            rc.set(ccx - cr, ccy - cr, ccx + cr, ccy + cr);
            cres.arcTo(rc, 62, 236, true);
            rc2.set(ccx - cr * 0.45f - cr * 0.80f, ccy - cr * 0.80f, ccx - cr * 0.45f + cr * 0.80f, ccy + cr * 0.80f);
            cre2.reset();
            cre2.addArc(rc2, 150, 240);
            // media luna: arco exterior + arco interior recortado (relleno par-impar)
            Path m = new Path();
            m.setFillType(Path.FillType.EVEN_ODD);
            rc.set(ccx - cr, ccy - cr, ccx + cr, ccy + cr);
            m.addArc(rc, 55, 250);
            m.close();
            rc2.set(ccx + cr * 0.36f - cr * 0.92f, ccy - cr * 0.92f, ccx + cr * 0.36f + cr * 0.92f, ccy + cr * 0.92f);
            m.addArc(rc2, 305, -250);
            m.close();
            sil.addPath(m);
            // alambre delgado: el contorno del arco se une con la cúpula
            r.set(cx - 1.1f * k, topY - 1 * k, cx + 1.1f * k, topY + 2 * k);
            sil.addRect(r, Path.Direction.CW);
            // resplandor
            int gcol = gold(light);
            int gHi = sky() ? Sky.accHi(light) : tint ? priHi(light) : GOLD_HI;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(11 * k);
            p.setColor(Aurora.a(gHi, light ? 0.10f : 0.13f));
            c.drawPath(sil, p);
            p.setStrokeWidth(5.5f * k);
            p.setColor(Aurora.a(gHi, light ? 0.16f : 0.22f));
            c.drawPath(sil, p);
            // relleno dorado (el alfa de setColor de los trazos se queda pegado: hay que volver a 255)
            p.setStyle(Paint.Style.FILL);
            p.setAlpha(255);
            p.setShader(new LinearGradient(0, 0, 0, h,
                sky() ? (light ? new int[]{mix(Sky.acc(true), 0xFFFFFFFF, 0.08f), mix(Sky.acc(true), 0x000000, 0.12f)}
                               : new int[]{Sky.accHi(false), mix(Sky.acc(false), 0xFFFFFFFF, 0.35f), mix(Sky.acc(false), 0xFF000000, 0.12f)})
                : tint ? (light ? new int[]{mix(acc, 0xFFFFFFFF, 0.06f), mix(acc, 0x000000, 0.28f)}
                             : new int[]{mix(acc, 0xFFFFFFFF, 0.55f), mix(acc, 0xFFFFFFFF, 0.18f), mix(acc, 0x000000, 0.15f)})
                     : (light ? new int[]{0xFFD0A551, 0xFFB08A48} : new int[]{0xFFF6DFA4, 0xFFC59A50, 0xFFA8813F}),
                light ? new float[]{0f, 1f} : new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawPath(sil, p);
            p.setShader(null);
        }
    }

    // ── visualizador de ondas (franja espejada) ──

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
            if (active != on) {
                active = on;
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            int n = Math.max(15, Math.round(w / (7.2f * k)));
            if ((n & 1) == 0) n++;
            float bw = Math.max(1.8f * k, w / (n * 1.9f));
            float cy = h / 2f;
            double t = System.nanoTime() / 1000000.0;
            int gc = gold(light), cc = cyan(light), vv = v();
            float mid = (n - 1) / 2f;
            for (int i = 0; i < n; i++) {
                float x = (i + 0.5f) * w / n;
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
                float d = Math.abs(i - mid) / mid;
                int col;
                if (vv == 1) col = i < mid ? cc : red(light);                                            // Style 1: cian | rojo
                else if (vv == 2) col = i < mid ? red(light) : (tint ? sec(light) : (light ? 0xFF9AA3B0 : 0xFFE6E9EE));        // Style 2: rojo | blanco
                else if (sky()) col = d < 0.34f ? gc : (d < 0.72f ? cc : mix(cc, 0xFFFFFFFF, light ? 0.45f : 0.70f));
                else col = d < 0.34f ? gc : (d < 0.72f ? cc : (tint ? mix(cc, 0xFFFFFFFF, light ? 0.40f : 0.65f) : (light ? 0xFF7E95B8 : 0xFFE3EEFB)));
                core.setStrokeWidth(bw);
                core.setColor(col);
                core.setAlpha(light ? 235 : 255);
                glow.setStrokeWidth(bw * 2.8f);
                glow.setColor(Aurora.a(col, light ? 0.16f : 0.26f));
                c.drawLine(x, cy - bh / 2f, x, cy + bh / 2f, glow);
                c.drawLine(x, cy - bh / 2f, x, cy + bh / 2f, core);
            }
            if (active) postInvalidateOnAnimation();
        }
    }

    // ── velocímetro neón ──

    static final class Gauge extends View {
        private static final float START = 140f, SWEEP = 260f, TAU = 0.16f;
        private final float k;
        private boolean light;
        private boolean mph;
        private int limit;
        private boolean ok;
        private float target, val;
        private long lastT;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Gauge(Context c, float scale) {
            super(c);
            k = scale;
            tp.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        }

        void setTheme(boolean light) { this.light = light; invalidate(); }
        void setUnit(boolean mph) { if (this.mph != mph) { this.mph = mph; invalidate(); } }
        void setLimit(int l) { limit = l; }
        void setSpeed(float v, boolean hasFix) {
            ok = hasFix;
            float mx = mph ? 120f : 200f;
            float t = hasFix ? Math.max(0f, Math.min(mx, v)) : 0f;
            if (Math.abs(t - target) > 0.01f || !hasFix) {
                target = t;
                if (lastT == 0) lastT = SystemClock.uptimeMillis() - 16;
                postInvalidateOnAnimation();
            }
        }

        private void arc(Canvas c, float rad, float a0, float a1, float wdt, int col, float glowA) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            r.set(getWidth() / 2f - rad, getHeight() * 0.46f - rad, getWidth() / 2f + rad, getHeight() * 0.46f + rad);
            if (glowA > 0) {
                p.setStrokeWidth(wdt * 3.6f);
                p.setColor(Aurora.a(col, glowA));
                c.drawArc(r, a0, a1 - a0, false, p);
                p.setStrokeWidth(wdt * 1.9f);
                p.setColor(Aurora.a(col, Math.min(1f, glowA * 1.9f)));
                c.drawArc(r, a0, a1 - a0, false, p);
            }
            p.setStrokeWidth(wdt);
            p.setColor(col);
            c.drawArc(r, a0, a1 - a0, false, p);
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
            if (v() > 0) { drawTach(c, w, h); return; }

            float R = Math.min(w * 0.46f, h * 0.435f);
            float cx = w / 2f, cy = h * 0.46f;
            float max = mph ? 120f : 200f;
            int cyCol = cyan(light), cyHi = cyanHi(light), rd = red(light), goldCol = gold(light);
            int txtCol = txt(light), mutCol = mut(light), faceA = light ? 0xFFF4F8FE : 0xFF1A2B47, faceB = light ? 0xFFDBE5F3 : 0xFF0A1424;
            // resplandor exterior
            p.setStyle(Paint.Style.STROKE);
            r.set(cx - R, cy - R, cx + R, cy + R);
            p.setStrokeWidth(R * 0.20f);
            p.setColor(Aurora.a(cyCol, light ? 0.07f : 0.10f));
            c.drawCircle(cx, cy, R * 0.88f, p);
            p.setStrokeWidth(R * 0.11f);
            p.setColor(Aurora.a(cyCol, light ? 0.11f : 0.17f));
            c.drawCircle(cx, cy, R * 0.88f, p);
            // cara
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, R * 1.05f,
                sky() ? (light ? new int[]{0xFFFFFEFC, 0xFFEEF5FD, 0xFFDCE8F6} : new int[]{0xE01C3259, 0xDA112443, 0xD40A1830})
                      : (light ? new int[]{0xFFFFFFFF, 0xFFE9F0FA, 0xFFD3DFF0} : new int[]{0xFF1C304F, 0xFF0F1C32, 0xFF081120}),
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * 0.985f, p);
            p.setShader(null);
            // aro exterior cian
            float rOut = R * 0.90f;
            float a0 = START, a1 = START + SWEEP;
            arc(c, rOut, a0, a1, R * 0.026f, cyCol, light ? 0.18f : 0.30f);
            // marcas
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.BUTT);
            for (int v = 0; v <= (int) max; v += 5) {
                float ang = START + SWEEP * (v / max);
                double ra = Math.toRadians(ang);
                boolean major = v % 20 == 0, label = v % 40 == 0;
                float r0 = R * 0.928f, r1 = R * (label ? 0.988f : major ? 0.972f : 0.955f);
                p.setStrokeWidth(label ? Math.max(1.5f * k, R * 0.014f) : Math.max(1.1f * k, R * 0.009f));
                p.setColor(Aurora.a(cyHi, label ? 0.95f : major ? 0.75f : 0.42f));
                c.drawLine(cx + (float) (r0 * Math.cos(ra)), cy + (float) (r0 * Math.sin(ra)),
                    cx + (float) (r1 * Math.cos(ra)), cy + (float) (r1 * Math.sin(ra)), p);
            }
            // números
            tp.setStyle(Paint.Style.FILL);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTextSize(R * 0.105f);
            tp.setColor((tint || sky()) ? mut(light) : (light ? 0xFF3E5578 : 0xFFB9D0EC));
            for (int v = 0; v <= (int) max; v += 40) {
                float ang = START + SWEEP * (v / max);
                double ra = Math.toRadians(ang);
                float rx = cx + (float) (R * 0.745f * Math.cos(ra)), ry = cy + (float) (R * 0.745f * Math.sin(ra));
                c.drawText(String.valueOf(v), rx, ry - (tp.descent() + tp.ascent()) / 2f, tp);
            }
            // zona roja exterior e interior
            float redStart = max * 0.64f;
            arc(c, R * 0.965f, START + SWEEP * (redStart / max), a1, R * 0.020f, rd, 0.30f);
            float redIn = max * 0.44f;
            arc(c, R * 0.60f, START + SWEEP * (redIn / max), a1, R * 0.020f, rd, 0.26f);
            // aro interior cian (resto)
            arc(c, R * 0.60f, a0, START + SWEEP * (redIn / max), R * 0.015f, cyCol, light ? 0.12f : 0.22f);
            // marcador de la velocidad actual
            float va = START + SWEEP * (Math.max(0f, Math.min(max, val)) / max);
            double vra = Math.toRadians(va);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Aurora.a(cyHi, 0.35f));
            c.drawCircle(cx + (float) (rOut * Math.cos(vra)), cy + (float) (rOut * Math.sin(vra)), R * 0.050f, p);
            p.setColor(tint ? (light ? sec(true) : mix(acc, 0xFFFFFFFF, 0.70f)) : (light ? 0xFF0FA3D8 : 0xFFFFFFFF));
            c.drawCircle(cx + (float) (rOut * Math.cos(vra)), cy + (float) (rOut * Math.sin(vra)), R * 0.026f, p);
            // número grande
            tp.setTextSize(R * 0.46f);
            tp.setColor(tint ? (light ? mix(secHue(), 0x000000, 0.35f) : mix(secHue(), 0xFFFFFFFF, 0.35f)) : sky() ? Sky.acc2Hi(light) : (light ? 0xFF0A6E96 : 0xFF57C8F2));
            tp.setAlpha(70);
            tp.setStyle(Paint.Style.STROKE);
            tp.setStrokeWidth(3 * k);
            c.drawText(String.valueOf(Math.round(val)), cx, cy - R * 0.03f - (tp.descent() + tp.ascent()) / 2f, tp);
            tp.setAlpha(255);
            tp.setStyle(Paint.Style.FILL);
            tp.setColor(txtCol);
            c.drawText(String.valueOf(Math.round(val)), cx, cy - R * 0.03f - (tp.descent() + tp.ascent()) / 2f, tp);
            tp.setTextSize(R * 0.105f);
            tp.setColor((tint || sky()) ? mut(light) : (light ? 0xFF41597C : 0xFFB6CCE8));
            c.drawText(mph ? "mph" : "km/h", cx, cy + R * 0.215f, tp);
            // barra segmentada inferior (1 … 0)
            float byy = Math.min(h - 12 * k, cy + R * 1.105f);
            int segs = 8;
            float segW = R * 0.062f, segGap = R * 0.024f, tot = segs * segW + (segs - 1) * segGap;
            float bx = cx - tot / 2f;
            int lit = ok ? Math.max(1, Math.min(segs, 1 + Math.round(val / max * (segs - 1)))) : 1;
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < segs; i++) {
                r.set(bx + i * (segW + segGap), byy - R * 0.026f, bx + i * (segW + segGap) + segW, byy + R * 0.026f);
                p.setColor(i < lit ? (i < lit - 1 ? goldCol : cyHi) : (light ? 0xFFBFCADD : 0xFF22344F));
                c.drawRoundRect(r, R * 0.018f, R * 0.018f, p);
            }
            tp.setTextSize(R * 0.085f);
            tp.setColor(mutCol);
            c.drawText("1", bx - R * 0.085f, byy - (tp.descent() + tp.ascent()) / 2f, tp);
            c.drawText("0", bx + tot + R * 0.085f, byy - (tp.descent() + tp.ascent()) / 2f, tp);
        }

        private void tachArc(Canvas c, float cx, float cy, float rad, float s0, float e0, float wdt, int col) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            r.set(cx - rad, cy - rad, cx + rad, cy + rad);
            p.setStrokeWidth(wdt * 3.4f);
            p.setColor(Aurora.a(col, light ? 0.14f : 0.24f));
            c.drawArc(r, s0, e0 - s0, false, p);
            p.setStrokeWidth(wdt * 1.9f);
            p.setColor(Aurora.a(col, light ? 0.26f : 0.42f));
            c.drawArc(r, s0, e0 - s0, false, p);
            p.setStrokeWidth(wdt);
            p.setColor(col);
            c.drawArc(r, s0, e0 - s0, false, p);
        }

        /** Tacómetro 0–8 de OTIS Style 1 y 2: arcos de color, aguja roja y la velocidad en el centro. */
        private void drawTach(Canvas c, float w, float h) {
            int vv = v();
            float R = Math.min(w * 0.47f, h * 0.43f);
            float cx = w / 2f, cy = vv == 1 ? h * 0.5f : h * 0.455f;
            float max = mph ? 120f : 200f;
            float cur = Math.max(0f, Math.min(max, val));
            int cyCol = cyan(light), rd = red(light), txtCol = txt(light), mutCol = mut(light);
            int faceA = light ? 0xFFFFFFFF : 0xFF17191E, faceB = light ? 0xFFE3E7EE : 0xFF0C0E11, faceC = light ? 0xFFD5DAE2 : 0xFF060709;
            float a0 = 135f, sweep = 270f;
            // resplandor exterior
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(R * 0.16f);
            p.setColor(Aurora.a(rd, light ? 0.06f : 0.10f));
            c.drawCircle(cx, cy, R * 0.96f, p);
            // cara
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(cx, cy, R * 1.05f, new int[]{faceA, faceB, faceC}, new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * 0.985f, p);
            p.setShader(null);
            // aro exterior plateado con marcas
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStrokeWidth(Math.max(1.4f * k, R * 0.020f));
            p.setColor(light ? 0xFF98A2B0 : 0xFF8C95A2);
            c.drawCircle(cx, cy, R * 0.965f, p);
            for (int i = 0; i <= 80; i++) {
                float ang = a0 + sweep * (i / 80f);
                double ra = Math.toRadians(ang);
                boolean major = i % 10 == 0, mid = i % 5 == 0;
                boolean redZone = i / 10f >= (vv == 2 ? 6f : 7f);
                float r0 = R * 0.945f, r1 = R * (major ? 0.875f : mid ? 0.905f : 0.925f);
                p.setStrokeWidth(major ? Math.max(1.6f * k, R * 0.017f) : Math.max(1f * k, R * 0.008f));
                p.setColor(redZone ? Aurora.a(rd, major ? 0.95f : 0.7f) : Aurora.a(light ? 0xFF3A4250 : 0xFFFFFFFF, major ? 0.95f : 0.5f));
                c.drawLine(cx + (float) (r0 * Math.cos(ra)), cy + (float) (r0 * Math.sin(ra)),
                    cx + (float) (r1 * Math.cos(ra)), cy + (float) (r1 * Math.sin(ra)), p);
            }
            // aro interior rojo
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            r.set(cx - R * 0.80f, cy - R * 0.80f, cx + R * 0.80f, cy + R * 0.80f);
            p.setStrokeWidth(Math.max(1.2f * k, R * 0.012f));
            p.setColor(Aurora.a(rd, light ? 0.65f : 0.85f));
            c.drawArc(r, a0, sweep, false, p);
            // arcos de color: Style 1 rojo-izquierda / cian-derecha; Style 2 cian-izquierda / rojo-derecha
            tachArc(c, cx, cy, R * 0.90f, vv == 1 ? 186f : 192f, vv == 1 ? 258f : 256f, R * 0.032f, vv == 1 ? rd : cyCol);
            tachArc(c, cx, cy, R * 0.90f, 282f, vv == 1 ? 354f : 350f, R * 0.032f, vv == 1 ? cyCol : rd);
            // números 0..8
            tp.setStyle(Paint.Style.FILL);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTextSize(R * 0.108f);
            for (int i = 0; i <= 8; i++) {
                float ang = a0 + sweep * (i / 8f);
                double ra = Math.toRadians(ang);
                float rx = cx + (float) (R * 0.655f * Math.cos(ra)), ry = cy + (float) (R * 0.655f * Math.sin(ra));
                boolean hot = i == 0 || (vv == 2 ? i >= 6 : i >= 7);
                tp.setColor(hot ? (vv == 2 && i >= 6 ? (tint ? sec(light) : 0xFFFF5A2E) : rd) : txtCol);
                c.drawText(String.valueOf(i), rx, ry - (tp.descent() + tp.ascent()) / 2f, tp);
            }
            if (vv == 2) {
                // letras H R / G E alrededor del cuadrante
                tp.setTextSize(R * 0.075f);
                tp.setColor(mutCol);
                float[] lAng = {214f, 326f, 146f, 394f};
                String[] lc = {"H", "R", "G", "E"};
                for (int i = 0; i < lc.length; i++) {
                    double ra = Math.toRadians(lAng[i]);
                    float rx = cx + (float) (R * 0.88f * Math.cos(ra)), ry = cy + (float) (R * 0.88f * Math.sin(ra));
                    c.drawText(lc[i], rx, ry - (tp.descent() + tp.ascent()) / 2f, tp);
                }
            }
            // aguja roja (0–8)
            float rpm = cur / max * 8f;
            double nra = Math.toRadians(a0 + sweep * (rpm / 8f));
            float nx1 = cx + (float) (R * 0.70f * Math.cos(nra)), ny1 = cy + (float) (R * 0.70f * Math.sin(nra));
            float nx0 = cx - (float) (R * 0.12f * Math.cos(nra)), ny0 = cy - (float) (R * 0.12f * Math.sin(nra));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(R * 0.075f);
            p.setColor(Aurora.a(rd, light ? 0.14f : 0.22f));
            c.drawLine(nx0, ny0, nx1, ny1, p);
            p.setStrokeWidth(R * 0.026f);
            p.setColor(rd);
            c.drawLine(cx, cy, nx1, ny1, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(faceC);
            c.drawCircle(cx, cy, R * 0.070f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(R * 0.017f);
            p.setColor(rd);
            c.drawCircle(cx, cy, R * 0.070f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(rd);
            c.drawCircle(cx, cy, R * 0.024f, p);
            // velocidad en el centro
            tp.setStyle(Paint.Style.FILL);
            tp.setTextSize(R * 0.40f);
            tp.setColor(txtCol);
            c.drawText(String.valueOf(Math.round(cur)), cx, cy - R * 0.02f - (tp.descent() + tp.ascent()) / 2f, tp);
            tp.setTextSize(R * 0.098f);
            tp.setColor(mutCol);
            c.drawText(mph ? "mph" : "km/h", cx, cy + R * 0.215f, tp);
        }
    }

    // ── miniatura de la galería ──

    static final class Thumb extends View {
        final boolean portrait, light;
        final int variant;
        boolean selected;
        private final float s;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();
        private final float[] pts = new float[2];

        Thumb(Context c, float s, boolean portrait, boolean light, int variant) {
            super(c);
            this.s = s;
            this.portrait = portrait;
            this.light = light;
            this.variant = variant;
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            setMeasuredDimension(w, (int) (w * (portrait ? 1.42f : 0.586f)));
        }

        private void rr(Canvas c, float x, float y, float w, float h, float rad, int fill, int stroke, float sw) {
            r.set(x, y, x + w, y + h);
            if (fill != 0) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(fill);
                c.drawRoundRect(r, rad, rad, p);
            }
            if (stroke != 0) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(sw);
                p.setColor(stroke);
                c.drawRoundRect(r, rad, rad, p);
            }
        }

        private void line(Canvas c, float x0, float y0, float x1, float y1, int col, float wdt) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(wdt);
            p.setColor(col);
            c.drawLine(x0, y0, x1, y1, p);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float k = s;
            if (variant == 3) { drawJaw(c, w, h, k); return; }
            if (variant > 0) { drawCarbon(c, w, h, k); return; }
            int gold = tint ? Otis.gold(light) : 0xFFCFA961, cyanC = tint ? Otis.cyan(light) : 0xFF38C6F4, redC = tint ? Otis.red(light) : 0xFFFF3B4E, goldHiC = tint ? Otis.goldHi(light) : 0xFFE9C680;
            int cardTop = light ? 0xFFF7FAFF : 0xFF182B4D, cardBot = light ? 0xFFE3EBF6 : 0xFF0B1629;
            int txt = light ? 0xFF15233D : 0xFFF3F7FE, mut = light ? 0xFF6B7C99 : 0xFF93A4C0;
            // fondo
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, h, light ? new int[]{0xFFF1F6FC, 0xFFDCE6F3} : new int[]{0xFF0A1526, 0xFF040913}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            // línea dorada + trapecio del reloj
            float ly = h * 0.062f;
            line(c, w * 0.02f, ly, w * 0.98f, ly, gold, 1.6f * k);
            path.reset();
            path.moveTo(w * 0.335f, ly);
            path.lineTo(w * 0.665f, ly);
            path.lineTo(w * 0.628f, ly + h * 0.115f);
            path.lineTo(w * 0.372f, ly + h * 0.115f);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(cardTop);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * k);
            p.setColor(gold);
            c.drawPath(path, p);
            rr(c, w * 0.44f, ly + h * 0.030f, w * 0.12f, h * 0.045f, 3 * k, txt, 0, 0);
            // barra de apps a la izquierda
            float rx0 = w * 0.025f, ry0 = h * 0.16f, rw = w * 0.048f, rh = h * 0.72f;
            rr(c, rx0, ry0, rw, rh, 5 * k, cardTop, gold, 1f * k);
            for (int i = 0; i < 6; i++) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(tint ? Otis.pri(light) : 0xFFC9D3EA);
                c.drawCircle(rx0 + rw / 2, ry0 + rh * (0.10f + 0.16f * i), rw * 0.26f, p);
            }
            float cx0 = rx0 + rw + w * 0.03f, cw = w - cx0 - w * 0.03f;
            // mapa
            float mx = cx0, my = h * 0.16f, mww = cw * 0.37f, mh = h * 0.40f;
            rr(c, mx, my, mww, mh, 6 * k, light ? 0xFFE4ECF6 : 0xFF0C1B30, gold, 1.2f * k);
            line(c, mx + mww * 0.18f, my + mh * 0.82f, mx + mww * 0.55f, my + mh * 0.45f, cyanC, 1.6f * k);
            line(c, mx + mww * 0.55f, my + mh * 0.45f, mx + mww * 0.84f, my + mh * 0.24f, cyanC, 1.6f * k);
            rr(c, mx + mww * 0.07f, my + mh * 0.07f, mww * 0.62f, mh * 0.12f, 3 * k, 0xFF20344F, 0, 0);
            rr(c, mx + mww * 0.82f, my + mh * 0.07f, mww * 0.12f, mww * 0.12f, 3 * k, 0xFF16283F, gold, 1f * k);
            // oraciones
            float px = cx0 + cw * 0.39f, pw = cw * 0.26f;
            rr(c, px, h * 0.25f, pw, h * 0.62f, 6 * k, cardTop, gold, 1.2f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(gold);
            r.set(px + pw * 0.34f, h * 0.33f, px + pw * 0.66f, h * 0.41f);
            c.drawOval(r, p);
            r.set(px + pw * 0.30f, h * 0.41f, px + pw * 0.70f, h * 0.47f);
            c.drawRect(r, p);
            rr(c, px + pw * 0.12f, h * 0.50f, pw * 0.76f, h * 0.085f, 3 * k, 0xFF2A446E, gold, 1f * k);
            for (int i = 0; i < 4; i++) {
                rr(c, px + pw * 0.16f, h * (0.615f + 0.052f * i), pw * 0.68f, h * 0.022f, 2 * k, light ? 0xFFD5DFEE : 0xFF33496B, 0, 0);
            }
            // audio
            float ax = cx0 + cw * 0.67f, aw = cw * 0.31f;
            rr(c, ax, h * 0.25f, aw, h * 0.52f, 6 * k, cardTop, gold, 1.2f * k);
            rr(c, ax + aw * 0.30f, h * 0.30f, aw * 0.40f, h * 0.19f, 4 * k, 0xFF1E97AE, 0, 0);
            r.set(ax + aw * 0.34f, h * 0.44f, ax + aw * 0.66f, h * 0.48f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(goldHiC);
            c.drawRect(r, p);
            for (int i = 0; i < 11; i++) {
                float bx = ax + aw * (0.10f + 0.08f * i);
                float bh = h * (0.012f + 0.018f * Math.abs((float) Math.sin(i * 0.9 + 0.4)));
                line(c, bx, h * 0.525f - bh, bx, h * 0.525f + bh, i < 6 ? goldHiC : cyanC, 1.4f * k);
            }
            rr(c, ax + aw * 0.18f, h * 0.565f, aw * 0.64f, h * 0.018f, 2 * k, txt, 0, 0);
            rr(c, ax + aw * 0.26f, h * 0.595f, aw * 0.48f, h * 0.014f, 2 * k, gold, 0, 0);
            rr(c, ax + aw * 0.12f, h * 0.635f, aw * 0.76f, h * 0.012f, 2 * k, light ? 0xFFC8D4E6 : 0xFF2A3F60, 0, 0);
            rr(c, ax + aw * 0.12f, h * 0.635f, aw * 0.46f, h * 0.012f, 2 * k, gold, 0, 0);
            p.setStyle(Paint.Style.FILL);
            p.setColor(txt);
            c.drawCircle(ax + aw * 0.52f, h * 0.70f, aw * 0.13f, p);
            c.drawCircle(ax + aw * 0.22f, h * 0.70f, aw * 0.075f, p);
            c.drawCircle(ax + aw * 0.82f, h * 0.70f, aw * 0.075f, p);
            // velocímetro
            float gx = w * 0.865f, gy = h * 0.40f, gr = Math.min(w * 0.135f, h * 0.30f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0xFFEAF1FA : 0xFF0C1B30);
            c.drawCircle(gx, gy, gr, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(7 * k);
            p.setColor(Aurora.a(cyanC, 0.25f));
            c.drawCircle(gx, gy, gr, p);
            p.setStrokeWidth(2.6f * k);
            p.setColor(cyanC);
            r.set(gx - gr, gy - gr, gx + gr, gy + gr);
            c.drawArc(r, 140, 260, false, p);
            p.setStrokeWidth(2.2f * k);
            p.setColor(redC);
            c.drawArc(r, 140 + 260 * 0.64f, 260 * 0.36f, false, p);
            p.setStrokeWidth(1.6f * k);
            p.setColor(Aurora.a(redC, 0.8f));
            r.set(gx - gr * 0.62f, gy - gr * 0.62f, gx + gr * 0.62f, gy + gr * 0.62f);
            c.drawArc(r, 140 + 260 * 0.44f, 260 * 0.56f, false, p);
            line(c, gx - gr * 0.45f, gy + gr * 0.45f, gx + gr * 0.45f, gy + gr * 0.45f, redC, 1.8f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(txt);
            c.drawCircle(gx, gy - gr * 0.05f, gr * 0.13f, p);
            // aceite
            rr(c, w * 0.74f, h * 0.76f, w * 0.23f, h * 0.13f, 5 * k, cardTop, gold, 1.1f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(gold);
            c.drawCircle(w * 0.775f, h * 0.825f, 3.2f * k, p);
            rr(c, w * 0.81f, h * 0.80f, w * 0.14f, h * 0.018f, 2 * k, mut, 0, 0);
            rr(c, w * 0.81f, h * 0.835f, w * 0.14f, h * 0.018f, 2 * k, light ? 0xFFC8D4E6 : 0xFF22344F, 0, 0);
            rr(c, w * 0.81f, h * 0.835f, w * 0.10f, h * 0.018f, 2 * k, cyanC, 0, 0);
            if (selected) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * k);
                p.setColor(Main.RED);
                r.set(2 * k, 2 * k, w - 2 * k, h - 2 * k);
                c.drawRoundRect(r, 6 * k, 6 * k, p);
            }
        }

        /** Miniatura de OTIS Style 1 y 2: carbono, línea roja, tacómetro a la izquierda, mapa, oraciones y música. */
        private void drawCarbon(Canvas c, float w, float h, float k) {
            boolean v2 = variant == 2;
            int red = tint ? acc : 0xFFFF3B4E, cyan = tint ? secHue() : 0xFF38C6F4, gold = Otis.gold(light);
            int ambBg = tint ? (light ? mix(acc, 0xFFFFFFFF, 0.85f) : mix(acc, 0x000000, 0.82f)) : (light ? 0xFFFCEFD2 : 0xFF2B2213);
            int cardTop = light ? 0xFFF7FAFF : 0xFF181B21, cardBot = light ? 0xFFE3EBF6 : 0xFF0B0C0F;
            int border = light ? 0xFFB9C1CD : 0xFF3A404B, txt = light ? 0xFF15233D : 0xFFF3F7FE, mut = light ? 0xFF6B7C99 : 0xFF93A4C0;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, h, light ? new int[]{0xFFF1F4F8, 0xFFDDE1E8} : new int[]{0xFF17191D, 0xFF07080A}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            if (!light) {
                p.setShader(new RadialGradient(w * (v2 ? 0.80f : 0.90f), 0, w * 0.5f, new int[]{tint ? Aurora.a(acc, 0.18f) : 0x2EFF2D3E, 0x00000000}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
            }
            p.setShader(null);
            // línea roja + trapecio
            float ly = h * 0.062f;
            line(c, w * 0.02f, ly, w * 0.98f, ly, Aurora.a(red, 0.85f), 1.6f * k);
            path.reset();
            path.moveTo(w * 0.335f, ly);
            path.lineTo(w * 0.665f, ly);
            path.lineTo(w * 0.628f, ly + h * 0.115f);
            path.lineTo(w * 0.372f, ly + h * 0.115f);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(cardTop);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * k);
            p.setColor(Aurora.a(red, 0.8f));
            c.drawPath(path, p);
            // barra de apps a la izquierda
            float rx0 = w * 0.025f, ry0 = h * 0.16f, rw = w * 0.048f, rh = h * 0.72f;
            rr(c, rx0, ry0, rw, rh, 5 * k, cardTop, border, 1f * k);
            for (int i = 0; i < 5; i++) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(txt);
                c.drawCircle(rx0 + rw / 2, ry0 + rh * (0.12f + 0.19f * i), rw * 0.24f, p);
            }
            float cx0 = rx0 + rw + w * 0.025f, cw = w - cx0 - w * 0.025f;
            // columnas: tacómetro, mapa, oraciones, música
            float gx0 = cx0, gwT = cw * 0.25f;
            float mx = cx0 + gwT + cw * 0.02f, mww = cw * 0.31f;
            float px = mx + mww + cw * 0.02f, pw = cw * 0.185f;
            float ax = px + pw + cw * 0.02f, aw = cw * 0.235f;
            // tacómetro
            float gcx = gx0 + gwT / 2f, gcy = h * (v2 ? 0.36f : 0.44f), gr = Math.min(gwT * 0.46f, h * (v2 ? 0.27f : 0.32f));
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0xFFF4F6F9 : 0xFF101216);
            c.drawCircle(gcx, gcy, gr, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f * k);
            p.setColor(light ? 0xFF98A2B0 : 0xFF8C95A2);
            c.drawCircle(gcx, gcy, gr, p);
            r.set(gcx - gr * 0.85f, gcy - gr * 0.85f, gcx + gr * 0.85f, gcy + gr * 0.85f);
            p.setStrokeWidth(2.4f * k);
            p.setColor(v2 ? cyan : red);
            c.drawArc(r, 175, 65, false, p);
            p.setColor(v2 ? red : cyan);
            c.drawArc(r, 300, 65, false, p);
            p.setStrokeWidth(1.2f * k);
            p.setColor(Aurora.a(red, 0.8f));
            r.set(gcx - gr * 0.60f, gcy - gr * 0.60f, gcx + gr * 0.60f, gcy + gr * 0.60f);
            c.drawArc(r, 135, 270, false, p);
            line(c, gcx, gcy, gcx - gr * 0.55f, gcy + gr * 0.42f, red, 1.8f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(red);
            c.drawCircle(gcx, gcy, gr * 0.09f, p);
            rr(c, gcx - gr * 0.30f, gcy + gr * 0.55f, gr * 0.60f, gr * 0.17f, 2 * k, 0, red, 1.1f * k);
            if (v2) {
                // vehículo bajo el tacómetro
                float vy = gcy + gr + h * 0.06f;
                rr(c, gx0, vy, gwT, h * 0.12f, 5 * k, cardTop, border, 1f * k);
                p.setStyle(Paint.Style.FILL);
                p.setColor(mut);
                c.drawCircle(gx0 + gwT * 0.2f, vy + h * 0.06f, h * 0.035f, p);
                rr(c, gx0 + gwT * 0.38f, vy + h * 0.04f, gwT * 0.3f, h * 0.018f, 2 * k, txt, 0, 0);
                rr(c, gx0 + gwT * 0.38f, vy + h * 0.075f, gwT * 0.2f, h * 0.014f, 2 * k, mut, 0, 0);
            }
            // mapa
            float my = h * 0.16f, mh = h * (v2 ? 0.72f : 0.62f);
            rr(c, mx, my, mww, mh, 6 * k, light ? 0xFFE4ECF6 : 0xFF0C1B30, border, 1.2f * k);
            line(c, mx + mww * 0.18f, my + mh * 0.82f, mx + mww * 0.55f, my + mh * 0.45f, cyan, 1.6f * k);
            line(c, mx + mww * 0.55f, my + mh * 0.45f, mx + mww * 0.84f, my + mh * 0.24f, cyan, 1.6f * k);
            rr(c, mx + mww * 0.07f, my + mh * 0.06f, mww * 0.62f, mh * 0.10f, 3 * k, light ? 0xFFE9EDF3 : 0xFF1B1E25, 0, 0);
            rr(c, mx + mww * 0.80f, my + mh * 0.06f, mww * 0.13f, mww * 0.13f, 3 * k, light ? 0xFFE9EDF3 : 0xFF16181D, border, 1f * k);
            // oraciones
            float py = h * 0.16f, ph = h * (v2 ? 0.72f : 0.62f);
            rr(c, px, py, pw, ph, 6 * k, cardTop, border, 1.2f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(gold);
            r.set(px + pw * 0.36f, py + ph * 0.07f, px + pw * 0.64f, py + ph * 0.15f);
            c.drawOval(r, p);
            rr(c, px + pw * 0.14f, py + ph * 0.21f, pw * 0.72f, ph * 0.10f, 3 * k, v2 ? ambBg : (light ? 0xFFE9EDF3 : 0xFF242830), v2 ? gold : border, 1f * k);
            for (int i = 0; i < (v2 ? 4 : 4); i++) {
                rr(c, px + pw * 0.16f, py + ph * (0.40f + 0.09f * i), pw * 0.68f, ph * 0.035f, 2 * k, light ? 0xFFD5DFEE : 0xFF2B3038, 0, 0);
            }
            if (v2) rr(c, px + pw * 0.10f, py + ph * 0.79f, pw * 0.80f, ph * 0.14f, 4 * k, ambBg, gold, 1f * k);
            // música
            float ay = h * 0.16f, ah = h * (v2 ? 0.72f : 0.52f);
            rr(c, ax, ay, aw, ah, 6 * k, cardTop, border, 1.2f * k);
            float cs = aw * 0.46f, ccx = ax + (aw - cs) / 2f, ccy = ay + ah * 0.09f;
            line(c, ax + aw * 0.10f, ccy + cs / 2f, ax + aw * 0.24f, ccy + cs / 2f, cyan, 1.5f * k);
            line(c, ax + aw * 0.76f, ccy + cs / 2f, ax + aw * 0.90f, ccy + cs / 2f, red, 1.5f * k);
            rr(c, ccx, ccy, cs, cs, 3 * k, 0xFF1E97AE, 0, 0);
            for (int i = 0; i < (v2 ? 1 : 0); i++) line(c, ax + aw * 0.2f, ay + ah * 0.62f, ax + aw * 0.8f, ay + ah * 0.62f, red, 1.4f * k);
            rr(c, ax + aw * 0.20f, ay + ah * (v2 ? 0.68f : 0.68f), aw * 0.60f, ah * 0.035f, 2 * k, txt, 0, 0);
            rr(c, ax + aw * 0.28f, ay + ah * 0.74f, aw * 0.44f, ah * 0.025f, 2 * k, mut, 0, 0);
            rr(c, ax + aw * 0.14f, ay + ah * 0.80f, aw * 0.72f, ah * 0.02f, 2 * k, light ? 0xFFC8D4E6 : 0xFF2A2E36, 0, 0);
            rr(c, ax + aw * 0.14f, ay + ah * 0.80f, aw * 0.40f, ah * 0.02f, 2 * k, red, 0, 0);
            p.setStyle(Paint.Style.FILL);
            p.setColor(txt);
            if (v2) {
                p.setColor(light ? 0xFFE9EDF3 : 0xFF15181D);
                c.drawCircle(ax + aw * 0.5f, ay + ah * 0.91f, aw * 0.13f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.4f * k);
                p.setColor(txt);
                c.drawCircle(ax + aw * 0.5f, ay + ah * 0.91f, aw * 0.13f, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(txt);
                c.drawCircle(ax + aw * 0.24f, ay + ah * 0.91f, aw * 0.06f, p);
                c.drawCircle(ax + aw * 0.76f, ay + ah * 0.91f, aw * 0.06f, p);
            } else {
                c.drawCircle(ax + aw * 0.5f, ay + ah * 0.89f, aw * 0.13f, p);
                c.drawCircle(ax + aw * 0.22f, ay + ah * 0.89f, aw * 0.075f, p);
                c.drawCircle(ax + aw * 0.78f, ay + ah * 0.89f, aw * 0.075f, p);
                // tira del aceite bajo la música
                rr(c, ax, h * 0.73f, aw, h * 0.11f, 5 * k, cardTop, border, 1.1f * k);
                p.setColor(gold);
                c.drawCircle(ax + aw * 0.16f, h * 0.785f, 2.8f * k, p);
                rr(c, ax + aw * 0.30f, h * 0.764f, aw * 0.54f, h * 0.018f, 2 * k, mut, 0, 0);
                rr(c, ax + aw * 0.30f, h * 0.795f, aw * 0.54f, h * 0.016f, 2 * k, light ? 0xFFC8D4E6 : 0xFF2A2E36, 0, 0);
                rr(c, ax + aw * 0.30f, h * 0.795f, aw * 0.34f, h * 0.016f, 2 * k, cyan, 0, 0);
            }
            if (selected) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * k);
                p.setColor(Main.RED);
                r.set(2 * k, 2 * k, w - 2 * k, h - 2 * k);
                c.drawRoundRect(r, 6 * k, 6 * k, p);
            }
        }

        /** Miniatura de Kuwait Sky: cielo con sol y nube, y las tarjetas de vidrio de OTIS con el color del clima. */
        private void drawJaw(Canvas c, float w, float h, float k) {
            int[] g = Sky.grad(Sky.CLEAR, true, light);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, h, g, new float[]{0f, 0.38f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            // sol
            float sx = w * 0.80f, sy = h * 0.09f, sr = h * 0.075f;
            p.setShader(new RadialGradient(sx, sy, sr * 4.6f, new int[]{0x8CFFF3C4, 0x33FFD77A, 0x00FFD77A}, new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(sx, sy, sr * 4.6f, p);
            p.setShader(null);
            line(c, sx - sr * 1.3f, sy, sx - sr * 1.9f, sy, Aurora.a(0xFFFFE7A6, 0.6f), 1.4f * k);
            line(c, sx + sr * 1.3f, sy, sx + sr * 1.9f, sy, Aurora.a(0xFFFFE7A6, 0.6f), 1.4f * k);
            line(c, sx, sy - sr * 1.3f, sx, sy - sr * 1.9f, Aurora.a(0xFFFFE7A6, 0.6f), 1.4f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFE08A);
            c.drawCircle(sx, sy, sr, p);
            // nubes
            p.setColor(0xCCF2F6FB);
            r.set(w * 0.10f, h * 0.05f, w * 0.26f, h * 0.15f);
            c.drawOval(r, p);
            r.set(w * 0.18f, h * 0.01f, w * 0.36f, h * 0.12f);
            c.drawOval(r, p);
            r.set(w * 0.50f, h * 0.11f, w * 0.62f, h * 0.18f);
            p.setColor(0xA6F2F6FB);
            c.drawOval(r, p);
            // línea y pestaña del reloj (vidrio)
            int acc = Sky.acc(light), accHi = Sky.accHi(light), fr = Sky.frame(light), acc2 = Sky.acc2(light);
            int cardTop = light ? 0xE6FFFFFF : 0xCC122648, cardBot = light ? 0xD6E4EFFA : 0xCC0A1830;
            int txt = light ? 0xFF15233D : 0xFFF3F7FE, mut = light ? 0xFF5E6F8C : 0xFFA9B9D4;
            float ly = h * 0.062f;
            line(c, w * 0.02f, ly, w * 0.98f, ly, acc, 1.6f * k);
            path.reset();
            path.moveTo(w * 0.335f, ly);
            path.lineTo(w * 0.665f, ly);
            path.lineTo(w * 0.628f, ly + h * 0.115f);
            path.lineTo(w * 0.372f, ly + h * 0.115f);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0xD9FFFFFF : 0xA61A3258);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * k);
            p.setColor(acc);
            c.drawPath(path, p);
            rr(c, w * 0.44f, ly + h * 0.030f, w * 0.12f, h * 0.045f, 3 * k, txt, 0, 0);
            // barra de apps
            float rx0 = w * 0.025f, ry0 = h * 0.16f, rw = w * 0.048f, rh = h * 0.72f;
            rr(c, rx0, ry0, rw, rh, 5 * k, cardTop, fr, 1f * k);
            for (int i = 0; i < 6; i++) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(mix(acc2, txt, 0.35f));
                c.drawCircle(rx0 + rw / 2, ry0 + rh * (0.10f + 0.16f * i), rw * 0.26f, p);
            }
            float cx0 = rx0 + rw + w * 0.03f, cw = w - cx0 - w * 0.03f;
            // mapa
            float mx = cx0, my = h * 0.16f, mww = cw * 0.37f, mh = h * 0.40f;
            rr(c, mx, my, mww, mh, 6 * k, light ? 0xD6E4ECF6 : 0xCC0C1B30, fr, 1.2f * k);
            line(c, mx + mww * 0.18f, my + mh * 0.82f, mx + mww * 0.55f, my + mh * 0.45f, acc2, 1.6f * k);
            line(c, mx + mww * 0.55f, my + mh * 0.45f, mx + mww * 0.84f, my + mh * 0.24f, acc2, 1.6f * k);
            rr(c, mx + mww * 0.07f, my + mh * 0.07f, mww * 0.62f, mh * 0.12f, 3 * k, light ? 0xE6FFFFFF : 0xD920344F, 0, 0);
            rr(c, mx + mww * 0.82f, my + mh * 0.07f, mww * 0.12f, mww * 0.12f, 3 * k, light ? 0xE6FFFFFF : 0xD916283F, fr, 1f * k);
            // oraciones
            float px = cx0 + cw * 0.39f, pw = cw * 0.26f;
            rr(c, px, h * 0.25f, pw, h * 0.62f, 6 * k, cardTop, fr, 1.2f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(acc);
            r.set(px + pw * 0.34f, h * 0.33f, px + pw * 0.66f, h * 0.41f);
            c.drawOval(r, p);
            r.set(px + pw * 0.30f, h * 0.41f, px + pw * 0.70f, h * 0.47f);
            c.drawRect(r, p);
            rr(c, px + pw * 0.12f, h * 0.50f, pw * 0.76f, h * 0.085f, 3 * k, light ? 0xCCF4EBD8 : 0xCC22385E, fr, 1f * k);
            for (int i = 0; i < 4; i++) {
                rr(c, px + pw * 0.16f, h * (0.615f + 0.052f * i), pw * 0.68f, h * 0.022f, 2 * k, light ? 0xFFD5DFEE : 0xFF33496B, 0, 0);
            }
            // audio
            float ax = cx0 + cw * 0.67f, aw = cw * 0.31f;
            rr(c, ax, h * 0.25f, aw, h * 0.52f, 6 * k, cardTop, fr, 1.2f * k);
            rr(c, ax + aw * 0.30f, h * 0.30f, aw * 0.40f, h * 0.19f, 4 * k, 0xFF1E87A6, 0, 0);
            r.set(ax + aw * 0.34f, h * 0.44f, ax + aw * 0.66f, h * 0.48f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(accHi);
            c.drawRect(r, p);
            for (int i = 0; i < 11; i++) {
                float bx = ax + aw * (0.10f + 0.08f * i);
                float bh = h * (0.012f + 0.018f * Math.abs((float) Math.sin(i * 0.9f + 0.4f)));
                line(c, bx, h * 0.525f - bh, bx, h * 0.525f + bh, i < 6 ? acc : acc2, 1.4f * k);
            }
            rr(c, ax + aw * 0.18f, h * 0.565f, aw * 0.64f, h * 0.018f, 2 * k, txt, 0, 0);
            rr(c, ax + aw * 0.26f, h * 0.595f, aw * 0.48f, h * 0.014f, 2 * k, acc, 0, 0);
            rr(c, ax + aw * 0.12f, h * 0.635f, aw * 0.76f, h * 0.012f, 2 * k, light ? 0xFFC8D4E6 : 0xFF2A3F60, 0, 0);
            rr(c, ax + aw * 0.12f, h * 0.635f, aw * 0.46f, h * 0.012f, 2 * k, acc, 0, 0);
            p.setStyle(Paint.Style.FILL);
            p.setColor(txt);
            c.drawCircle(ax + aw * 0.52f, h * 0.70f, aw * 0.13f, p);
            c.drawCircle(ax + aw * 0.22f, h * 0.70f, aw * 0.075f, p);
            c.drawCircle(ax + aw * 0.82f, h * 0.70f, aw * 0.075f, p);
            // velocímetro
            float gx = w * 0.865f, gy = h * 0.40f, gr = Math.min(w * 0.135f, h * 0.30f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(light ? 0xE6F4F8FD : 0xE6102242);
            c.drawCircle(gx, gy, gr, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(7 * k);
            p.setColor(Aurora.a(acc2, 0.25f));
            c.drawCircle(gx, gy, gr, p);
            p.setStrokeWidth(2.6f * k);
            p.setColor(acc2);
            r.set(gx - gr, gy - gr, gx + gr, gy + gr);
            c.drawArc(r, 140, 260, false, p);
            p.setStrokeWidth(2.2f * k);
            p.setColor(Sky.red(light));
            c.drawArc(r, 140 + 260 * 0.64f, 260 * 0.36f, false, p);
            p.setStrokeWidth(1.6f * k);
            p.setColor(Aurora.a(Sky.red(light), 0.8f));
            r.set(gx - gr * 0.62f, gy - gr * 0.62f, gx + gr * 0.62f, gy + gr * 0.62f);
            c.drawArc(r, 140 + 260 * 0.44f, 260 * 0.56f, false, p);
            line(c, gx - gr * 0.45f, gy + gr * 0.45f, gx + gr * 0.45f, gy + gr * 0.45f, Sky.red(light), 1.8f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(txt);
            c.drawCircle(gx, gy - gr * 0.05f, gr * 0.13f, p);
            // aceite
            rr(c, w * 0.74f, h * 0.76f, w * 0.23f, h * 0.13f, 5 * k, cardTop, fr, 1.1f * k);
            p.setStyle(Paint.Style.FILL);
            p.setColor(acc);
            c.drawCircle(w * 0.775f, h * 0.825f, 3.2f * k, p);
            rr(c, w * 0.81f, h * 0.80f, w * 0.14f, h * 0.018f, 2 * k, mut, 0, 0);
            rr(c, w * 0.81f, h * 0.835f, w * 0.14f, h * 0.018f, 2 * k, light ? 0xFFC8D4E6 : 0xFF22344F, 0, 0);
            rr(c, w * 0.81f, h * 0.835f, w * 0.10f, h * 0.018f, 2 * k, acc2, 0, 0);
            if (selected) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * k);
                p.setColor(Main.RED);
                r.set(2 * k, 2 * k, w - 2 * k, h - 2 * k);
                c.drawRoundRect(r, 6 * k, 6 * k, p);
            }
        }
    }
}
