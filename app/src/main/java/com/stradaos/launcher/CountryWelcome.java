package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Saludo a pantalla completa al salir de Kuwait: la bandera del país al que se llega, grande, y «Welcome to …».
 * Se quita solo a los ~6,5 s o al tocar la pantalla. Todo se dibuja en onDraw (sin vistas hijas), igual que la
 * bienvenida de encendido.
 */
final class CountryWelcome extends View {

    private static final long FADE_IN = 450, FLAG_DELAY = 90, FLAG_IN = 540, TEXT_DELAY = 360, TEXT_IN = 460,
            HINT_DELAY = 780, HINT_IN = 450, HOLD = 6000, OUT = 550;

    /** Al terminar (quien la puso la quita). */
    Runnable onEnd;

    private final Bitmap flag;
    private final String text, hint;
    private final int bgColor, textColor, mutedColor, accent;
    private final boolean light;
    private final float fontScale;

    private final Paint bgP = new Paint(), glowP = new Paint(Paint.ANTI_ALIAS_FLAG), shadowP = new Paint(Paint.ANTI_ALIAS_FLAG),
            borderP = new Paint(Paint.ANTI_ALIAS_FLAG), flagP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG),
            textP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG),
            hintP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path clip = new Path();
    private final RectF flagRect = new RectF(), shadowRect = new RectF();
    private RadialGradient glow;
    private float W, H, u, radius, flagCx, flagCy, textBase, hintBase, glowR, shadowDy, textSlide;
    private long t0 = -1, outStart = HOLD;
    private boolean ended;

    CountryWelcome(Context c, Bitmap flag, String text, String hint, int bgColor, int textColor, int mutedColor,
                   int accent, boolean light, float fontScale) {
        super(c);
        this.flag = flag;
        this.text = text == null ? "" : text;
        this.hint = hint == null ? "" : hint;
        this.bgColor = bgColor;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accent = accent;
        this.light = light;
        this.fontScale = Math.max(0.85f, Math.min(1.35f, fontScale));
        textP.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textP.setTextAlign(Paint.Align.CENTER);
        hintP.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        hintP.setTextAlign(Paint.Align.CENTER);
        borderP.setStyle(Paint.Style.STROKE);
        setClickable(true);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w <= 0 || h <= 0) return;
        W = w;
        H = h;
        boolean portrait = H > W;
        u = portrait ? Math.min(W / 600f, H / 1024f) : Math.min(W / 1024f, H / 600f);

        // bandera: lo más grande que quepa en su hueco, sin deformar (cada país tiene su proporción)
        float maxW = W * (portrait ? 0.74f : 0.5f), maxH = H * (portrait ? 0.36f : 0.46f);
        float fw = maxW, fh = maxW * 2f / 3f;
        if (flag != null && flag.getWidth() > 0 && flag.getHeight() > 0) {
            float sc = Math.min(maxW / flag.getWidth(), maxH / flag.getHeight());
            fw = flag.getWidth() * sc;
            fh = flag.getHeight() * sc;
        }
        radius = Math.min(fw, fh) * 0.085f;

        // texto: grande; se encoge solo si a lo ancho no cabe
        float ts = 56 * u * fontScale;
        float maxTextW = W * 0.9f;
        textP.setTextSize(ts);
        float tw = textP.measureText(text);
        if (tw > maxTextW && tw > 0) {
            ts *= maxTextW / tw;
            textP.setTextSize(ts);
        }
        Paint.FontMetrics fm = textP.getFontMetrics();
        float textH = fm.descent - fm.ascent;
        float gap = 36 * u;
        float blockH = fh + gap + textH;
        float top = Math.max(20 * u, (H - blockH) / 2f - 6 * u);
        flagCx = W / 2f;
        flagCy = top + fh / 2f;
        flagRect.set(flagCx - fw / 2f, top, flagCx + fw / 2f, top + fh);
        shadowDy = Math.max(4f, 10 * u);
        shadowRect.set(flagRect);
        shadowRect.offset(0, shadowDy);
        textBase = top + fh + gap - fm.ascent;
        textSlide = 14 * u;
        hintP.setTextSize(15 * u * fontScale);
        hintBase = H - 26 * u;
        glowR = Math.max(fw * 0.95f, fh * 1.5f);
        int[] cols = {(accent & 0x00FFFFFF) | ((light ? 0x2E : 0x44) << 24), accent & 0x00FFFFFF};
        glow = new RadialGradient(flagCx, flagCy, glowR, cols, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        glowP.setShader(glow);
        borderP.setStrokeWidth(Math.max(1.5f, 2f * u));
    }

    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static float easeOut(float p) { float q = 1 - p; return 1 - q * q * q; }
    private static int a(float f) { return Math.max(0, Math.min(255, Math.round(255 * f))); }

    private void end() {
        if (ended) return;
        ended = true;
        post(new Runnable() { public void run() { if (onEnd != null) onEnd.run(); } });
    }

    /** Tocar la pantalla: se desvanece ya. */
    void skip() {
        long now = SystemClock.uptimeMillis();
        long t = t0 < 0 ? 0 : now - t0;
        if (t >= outStart) return;
        outStart = Math.max(t, 150);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) skip();
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (W <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (t0 < 0) t0 = now;
        float t = now - t0;
        float ga = t < outStart ? 1f : 1f - clamp((t - outStart) / (float) OUT);
        if (ga <= 0f) { end(); return; }

        // fondo del tema
        bgP.setColor(bgColor);
        bgP.setAlpha(a(ga * clamp(t / (float) FADE_IN)));
        c.drawRect(0, 0, W, H, bgP);

        // bandera: entra creciendo un poco y con su halo de color
        float fp = easeOut(clamp((t - FLAG_DELAY) / (float) FLAG_IN));
        float fAlpha = ga * fp;
        if (flag != null && fAlpha > 0f) {
            glowP.setAlpha(a(fAlpha));
            c.drawRect(flagCx - glowR, flagCy - glowR, flagCx + glowR, flagCy + glowR, glowP);

            c.save();
            float sc = 0.86f + 0.14f * fp;
            c.translate(flagCx, flagCy);
            c.scale(sc, sc);
            c.translate(-flagCx, -flagCy);

            shadowP.setColor(0xFF000000);
            shadowP.setAlpha(a(fAlpha * (light ? 0.20f : 0.45f)));
            c.drawRoundRect(shadowRect, radius, radius, shadowP);

            clip.reset();
            clip.addRoundRect(flagRect, radius, radius, Path.Direction.CW);
            c.save();
            c.clipPath(clip);
            flagP.setAlpha(a(fAlpha));
            c.drawBitmap(flag, null, flagRect, flagP);
            c.restore();

            borderP.setColor(light ? 0xFF000000 : 0xFFFFFFFF);
            borderP.setAlpha(a(fAlpha * (light ? 0.16f : 0.22f)));
            c.drawRoundRect(flagRect, radius, radius, borderP);
            c.restore();
        }

        // «Welcome to …»
        float tp = easeOut(clamp((t - TEXT_DELAY) / (float) TEXT_IN));
        float tAlpha = ga * tp;
        if (tAlpha > 0f) {
            textP.setColor(textColor);
            textP.setAlpha(a(tAlpha));
            c.drawText(text, W / 2f, textBase + (1 - tp) * textSlide, textP);
        }

        // «Tap anywhere to continue»
        float hp = clamp((t - HINT_DELAY) / (float) HINT_IN);
        if (hp > 0f) {
            hintP.setColor(mutedColor);
            hintP.setAlpha(a(ga * hp * 0.85f));
            c.drawText(hint, W / 2f, hintBase, hintP);
        }

        if (t >= outStart + OUT) { end(); return; }
        postInvalidateOnAnimation();
    }
}
