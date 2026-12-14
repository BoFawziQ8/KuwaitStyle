package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.style.ForegroundColorSpan;
import android.view.MotionEvent;
import android.view.View;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;

/**
 * 2.38 (#80 de Audex-ia, saludo por voz #48): bienvenida al encender, unos 7 segundos.
 *
 * Fondo negro; la bandera de Kuwait (o assets/logo_kuwait.png si se pone uno) queda fija en el centro, encima del nombre y separado de él.
 * Por detrás de todo pasa una luz suave, de un lado a otro y despacio: el logo, las letras de «StradaOS» y el saludo
 * se iluminan solo donde la luz queda detrás de ellos. La segunda pasada termina en el centro, la luz se abre y todo
 * queda iluminado por completo; luego se desvanece hacia el launcher. Si suena la voz, el final la espera (hasta unos
 * segundos más) para que el nombre se diga entero.
 *
 * Se dibuja en código (sin video ni librerías) y solo con lo que el dibujo acelerado de Android 4.1 ya soporta: texto
 * y rectángulos con degradado y el mapa de bits del logo. Cada degradado tiene su propio objeto (en Android 4.x el
 * dibujo acelerado guarda una sola matriz por degradado y por cuadro). Tocar la pantalla o Atrás la salta.
 */
final class Welcome extends View {

    static final long DUR = 7600;
    // tiempos (ms)
    private static final long FADE_IN = 700, P1A = 400, P1B = 3200, P2B = 5200, REV_A = 4900, REV_B = 6100,
            HOLD = 6900, OUT = 700, VOICE_MAX = 5000;

    /** Cuando empieza a iluminarse todo (cuando suena la voz). */
    Runnable onImpact;
    /** Al terminar (quien la puso la quita). */
    Runnable onEnd;
    /** La voz, si hay: el final la espera. */
    Voice voice;
    /** Al saltar: quien la puso calla el audio del dua. */
    Runnable onSkip;
    /** Solo pruebas: la animación queda quieta en ese instante (ms). */
    long freezeAt = -1;

    /** Dua del viaje: fondo de la cabina y el hadiz completo, sin animación de luz ni saludo de voz. */
    private final boolean duaMode;
    private long minDur;

    private final String word = "KuwaitStyle", greet;
    private Bitmap src, logo, bg;
    private float flagX, flagY, flagW, flagH;
    private long t0 = -1, outA = HOLD;
    private boolean impacted, ended, skipped;

