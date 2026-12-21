package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Calendar;
import java.util.Random;

/**
 * Tema «Kuwait Sky»: cielo vivo que sigue el clima de los datos oficiales (met.gov.kw) y cambia con el tiempo:
 * sol, luna, estrellas, nubes, lluvia, tormenta, nieve, polvo, niebla, viento y humedad; los marcos, iconos y luces
 * toman el color del cielo y las tarjetas son de vidrio para dejar ver la atmósfera.
 */
final class Sky {
    private Sky() { }

    static final int CLEAR = 0, PARTLY = 1, CLOUDY = 2, FOG = 3, DRIZZLE = 4, RAIN = 5, SNOW = 6, STORM = 7, DUST = 8;

    static int cond = CLEAR;
    static boolean day = true;
    static float temp = 33f;
    static float wind = 10f;
    static float hum = -1f;
    /** Gancho de pruebas («sky:…»): fija el clima a mano hasta «sky:». */
    static boolean forced;

    static int condOf(int code) {
        if (code == 401) return DUST;
        if (code >= 95) return STORM;
        if (code >= 80 && code <= 82) return RAIN;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return SNOW;
        if (code >= 61 && code <= 67) return RAIN;
        if (code >= 51 && code <= 57) return DRIZZLE;
        if (code == 45 || code == 48) return FOG;
        if (code == 3) return CLOUDY;
        if (code == 1 || code == 2) return PARTLY;
        return CLEAR;
    }

    /** Toma el clima actual. Devuelve true si cambió algo que se nota en pantalla (para rehacer el inicio). */
    static boolean set(Weather.Now n) {
        if (forced) return false;
        int c;
        boolean d;
        float t, w, h;
        if (n != null) {
            c = condOf(n.code);
            d = n.day;
            t = (float) n.temp;
            if (!Double.isNaN(n.wind) && n.wind >= 0) {
                w = (float) n.wind;
                if (n.windUnit != null && n.windUnit.toLowerCase().contains("mph")) w *= 1.609f;
            } else w = 10f;
            if (w > 150f) w = 150f;
            h = n.humidity;
        } else {
            int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            d = hr >= 6 && hr < 18;
            c = PARTLY;
            t = 33f;
            w = 10f;
            h = -1f;
        }
        boolean ch = c != cond || d != day || Math.abs(t - temp) > 0.6f || Math.abs(w - wind) > 1.5f || h != hum;
        cond = c;
        day = d;
        temp = t;
        wind = w;
        hum = h;
        return ch && n != null;
    }

    static void force(int c, boolean d, float t, float w, float h) {
        forced = true;
        cond = Math.max(CLEAR, Math.min(DUST, c));
        day = d;
        temp = t;
        wind = w;
        hum = h;
    }

    static void unforce() { forced = false; }

    static String key() {
        return cond + ":" + (day ? 1 : 0) + ":" + temp + ":" + wind + ":" + hum + (forced ? "f" : "");
    }

    // ── paleta (la piden Otis y Main) ──