    // dua (medidas en px de pantalla)
    private final Paint bgP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint scrimP = new Paint(), dotP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint titleP = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG),
            bodyP = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG),
            sourceP = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG),
            hintP = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF bgRect = new RectF(), fullRect = new RectF();
    private StaticLayout dua1, dua2, dua3;
    private float blockLeft, blockW, bodyTop, srcBase, hintBase;
    private int bodyGap, divY, divW;

    private static final String DUA_TITLE = "دعاء الركوب";
    private static final String DUA_1 =
            "عن علي بن ربيعة قال: شَهِدْتُ عَلِيًّا وَأُتِيَ بِدَابَّةٍ لِيَرْكَبَهَا، فَلَمَّا وَضَعَ رِجْلَهُ فِي الرِّكَابِ قَالَ: بِسْمِ اللهِ،";
    private static final String DUA_2 =
            "فَلَمَّا اسْتَوَى عَلَى ظَهْرِهَا قَالَ: الْحَمْدُ لِلهِ،";
    private static final String DUA_3 =
            "ثُمَّ قَالَ: سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ * وَإِنَّا إِلَى رَبِّنَا لَمُنْقَلِبُونَ،";
    private static final String DUA_4 =
            "ثُمَّ قَالَ: الْحَمْدُ لِلهِ، ثَلَاثَ مَرَّاتٍ، ثُمَّ قَالَ: اللهُ أَكْبَرُ، ثَلَاثَ مَرَّاتٍ،";
    private static final String DUA_5 =
            "ثُمَّ قَالَ: سُبْحَانَكَ إِنِّي ظَلَمْتُ نَفْسِي فَاغْفِرْ لِي؛ فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ.";
    private static final String DUA_SOURCE = "صحيح أبي داود";
    private static final String DUA_HINT = "المس الشاشة للتخطي";

    // 1.0.12: el texto del dua va en negrita y centrado; la narración del hadiz y la fuente se distinguen por color
    private static final int DUA_INK = 0xFFF6F3EB, DUA_NARR = 0xFFDDB25C, DUA_TEAL = 0xFF17C3A2;
    private static final String[] DUA_NARRATION = {
            "عن علي بن ربيعة قال:",
            "فَلَمَّا وَضَعَ رِجْلَهُ فِي الرِّكَابِ قَالَ:",
            "فَلَمَّا اسْتَوَى عَلَى ظَهْرِهَا قَالَ:",
            "ثُمَّ قَالَ:",
            "ثَلَاثَ مَرَّاتٍ"
    };

    private final Paint dimP = text(0xFF202227), litP = text(Color.WHITE), fullP = text(Color.WHITE);
    private final Paint gDimP = text(0xFF1F2126), gLitP = text(Color.WHITE), gFullP = text(0xFFD3D6DD);
    private final Paint backP = new Paint(Paint.ANTI_ALIAS_FLAG), glowP = new Paint(Paint.ANTI_ALIAS_FLAG),
            logoP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private RadialGradient litG, gLitG, backG, glowG;
    private final Matrix mx = new Matrix();

    // medidas (px de la pantalla)
    private float W, H, u, ts, gs, by, gy, midY, gMidY, L, logoY, wordW, blockMid;

    private static final float GR = 100f;   // radio base de los degradados (se escalan con la matriz)

    Welcome(Context c, String greet) { this(c, greet, false); }

    Welcome(Context c, String greet, boolean duaMode) {
        super(c);
        this.greet = greet == null ? "" : greet;
        this.duaMode = duaMode;
        if (duaMode) {
            try {
                InputStream in = c.getAssets().open("welcome_bg_cockpit.jpg");
                bg = BitmapFactory.decodeStream(in);
                in.close();
            } catch (Throwable ignored) { }
            Typeface reg, bold;
            try { reg = Typeface.createFromAsset(c.getAssets(), "fonts/Amiri-Regular.ttf"); }
            catch (Throwable e) { reg = Typeface.SERIF; }
            try { bold = Typeface.createFromAsset(c.getAssets(), "fonts/Amiri-Bold.ttf"); }
            catch (Throwable e) { bold = Typeface.create(reg, Typeface.BOLD); }
            titleP.setTypeface(bold); titleP.setColor(DUA_TEAL); titleP.setTextAlign(Paint.Align.CENTER);
            bodyP.setTypeface(bold); bodyP.setColor(DUA_INK);
            sourceP.setTypeface(bold); sourceP.setColor(DUA_TEAL); sourceP.setTextAlign(Paint.Align.CENTER);
            hintP.setTypeface(reg); hintP.setColor(0xFF8C9499); hintP.setTextAlign(Paint.Align.CENTER);
            dotP.setColor(DUA_TEAL);
        } else {
            try {
                InputStream in = c.getAssets().open("logo_kuwait.png");
                src = BitmapFactory.decodeStream(in);
                in.close();
            } catch (Throwable ignored) { }
            Typeface bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
            for (Paint p : new Paint[]{dimP, litP, fullP}) p.setTypeface(bold);
        }
        setClickable(true);
    }

    private static Paint text(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setColor(color);
        p.setTextAlign(Paint.Align.CENTER);
        return p;
    }

    /** Mantiene la pantalla hasta que termine el audio del dua (y un respiro). */
    void extendTo(long ms) { if (ms > minDur) minDur = ms; }

    private void sizeDua() {
        titleP.setTextSize(32 * u);
        sourceP.setTextSize(18 * u);
        hintP.setTextSize(12 * u);
        blockW = Math.max(1, Math.round(W * 0.80f));
        blockLeft = (W - blockW) / 2f;
        bodyTop = 118 * u;
        bodyGap = Math.round(9 * u);
        float bottom = bodyTop;
        // negrita y más grande; si no cabe entre el título y la fuente, se reduce sola (pantallas bajas)
        for (int k = 0; k < 9; k++) {
            bodyP.setTextSize(24 * u * (float) Math.pow(0.94, k));
            dua1 = duaLayout(duaText(DUA_1 + "\n" + DUA_2));
            dua2 = duaLayout(duaText(DUA_3));
            dua3 = duaLayout(duaText(DUA_4 + "\n" + DUA_5));
            bottom = bodyTop + dua1.getHeight() + bodyGap + dua2.getHeight() + bodyGap + dua3.getHeight();
            if (bottom + 40 * u <= H - 40 * u) break;
        }
        srcBase = Math.min(H - 34 * u, bottom + 36 * u) - sourceP.ascent();
        hintBase = H - 14 * u;
        divY = Math.round(101 * u);
        divW = Math.round(82 * u);
        if (bg != null) {
            float sc = Math.max(W / (float) bg.getWidth(), H / (float) bg.getHeight());
            float dw = bg.getWidth() * sc, dh = bg.getHeight() * sc;
            bgRect.set((W - dw) / 2f, (H - dh) / 2f, (W + dw) / 2f, (H + dh) / 2f);
        }
    }

    /** Texto del dua con la narración del hadiz en color propio, para separarla de las palabras del dua. */
    private SpannableStringBuilder duaText(String s) {
        SpannableStringBuilder b = new SpannableStringBuilder(s);
        for (String phrase : DUA_NARRATION) {
            int at = 0;
            while (true) {
                int i = s.indexOf(phrase, at);
                if (i < 0) break;
                b.setSpan(new ForegroundColorSpan(DUA_NARR), i, i + phrase.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                at = i + phrase.length();
            }
        }
        return b;
    }

    private StaticLayout duaLayout(CharSequence s) {
        return new StaticLayout(s, bodyP, (int) blockW, Layout.Alignment.ALIGN_CENTER, 1.20f, 0f, false);
    }

    private void drawDua(Canvas c, float t, float ga) {
        float al = ga * clamp(t / 700f);
        int alpha = a(al);
        if (bg != null) {
            bgP.setAlpha(alpha);
            c.drawBitmap(bg, null, bgRect, bgP);
            scrimP.setColor(Color.BLACK);
            scrimP.setAlpha(a(al * 0.565f));
            c.drawRect(0, 0, W, H, scrimP);
        } else {
            c.drawColor(Color.argb(alpha, 0, 0, 0));
        }
        if (dua1 == null) return;

        // una sola capa con la transparencia del cuadro: así el texto con colores (spans) también aparece suave
        int layer = -1;
        if (alpha < 255) {
            try {
                fullRect.set(0, 0, W, H);
                layer = c.saveLayerAlpha(fullRect, alpha, Canvas.ALL_SAVE_FLAG);
            } catch (Throwable e) { layer = -1; }
        }
        if (layer < 0) { titleP.setAlpha(alpha); dotP.setAlpha(alpha); bodyP.setAlpha(alpha); sourceP.setAlpha(alpha); }
        else { titleP.setAlpha(255); dotP.setAlpha(255); bodyP.setAlpha(255); sourceP.setAlpha(255); }

        c.drawText(DUA_TITLE, W / 2f, 80 * u, titleP);
        c.drawRect(W / 2f - divW / 2f, divY, W / 2f + divW / 2f, divY + Math.max(1f, 1.5f * u), dotP);

        float y = bodyTop;
        drawLayout(c, dua1, y);
        y += dua1.getHeight() + bodyGap;
        drawLayout(c, dua2, y);
        y += dua2.getHeight() + bodyGap;
        drawLayout(c, dua3, y);

        c.drawText(DUA_SOURCE, W / 2f, srcBase, sourceP);
        hintP.setAlpha(layer < 0 ? a(al * 0.85f) : 217);
        c.drawText(DUA_HINT, W / 2f, hintBase, hintP);
        if (layer >= 0) c.restoreToCount(layer);
    }

    private void drawLayout(Canvas c, StaticLayout l, float y) {
        c.save();
        c.translate(blockLeft, y);
        l.draw(c);
        c.restore();
    }

    private void end() {
        if (ended) return;
        ended = true;
        post(new Runnable() { public void run() { if (onEnd != null) onEnd.run(); } });
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w <= 0 || h <= 0) return;
        W = w; H = h;
        u = Math.min(w / 1024f, h / 600f);
        if (duaMode) { sizeDua(); return; }
        ts = 124 * u;
        dimP.setTextSize(ts);
        wordW = dimP.measureText(word);
        if (wordW > W * 0.8f) { ts *= W * 0.8f / wordW; dimP.setTextSize(ts); wordW = dimP.measureText(word); }
        litP.setTextSize(ts); fullP.setTextSize(ts);
        gs = 30 * u;
        gDimP.setTextSize(gs);
        float gw = gDimP.measureText(greet);
        if (gw > W * 0.9f) gs *= W * 0.9f / gw;
        gDimP.setTextSize(gs); gLitP.setTextSize(gs); gFullP.setTextSize(gs);
        L = 96 * u;
        // bloque centrado en la pantalla: logo, espacio, nombre y saludo (medidas desde la línea base del nombre)
        float gap = 38 * u;
        float top = ts * 0.74f + gap + L;           // del renglón del nombre hacia arriba
        float bottom = ts * 0.62f + gs * 0.3f;      // hacia abajo, hasta el pie del saludo
        by = H / 2f + (top - bottom) / 2f;
        midY = by - ts * 0.36f;
        gy = by + ts * 0.62f;
        gMidY = gy - gs * 0.35f;
        logoY = by - ts * 0.74f - gap - L / 2f;
        blockMid = (logoY + gMidY) / 2f;
        // bandera de Kuwait (sin logo): 3:2, un poco más ancha que el hueco del logo
        flagW = L * 1.7f; flagH = flagW * 2f / 3f;
        flagX = W / 2f - flagW / 2f; flagY = logoY - flagH / 2f;
        if (src != null) {
            int px = Math.max(16, Math.round(L));
            try { logo = Bitmap.createScaledBitmap(src, px, px, true); } catch (Throwable e) { logo = src; }
        }
        // luz de las letras: blanca en el centro, un poco rosada en el borde (el rojo del logo) y transparente afuera
        int[] lc = {0xFFFFFFFF, 0xFFFFDDD4, 0x00FE3211};
        float[] lp = {0f, 0.5f, 1f};
        litG = new RadialGradient(0, 0, GR, lc, lp, Shader.TileMode.CLAMP);
        gLitG = new RadialGradient(0, 0, GR, lc, lp, Shader.TileMode.CLAMP);
        litP.setShader(litG);
        gLitP.setShader(gLitG);
        // la luz de atrás: blanca cálida en el centro que se vuelve roja y se apaga
        // (solo 3 colores, como todos los degradados de aquí: con 4 el dibujo por software de Android 14 tumbaba el emulador)
        backG = new RadialGradient(0, 0, GR, new int[]{0x3CFFF3EE, 0x18FE5A3C, 0x00FE3211},
                new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP);
        backP.setShader(backG);
        // brillo rojo final detrás de todo el bloque
        glowG = new RadialGradient(0, 0, GR, new int[]{0x46FE3211, 0x1AFE3211, 0x00FE3211}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        glowP.setShader(glowG);
    }

    /** Bandera de Kuwait: franjas verde, blanca y roja con el trapecio negro. */
    private void flag(Canvas c, int alpha) {
        if (flagW <= 0 || alpha <= 0) return;
        float x = flagX, y = flagY, w = flagW, h = flagH, band = h / 3f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] cols = {0xFF007A3D, 0xFFFFFFFF, 0xFFCE1126};
        for (int i = 0; i < 3; i++) {
            p.setColor(cols[i]);
            p.setAlpha(alpha);
            c.drawRect(x, y + band * i, x + w, y + band * (i + 1), p);
        }
        android.graphics.Path trap = new android.graphics.Path();
        float tw = w * 0.28f;
        trap.moveTo(x, y);
        trap.lineTo(x + tw, y + h * 0.28f);
        trap.lineTo(x + tw, y + h * 0.72f);
        trap.lineTo(x, y + h);
        trap.close();
        p.setColor(0xFF000000);
        p.setAlpha(alpha);
        c.drawPath(trap, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 1.5f * u));
        p.setColor(0x40FFFFFF);
        p.setAlpha(alpha);
        c.drawRect(x, y, x + w, y + h, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) skip();
        return true;
    }

    /** Salta al final (se desvanece). Si aún no había empezado la voz, tampoco suena. */
    void skip() {
        long now = SystemClock.uptimeMillis();
        skipped = true;
        if (onSkip != null) try { onSkip.run(); } catch (Throwable ignored) { }
        if (freezeAt >= 0) { freezeAt = -1; impacted = true; outA = HOLD; t0 = now - HOLD; invalidate(); return; }
        long t = t0 < 0 ? 0 : now - t0;
        if (t >= outA) return;
        impacted = true;
        outA = Math.max(t, REV_B);
        t0 = now - outA;
        invalidate();
    }

    /** Milisegundos que le faltan (para no abrir otras cosas encima). */
    long remaining() {
        if (ended) return 0;
        long t = t0 < 0 ? 0 : SystemClock.uptimeMillis() - t0;
        long out = skipped ? outA : Math.max(outA, minDur);
        return Math.max(0, out + OUT - t);
    }

    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static float easeInOut(float p) { return (float) (0.5 - 0.5 * Math.cos(Math.PI * p)); }
    private static int a(float f) { return Math.max(0, Math.min(255, Math.round(255 * f))); }

    /** Pone el degradado centrado en (x, y) con radios rx, ry. */
    private void place(Shader g, float x, float y, float rx, float ry) {
        mx.setScale(rx / GR, ry / GR);
        mx.postTranslate(x, y);
        g.setLocalMatrix(mx);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (W <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (t0 < 0) t0 = now;
        float t = freezeAt >= 0 ? freezeAt : now - t0;
        // el final espera a que termine la voz (como mucho VOICE_MAX más)
        if (freezeAt < 0 && t >= outA && t < HOLD + VOICE_MAX && voice != null && voice.busy()) outA = (long) t + 1;
        // el dua dura lo que dura su audio
        if (freezeAt < 0 && !skipped && t >= outA && t < minDur) outA = (long) t + 1;

        float ga = t < outA ? 1f : 1f - clamp((t - outA) / (float) OUT);
        if (duaMode) {
            drawDua(c, t, ga);
            if (freezeAt >= 0) return;
            if (t >= outA + OUT) { end(); return; }
            postInvalidateOnAnimation();
            return;
        }
        float dimA = clamp(t / FADE_IN);
        float cx = W / 2;

        // la luz de atrás: entra por la izquierda, cruza despacio, vuelve y se queda en el centro
        float lx;
        if (t < P1B) lx = -0.25f * W + 1.5f * W * easeInOut(clamp((t - P1A) / (float) (P1B - P1A)));
        else lx = 1.25f * W - 0.75f * W * (1 - (1 - clamp((t - P1B) / (float) (P2B - P1B))) * (1 - clamp((t - P1B) / (float) (P2B - P1B))));
        float full = easeInOut(clamp((t - REV_A) / (float) (REV_B - REV_A)));
        float gFull = easeInOut(clamp((t - REV_A - 300) / (float) (REV_B - REV_A)));
        if (t >= REV_A && !impacted && freezeAt < 0) {
            impacted = true;
            if (onImpact != null) try { onImpact.run(); } catch (Throwable ignored) { }
        }

        c.drawColor(Color.argb(a(ga), 0, 0, 0));

        // 1) la luz detrás de todo; al final se abre y deja un brillo rojo detrás del bloque
        if (full < 1) {
            float rx = ts * 2.3f * (1 + 1.2f * full), ry = ts * 1.7f * (1 + 0.8f * full);
            place(backG, lx, blockMid, rx, ry);
            backP.setAlpha(a(ga * dimA * (1 - full)));
            c.drawRect(lx - rx, blockMid - ry, lx + rx, blockMid + ry, backP);
        }
        if (full > 0) {
            float rx = Math.max(wordW * 0.85f, L * 2), ry = ts * 1.9f;
            place(glowG, cx, blockMid, rx, ry);
            glowP.setAlpha(a(ga * full));
            c.drawRect(cx - rx, blockMid - ry, cx + rx, blockMid + ry, glowP);
        }

        // 2) el logo (si se puso uno) o la bandera de Kuwait: apagados, se encienden cuando la luz pasa detrás
        if (logo != null) {
            float d = (lx - cx) / (ts * 1.6f);
            float lit = Math.max(full, (float) Math.exp(-d * d));
            logoP.setAlpha(a(ga * Math.max(dimA * 0.16f, lit)));
            c.drawBitmap(logo, cx - logo.getWidth() / 2f, logoY - logo.getHeight() / 2f, logoP);
        } else {
            float d = (lx - cx) / (ts * 1.6f);
            float lit = Math.max(full, (float) Math.exp(-d * d));
            flag(c, a(ga * Math.max(dimA * 0.22f, lit)));
        }

        // 3) el nombre: apagado, iluminado donde la luz queda detrás, y entero al final
        dimP.setAlpha(a(dimA * ga * (1 - full)));
        c.drawText(word, cx, by, dimP);
        if (full < 1) {
            place(litG, lx, midY, ts * 1.6f, ts * 1.2f);
            litP.setAlpha(a(ga * dimA * (1 - full)));
            c.drawText(word, cx, by, litP);
        }
        if (full > 0) {
            fullP.setAlpha(a(ga * full));
            c.drawText(word, cx, by, fullP);
        }

        // 4) el saludo, igual (un poco menos de luz)
        if (greet.length() > 0) {
            gDimP.setAlpha(a(dimA * ga * (1 - gFull)));
            c.drawText(greet, cx, gy, gDimP);
            if (gFull < 1) {
                place(gLitG, lx, gMidY, ts * 1.5f, ts * 1.0f);
                gLitP.setAlpha(a(ga * dimA * 0.85f * (1 - gFull)));
                c.drawText(greet, cx, gy, gLitP);
            }
            if (gFull > 0) {
                gFullP.setAlpha(a(ga * gFull));
                c.drawText(greet, cx, gy, gFullP);
            }
        }

        if (freezeAt >= 0) return;
        if (t >= outA + OUT) { end(); return; }
        postInvalidateOnAnimation();
    }

    // ───────────────────────── voz ─────────────────────────

    /** Estado de la última voz (para Ajustes): null = bien o sin probar. */
    static volatile String voiceNote;

    /**
     * Saludo por voz con el motor de voz del sistema (sin internet). Arranca al empezar la bienvenida (el motor tarda
     * en cargar en las radios lentas) y habla cuando se le pide, si ya está listo; si llega tarde, habla al estar listo
     * dentro de unos segundos o no habla. Si no hay voz para el idioma, solo queda el texto.
     */
    static final class Voice implements TextToSpeech.OnInitListener {
        private final Handler h = new Handler(Looper.getMainLooper());
        private final String text;
        private final Locale loc;
        private TextToSpeech tts;
        private boolean ready, want, done, retried;
        private long wantAt, saidAt;
        private final Context app;
        private AudioManager.OnAudioFocusChangeListener focus;
        /**
         * 2.47 (#118, AC8227L con Android 8.1): al encender, el motor de voz puede tardar más de 6 s en cargar o fallar
         * la primera vez porque el sistema aún no lo arrancó. Ahora espera hasta 20 s para hablar (aunque ya terminó la
         * animación), reintenta una vez y pide el sonido (foco de audio) mientras habla.
         */
        private static final long WAIT_MS = 20000;

        Voice(Context c, String text, Locale loc) {
            this.text = text;
            this.loc = loc;
            this.app = c.getApplicationContext();
            create();
            h.postDelayed(new Runnable() { public void run() { shutdown(); } }, 45000);
        }

        private void create() {
            try { tts = new TextToSpeech(app, this); }
            catch (Throwable e) { voiceNote = "No voice was found on this screen"; tts = null; }
        }

        public void onInit(final int status) {
            // en algunas versiones llega dentro del propio constructor (sin motor de voz): se atiende después
            h.post(new Runnable() { public void run() { init(status); } });
        }

        private void init(int status) {
            if (done || tts == null) return;
            if (status != TextToSpeech.SUCCESS) {
                if (!retried) {      // al encender el motor aún no estaba listo: se prueba otra vez en 4 s
                    retried = true;
                    try { tts.shutdown(); } catch (Throwable ignored) { }
                    tts = null;
                    h.postDelayed(new Runnable() { public void run() { if (!done) create(); } }, 4000);
                    return;
                }
                voiceNote = "No voice was found on this screen"; shutdown(); return;
            }
            try {
                Locale use = loc;
                if (tts.isLanguageAvailable(use) < TextToSpeech.LANG_AVAILABLE) {
                    use = new Locale(loc.getLanguage());
                    if (tts.isLanguageAvailable(use) < TextToSpeech.LANG_AVAILABLE) use = null;
                }
                if (use == null) { voiceNote = "There's no voice for this language on this screen: only the text is shown"; shutdown(); return; }
                tts.setLanguage(use);
                ready = true;
                voiceNote = null;
                if (want && SystemClock.uptimeMillis() - wantAt < WAIT_MS) say();
            } catch (Throwable e) { voiceNote = "No voice was found on this screen"; shutdown(); }
        }

        void speak() {
            want = true;
            wantAt = SystemClock.uptimeMillis();
            if (ready) say();
        }

        @SuppressWarnings("deprecation")
        private void say() {
            if (done || tts == null) return;
            try {
                try {
                    focus = new AudioManager.OnAudioFocusChangeListener() { public void onAudioFocusChange(int f) { } };
                    ((AudioManager) app.getSystemService(Context.AUDIO_SERVICE)).requestAudioFocus(focus, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
                } catch (Throwable ignored) { }
                HashMap<String, String> p = new HashMap<String, String>();
                p.put(TextToSpeech.Engine.KEY_PARAM_STREAM, String.valueOf(AudioManager.STREAM_MUSIC));
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, p);
                // un silencio detrás: en algunas radios el sonido se corta al terminar y se comía el final del nombre
                tts.playSilence(900, TextToSpeech.QUEUE_ADD, p);
            } catch (Throwable ignored) { }
            want = false;
            saidAt = SystemClock.uptimeMillis();
            h.postDelayed(new Runnable() { public void run() { shutdown(); } }, 15000);
        }

        /** Todavía va a hablar o está hablando. */
        boolean busy() {
            if (done || tts == null) return false;
            long now = SystemClock.uptimeMillis();
            if (want) return now - wantAt < WAIT_MS;
            if (saidAt > 0 && now - saidAt < 1500) return true;   // el motor tarda un momento en empezar
            try { return tts.isSpeaking(); } catch (Throwable e) { return false; }
        }

        void shutdown() {
            if (done) return;
            done = true;
            try { if (tts != null) tts.shutdown(); } catch (Throwable ignored) { }
            tts = null;
            try { if (focus != null) ((AudioManager) app.getSystemService(Context.AUDIO_SERVICE)).abandonAudioFocus(focus); } catch (Throwable ignored) { }
            focus = null;
        }
    }
}