    static int mix(int c1, int c2, float t) {
        float u = 1f - t;
        int r = Math.round(((c1 >> 16) & 255) * u + ((c2 >> 16) & 255) * t);
        int g = Math.round(((c1 >> 8) & 255) * u + ((c2 >> 8) & 255) * t);
        int b = Math.round((c1 & 255) * u + (c2 & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int a(int col, float al) {
        return (col & 0x00FFFFFF) | (Math.max(0, Math.min(255, Math.round(al * 255))) << 24);
    }

    static boolean hot() { return day && temp >= 42f; }
    static float windF() { return Math.max(0f, Math.min(1f, wind / 55f)); }
    static float humF() { return hum < 0 ? 0.25f : Math.max(0f, Math.min(1f, hum / 100f)); }

    private static int baseAcc() {
        switch (cond) {
            case DUST: return day ? 0xFFE3A45C : 0xFFD09455;
            case STORM: return day ? 0xFF9FB0F5 : 0xFF93A6FF;
            case RAIN: case DRIZZLE: return 0xFF86D3F2;
            case SNOW: return 0xFFC2E2FF;
            case FOG: return 0xFFC9D3DA;
            case CLOUDY: return 0xFFC3D0DE;
            case PARTLY: return day ? 0xFFEBC98A : 0xFFB9C8E8;
            default: return day ? 0xFFFFCF6E : 0xFFBFD2FF;
        }
    }

    /** Tono principal: el color del cielo según el clima y la hora. */
    static int acc(boolean l) {
        int c = baseAcc();
        return l ? mix(c, 0xFF000000, 0.36f) : c;
    }
    static int accHi(boolean l) {
        int c = baseAcc();
        return l ? mix(c, 0xFFFFFFFF, 0.24f) : mix(c, 0xFFFFFFFF, 0.55f);
    }

    /** Segundo tono (lo que en OTIS es el cian): agua, tormenta eléctrica o polvo. */
    static int acc2(boolean l) {
        int c;
        switch (cond) {
            case DUST: c = 0xFFFFC46B; break;
            case STORM: c = 0xFFC9A9FF; break;
            case SNOW: c = 0xFF9FD8FF; break;
            case CLEAR: c = day ? 0xFF9FD8FF : 0xFF8FB4FF; break;
            default: c = 0xFF86D7F5; break;
        }
        return l ? mix(c, 0xFF000000, 0.36f) : c;
    }
    static int acc2Hi(boolean l) {
        int c = acc2(false);
        return l ? mix(c, 0xFFFFFFFF, 0.30f) : mix(c, 0xFFFFFFFF, 0.60f);
    }

    static int frame(boolean l) {
        return l ? mix(baseAcc(), 0xFF000000, 0.40f) : mix(baseAcc(), 0xFFFFFFFF, 0.12f);
    }

    static int red(boolean l) { return l ? 0xFFD6202F : 0xFFFF5063; }
    static int warn(boolean l) { return l ? 0xFFB0651A : 0xFFF2B14C; }
    static int base(boolean l) { return l ? 0xFFDCE9F5 : 0xFF071226; }
    static int glass(boolean l) { return l ? 0xD9FFFFFF : 0xC80C1A32; }
    static int pill(boolean l) { return l ? 0xF2FFFFFF : 0xCC11223E; }
    static int pillBot(boolean l) { return l ? 0xEAF0F6FC : 0xCC0B1930; }
    static int chip(boolean l) { return l ? 0xF2FFFFFF : 0xCC0D1C34; }
    static int pillEdge(boolean l) { return l ? mix(baseAcc(), 0xFFFFFFFF, 0.45f) : mix(baseAcc(), 0xFF11223E, 0.42f); }
    static int pillIcon(boolean l) { return l ? mix(baseAcc(), 0x000000, 0.18f) : mix(baseAcc(), 0xFFFFFFFF, 0.40f); }
    static int softCol(boolean l) { return l ? 0x0F1C2B47 : 0x14FFFFFF; }

    // ── degradado del cielo ──

    static int[] grad(int c, boolean d, boolean light) {
        int[] g;
        if (d) {
            switch (c) {
                case PARTLY: g = new int[]{0xFF2A6AB4, 0xFF5590CC, 0xFF8AB6DC, 0xFFC4DCF0}; break;
                case CLOUDY: g = new int[]{0xFF4A6076, 0xFF6C8397, 0xFF93A6B6, 0xFFB9C6D2}; break;
                case FOG: g = new int[]{0xFF8E9AA1, 0xFFACB6BC, 0xFFC6CED2, 0xFFDDE1E2}; break;
                case DRIZZLE: g = new int[]{0xFF4A6074, 0xFF6C8397, 0xFF90A4B4, 0xFFB8C6D2}; break;
                case RAIN: g = new int[]{0xFF2E4058, 0xFF465C75, 0xFF67809A, 0xFF8C9DB0}; break;
                case SNOW: g = new int[]{0xFF7A92AC, 0xFFA3B8CF, 0xFFC8D6E4, 0xFFE9F0F7}; break;
                case STORM: g = new int[]{0xFF121826, 0xFF222B3C, 0xFF36425A, 0xFF4E5B72}; break;
                case DUST: g = new int[]{0xFF8F5D2C, 0xFFB57C3C, 0xFFD09A55, 0xFFE6C185}; break;
                default: g = new int[]{0xFF155EBE, 0xFF3285D8, 0xFF64A8EA, 0xFF95C8F2}; break;
            }
        } else {
            switch (c) {
                case PARTLY: g = new int[]{0xFF050D20, 0xFF0D1B3A, 0xFF192C52, 0xFF2B4068}; break;
                case CLOUDY: g = new int[]{0xFF0D1420, 0xFF18212F, 0xFF263243, 0xFF384556}; break;
                case FOG: g = new int[]{0xFF1C2229, 0xFF2A323B, 0xFF3B444D, 0xFF4E575F}; break;
                case DRIZZLE: g = new int[]{0xFF0A111B, 0xFF161F2C, 0xFF24303F, 0xFF354457}; break;
                case RAIN: g = new int[]{0xFF070D16, 0xFF111C29, 0xFF1D2B3B, 0xFF2E3F52}; break;
                case SNOW: g = new int[]{0xFF1B2533, 0xFF2A3748, 0xFF415064, 0xFF627286}; break;
                case STORM: g = new int[]{0xFF04060C, 0xFF0C111B, 0xFF171E2D, 0xFF273043}; break;
                case DUST: g = new int[]{0xFF1E150D, 0xFF332516, 0xFF4D3A22, 0xFF6B5331}; break;
                default: g = new int[]{0xFF040A1C, 0xFF0A1736, 0xFF142650, 0xFF23396A}; break;
            }
        }
        if (d && temp >= 42f) {
            float[] k = {0.04f, 0.10f, 0.17f, 0.26f};
            for (int i = 0; i < 4; i++) g[i] = mix(g[i], 0xFFF6E7CC, k[i]);
        }
        if (d && hum >= 55) {
            float k = 0.06f + 0.14f * humF();
            g[2] = mix(g[2], 0xFFEAF2F8, k);
            g[3] = mix(g[3], 0xFFEAF2F8, k * 1.5f);
        }
        if (light) for (int i = 0; i < 4; i++) g[i] = mix(g[i], 0xFFFFFFFF, 0.10f);
        return g;
    }

    /** Fondo estático (respaldo de Prem.background debajo de la vista animada). */
    static void paint(Canvas c, float w, float h, boolean light) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, grad(cond, day, light), new float[]{0f, 0.38f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
    }

    // ── vista animada del cielo (debajo del tablero) ──

    static final class View extends android.view.View {
        private static final int ND = 180, NF = 70, NU = 110, NS = 110, NC = 8;

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint vp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final Path path = new Path();
        private final RectF rc = new RectF();
        private final Bitmap blob;

        private final float[] dx = new float[ND], dy = new float[ND], dl = new float[ND], dsp = new float[ND];
        private final float[] fx = new float[NF], fy = new float[NF], fs = new float[NF], fph = new float[NF];
        private final float[] ux = new float[NU], uy = new float[NU], us = new float[NU], ua = new float[NU];
        private final float[] stx = new float[NS], sty = new float[NS], stm = new float[NS], stp = new float[NS];
        private final float[] cx0 = new float[NC], cy0 = new float[NC], cw = new float[NC], csp = new float[NC];
        private final float[] bx1 = new float[7], by1 = new float[7], bx2 = new float[7], by2 = new float[7];

        private Shader gradShader;
        private String gradKey;
        private int gw, gh;
        private PorterDuffColorFilter cfHi, cfLo;
        private int cfHiC, cfLoC;
        private boolean running;
        private long lastT;
        private float t, flash, nextFlash = 2.5f;
        private int flashSeq;

        View(Context c) {
            super(c);
            setLayerType(LAYER_TYPE_HARDWARE, null);
            blob = makeBlob();
            bp.setFilterBitmap(true);
            Random r = new Random(20261222L);
            for (int i = 0; i < ND; i++) {
                dx[i] = r.nextFloat() * 1.1f - 0.05f;
                dy[i] = r.nextFloat() * 1.2f - 0.1f;
                dl[i] = 0.35f + r.nextFloat() * 0.65f;
                dsp[i] = 0.6f + r.nextFloat() * 0.8f;
            }
            for (int i = 0; i < NF; i++) {
                fx[i] = r.nextFloat();
                fy[i] = r.nextFloat();
                fs[i] = 0.3f + r.nextFloat() * 0.7f;
                fph[i] = r.nextFloat() * 6.283f;
            }
            for (int i = 0; i < NU; i++) {
                ux[i] = r.nextFloat() * 1.1f - 0.02f;
                uy[i] = r.nextFloat();
                us[i] = r.nextFloat();
                ua[i] = r.nextFloat();
            }
            for (int i = 0; i < NS; i++) {
                stx[i] = r.nextFloat();
                sty[i] = r.nextFloat() * 0.85f;
                stm[i] = r.nextFloat();
                stp[i] = r.nextFloat() * 6.283f;
            }
            for (int i = 0; i < NC; i++) {
                cw[i] = 0.22f + r.nextFloat() * 0.16f;
                cx0[i] = r.nextFloat();
                cy0[i] = r.nextFloat() * 0.17f;
                csp[i] = 0.006f + r.nextFloat() * 0.010f;
            }
            float xx = 0.565f;
            for (int i = 0; i < 7; i++) {
                bx1[i] = xx;
                by1[i] = i * 0.085f + (i > 0 ? (r.nextFloat() - 0.5f) * 0.04f : 0f);
                bx2[i] = 0.30f + (i > 0 ? (r.nextFloat() - 0.5f) * 0.07f : 0f);
                by2[i] = i * 0.075f;
                if (i > 0 && i < 6) xx += (r.nextFloat() - 0.5f) * 0.09f;
            }
        }

        private static Bitmap makeBlob() {
            Bitmap b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
            pt.setShader(new RadialGradient(64, 64, 64, new int[]{0xFFFFFFFF, 0xD8FFFFFF, 0x60FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(64, 64, 64, pt);
            return b;
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            running = true;
            lastT = 0;
            postInvalidateOnAnimation();
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            running = false;
        }

        @Override protected void onWindowVisibilityChanged(int vis) {
            super.onWindowVisibilityChanged(vis);
            boolean run = vis == VISIBLE;
            if (run && !running) { lastT = 0; postInvalidateOnAnimation(); }
            running = run;
        }

        private void bloom(Canvas c, float cx, float cy, float halfW, float halfH, boolean hi, int col, float al) {
            if (al <= 0.015f) return;
            if (hi) {
                if (cfHi == null || cfHiC != col) { cfHi = new PorterDuffColorFilter(col, PorterDuff.Mode.SRC_IN); cfHiC = col; }
                bp.setColorFilter(cfHi);
            } else {
                if (cfLo == null || cfLoC != col) { cfLo = new PorterDuffColorFilter(col, PorterDuff.Mode.SRC_IN); cfLoC = col; }
                bp.setColorFilter(cfLo);
            }
            bp.setAlpha(Math.min(255, Math.round(al * 255)));
            rc.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
            c.drawBitmap(blob, null, rc, bp);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            long now = SystemClock.uptimeMillis();
            float dt = lastT == 0 ? 0.016f : Math.min(0.08f, (now - lastT) / 1000f);
            lastT = now;
            if (running) t += dt;
            final int cd = cond;
            final boolean d = day, night = !d;
            final float u = Math.min(w, h) / 600f;
            final float wf = windF(), hf = humF();

            // fondo
            String gk = key() + ":" + (int) w + "x" + (int) h;
            if (gradShader == null || !gk.equals(gradKey)) {
                gradShader = new LinearGradient(0, 0, 0, h, grad(cd, d, false), new float[]{0f, 0.38f, 0.72f, 1f}, Shader.TileMode.CLAMP);
                gradKey = gk;
                gw = (int) w;
                gh = (int) h;
            }
            p.setStyle(Paint.Style.FILL);
            p.setShader(gradShader);
            p.setAlpha(255);
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // estrellas
            if (night && (cd == CLEAR || cd == PARTLY)) {
                float vis = cd == PARTLY ? 0.45f : 0.9f;
                sp.setStyle(Paint.Style.FILL);
                for (int i = 0; i < NS; i++) {
                    float tw = 0.55f + 0.45f * (float) Math.sin(t * (0.5f + stm[i] * 1.4f) + stp[i]);
                    int al = Math.round(255 * (0.25f + 0.75f * stm[i]) * tw * vis);
                    if (al <= 6) continue;
                    sp.setColor((al << 24) | 0xFFFFFF);
                    c.drawCircle(stx[i] * w, sty[i] * h, (0.7f + stm[i] * 1.5f) * u, sp);
                }
            }

            // sol o luna arriba, a la derecha
            float sx = w * 0.80f, sy = h * 0.072f, sr = 0.058f * Math.min(w, h);
            float sunA = 0f, moonA = 0f;
            if (d) {
                if (cd == CLEAR || cd == PARTLY) sunA = 1f;
                else if (cd == DUST) sunA = 0.55f;
            } else {
                if (cd == CLEAR || cd == PARTLY) moonA = 1f;
                else if (cd == CLOUDY) moonA = 0.42f;
                else if (cd == FOG) moonA = 0.32f;
                else if (cd == DUST) moonA = 0.38f;
            }
            if (sunA > 0f) {
                p.setStyle(Paint.Style.FILL);
                float gr = sr * 5.2f;
                p.setShader(new RadialGradient(sx, sy, gr, new int[]{a(0xFFFFF3C4, 0.55f * sunA), a(0xFFFFD77A, 0.20f * sunA), a(0xFFFFD77A, 0f)}, new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(sx, sy, gr, p);
                p.setShader(null);
                if (cd == CLEAR || cd == PARTLY) {
                    c.save();
                    c.rotate((t * 4.5f) % 360f, sx, sy);
                    sp.setStyle(Paint.Style.STROKE);
                    sp.setStrokeCap(Paint.Cap.ROUND);
                    sp.setStrokeWidth(sr * 0.15f);
                    for (int i = 0; i < 12; i++) {
                        float len = sr * (0.42f + 0.26f * (float) Math.sin(t * 1.4f + i * 1.7f));
                        double ang = Math.toRadians(i * 30.0);
                        float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
                        float r0 = sr * 1.32f, r1 = r0 + len;
                        sp.setColor(a(0xFFFFE7A6, (i % 2 == 0 ? 0.55f : 0.30f) * sunA));
                        c.drawLine(sx + ca * r0, sy + sa * r0, sx + ca * r1, sy + sa * r1, sp);
                    }
                    c.restore();
                }
                p.setStyle(Paint.Style.FILL);
                p.setShader(new RadialGradient(sx - sr * 0.25f, sy - sr * 0.25f, sr * 1.35f,
                    new int[]{a(0xFFFFFFF2, sunA), a(0xFFFFE08A, sunA), a(0xFFFFC24D, sunA)}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(sx, sy, sr, p);
                p.setShader(null);
            }
            if (moonA > 0f) {
                p.setStyle(Paint.Style.FILL);
                float gr = sr * 4.6f;
                p.setShader(new RadialGradient(sx, sy, gr, new int[]{a(0xFFDCE8FF, 0.34f * moonA), a(0xFF9FB8F0, 0.12f * moonA), a(0xFF9FB8F0, 0f)}, new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(sx, sy, gr, p);
                p.setShader(null);
                p.setColor(a(0xFFF2F6FF, moonA));
                c.drawCircle(sx, sy, sr * 0.82f, p);
                p.setColor(a(0xFFC5D3EC, 0.6f * moonA));
                c.drawCircle(sx - sr * 0.24f, sy - sr * 0.20f, sr * 0.19f, p);
                c.drawCircle(sx + sr * 0.24f, sy + sr * 0.14f, sr * 0.13f, p);
                c.drawCircle(sx - sr * 0.04f, sy + sr * 0.34f, sr * 0.09f, p);
            }
            // calor: neblina cálida baja
            if (hot() && (cd == CLEAR || cd == PARTLY)) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new RadialGradient(w * 0.5f, h * 1.08f, h * 0.75f, new int[]{a(0xFFFFE2B0, 0.26f), a(0xFFFFE2B0, 0f)}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(null);
            }

            // nubes
            int cloudN = cd == PARTLY ? 3 : cd == CLOUDY ? 6 : (cd == DRIZZLE || cd == RAIN) ? 6 : cd == STORM ? 7 : 0;
            if (cloudN > 0) {
                float cloudA = cd == PARTLY ? 0.60f : cd == CLOUDY ? 0.84f : cd == DRIZZLE ? 0.78f : cd == RAIN ? 0.86f : 0.94f;
                int cHi = d ? (cd == STORM ? 0xFF6E7A8E : cd == PARTLY ? 0xFFF2F6FB : 0xFFE3E9F0)
                            : (cd == STORM ? 0xFF3E4757 : 0xFF46536D);
                int cLo = d ? (cd == STORM ? 0xFF4A5468 : 0xFFB6C4D3)
                            : (cd == STORM ? 0xFF262D3A : 0xFF29354C);
                float drift = 0.35f + wf * 2.6f;
                for (int i = 0; i < cloudN; i++) {
                    float cwN = cw[i];
                    float span = 1f + cwN;
                    float xn = (cx0[i] + t * csp[i] * drift) % span;
                    if (xn < 0) xn += span;
                    xn -= cwN * 0.5f;
                    float cxp = xn * w, cyp = cy0[i] * h, pwd = cwN * w, phd = cwN * 0.42f * h;
                    bloom(c, cxp + pwd * 0.50f, cyp + phd * 0.66f, pwd * 0.62f, phd * 1.15f, false, cLo, cloudA * 0.80f);
                    bloom(c, cxp + pwd * 0.30f, cyp + phd * 0.52f, pwd * 0.42f, phd * 0.95f, true, cHi, cloudA * 0.88f);
                    bloom(c, cxp + pwd * 0.72f, cyp + phd * 0.48f, pwd * 0.44f, phd * 1.00f, true, cHi, cloudA * 0.88f);
                    bloom(c, cxp + pwd * 0.52f, cyp + phd * 0.34f, pwd * 0.40f, phd * 1.05f, true, cHi, cloudA);
                }
            }

            // niebla o humedad alta: franjas suaves que se deslizan
            if (cd == FOG || hf > 0.55f) {
                float mistA = cd == FOG ? (d ? 0.42f : 0.26f) : (hf - 0.55f) * (d ? 0.85f : 0.5f);
                int mc = d ? 0xFFF2F6F8 : 0xFFC7D2E0;
                for (int i = 0; i < 4; i++) {
                    float spd = (i % 2 == 0 ? 0.010f : -0.014f) * (0.6f + wf);
                    float xn = ((i * 0.31f + t * spd) % 1.6f + 1.6f) % 1.6f - 0.3f;
                    float y = h * (0.24f + 0.18f * i);
                    bloom(c, (xn + 0.30f) * w, y, w * 0.55f, h * (0.10f + 0.03f * i), true, mc, mistA * 0.55f);
                }
            }

            // rachas de viento
            if (wf > 0.30f && cd != FOG) {
                sp.setStyle(Paint.Style.STROKE);
                sp.setStrokeCap(Paint.Cap.ROUND);
                int n = (int) (3 + wf * 7);
                for (int i = 0; i < n; i++) {
                    float seed = (i * 0.137f) % 1f;
                    float yy = (0.05f + ((i * 0.37f + 0.11f) % 1f) * 0.75f) * h;
                    float len = w * (0.09f + 0.10f * ((i * 0.53f) % 1f));
                    float spd = 0.35f + 0.55f * ((i * 0.71f) % 1f);
                    float xn = ((seed + t * spd * (0.4f + wf)) % 1.4f) - 0.2f;
                    float x = xn * w;
                    sp.setColor(a(d ? 0xFFFFFFFF : 0xFFDCE8FF, 0.34f * wf * (0.5f + 0.5f * ((i * 0.29f) % 1f))));
                    sp.setStrokeWidth((1.1f + 1.1f * wf) * u);
                    path.reset();
                    path.moveTo(x, yy);
                    path.cubicTo(x + len * 0.35f, yy - 5 * u, x + len * 0.65f, yy + 5 * u, x + len, yy - 2 * u);
                    c.drawPath(path, sp);
                }
            }

            // polvo
            if (cd == DUST) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 0, 0, h, new int[]{a(0xFFE8BC7A, 0f), a(0xFFE8BC7A, 0.26f), a(0xFFD9A55F, 0.40f)}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(null);
                sp.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 90; i++) {
                    float spd = (0.10f + us[i] * 0.35f) * (0.5f + wf * 1.5f);
                    ux[i] += spd * dt;
                    if (ux[i] > 1.06f) ux[i] -= 1.12f;
                    float yy = uy[i] * h + (float) Math.sin(t * (0.9f + us[i]) + ua[i]) * 6f * u;
                    int al = Math.round(255 * (0.16f + 0.34f * ua[i]) * (0.55f + 0.45f * us[i]));
                    sp.setColor((al << 24) | (d ? 0xFFE7C08A : 0xFFC9A574));
                    c.drawCircle(ux[i] * w, yy, (0.9f + us[i] * 2.0f) * u, sp);
                }
            }

            // lluvia
            int drops = cd == DRIZZLE ? 40 : cd == RAIN ? 120 : cd == STORM ? 170 : 0;
            if (drops > 0) {
                float fall = cd == STORM ? 1.5f : cd == DRIZZLE ? 0.75f : 1.15f;
                float slant = 0.10f + 0.22f * wf;
                sp.setStyle(Paint.Style.STROKE);
                sp.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < drops; i++) {
                    dy[i] += dsp[i] * dt * fall * 1.7f;
                    dx[i] -= dt * (0.02f + wf * 0.25f) * dsp[i];
                    if (dy[i] > 1.12f) dy[i] -= 1.24f;
                    if (dx[i] < -0.08f) dx[i] += 1.18f;
                    if (dx[i] > 1.1f) dx[i] -= 1.18f;
                    float x = dx[i] * w, y = dy[i] * h;
                    float len = dl[i] * h * (0.5f + 0.5f * dsp[i]) * (cd == DRIZZLE ? 0.55f : 0.95f);
                    sp.setStrokeWidth((1.1f + dl[i] * 1.5f) * u);
                    int al = Math.round(255 * (cd == DRIZZLE ? 0.34f : 0.58f) * (0.55f + 0.45f * dl[i]) * (night ? 0.78f : 1f));
                    sp.setColor((al << 24) | 0xD9EEFF);
                    c.drawLine(x, y, x - slant * len, y + len, sp);
                }
            }

            // nieve
            if (cd == SNOW) {
                sp.setStyle(Paint.Style.FILL);
                for (int i = 0; i < NF; i++) {
                    fy[i] += (fs[i] * 0.055f + 0.02f) * dt * 1.6f;
                    fx[i] += (Math.sin(t * 1.2f + fph[i]) * 0.018f + 0.01f + wf * 0.16f) * dt * 1.4f;
                    if (fy[i] > 1.05f) fy[i] -= 1.1f;
                    if (fx[i] > 1.05f) fx[i] -= 1.1f;
                    if (fx[i] < -0.05f) fx[i] += 1.1f;
                    sp.setColor((Math.round(255 * (0.45f + 0.5f * fs[i])) << 24) | 0xFFFFFF);
                    c.drawCircle(fx[i] * w, fy[i] * h, (1.3f + fs[i] * 2.5f) * u, sp);
                }
            }

            // tormenta: relámpagos
            if (cd == STORM) {
                nextFlash -= dt;
                if (nextFlash <= 0f) {
                    flash = 1f;
                    flashSeq++;
                    nextFlash = 2.2f + ((flashSeq * 37) % 45) / 10f;
                }
                if (flash > 0f) {
                    p.setStyle(Paint.Style.FILL);
                    vp.setColor(0xFFCFE0FF);
                    vp.setAlpha(Math.round(flash * 0.40f * 255f));
                    c.drawRect(0, 0, w, h, vp);
                    if (flash > 0.45f) {
                        boolean b2 = (flashSeq & 1) == 1;
                        sp.setStyle(Paint.Style.STROKE);
                        sp.setStrokeJoin(Paint.Join.ROUND);
                        sp.setStrokeCap(Paint.Cap.ROUND);
                        for (int pass = 0; pass < 2; pass++) {
                            sp.setStrokeWidth(pass == 0 ? 7f * u : 2.2f * u);
                            sp.setColor(a(0xFFDCE8FF, pass == 0 ? 0.30f * flash : 0.95f * flash));
                            path.reset();
                            for (int i = 0; i < 7; i++) {
                                float x = (b2 ? bx2[i] : bx1[i]) * w, y = (b2 ? by2[i] : by1[i]) * h;
                                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                            }
                            c.drawPath(path, sp);
                        }
                    }
                    flash -= dt * 3.6f;
                    if (flash < 0f) flash = 0f;
                }
            } else flash = 0f;

            if (running) postInvalidateDelayed(33);
        }
    }
}
