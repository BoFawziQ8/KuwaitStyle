package com.stradaos.launcher;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.service.notification.StatusBarNotification;

/**
 * 1.0.40: espejo de la navegación de la app de Google Maps. Su notificación de navegación trae la próxima maniobra:
 * título = distancia («300 m»), texto = indicación («toward Mubarak Al Kabeer St»), subtexto = viaje y ETA
 * («6 min · 1.6 km · 2:12 PM ETA»). Se guarda tal cual (ya viene en el idioma del sistema) para pintarla dentro de
 * las ventanas del tema; no se pide cuenta, clave ni SDK de Google.
 */
final class GmNav {
    static volatile boolean active;
    static volatile String dist = "", instr = "", sub = "";
    static volatile Bitmap icon;          // flecha de la maniobra (la del aviso de Google)
    static volatile long ver;             // sube con cada cambio
    static volatile Runnable onChange;    // Main: repinta la tarjeta al instante

    private GmNav() { }

    static boolean isMaps(String p) {
        return "com.google.android.apps.maps".equals(p) || "com.google.android.apps.mapslite".equals(p);
    }

    /** Lee una notificación de Google Maps; solo la de navegación (category=navigation) aporta datos. */
    static void note(Context ctx, StatusBarNotification sbn) {
        if (sbn == null || !isMaps(sbn.getPackageName())) return;
        Notification n;
        try { n = sbn.getNotification(); } catch (Throwable e) { return; }
        if (n == null || n.extras == null) return;
        if (!Notification.CATEGORY_NAVIGATION.equals(n.category)) return;
        String nd = str(n.extras.getCharSequence(Notification.EXTRA_TITLE));
        String ni = str(n.extras.getCharSequence(Notification.EXTRA_TEXT));
        String ns = str(n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
        if (nd.isEmpty() && ni.isEmpty()) return;
        Bitmap nb = iconOf(ctx, n);
        boolean changed = !active || !nd.equals(dist) || !ni.equals(instr) || !ns.equals(sub);
        active = true;
        dist = nd;
        instr = ni;
        sub = ns;
        if (nb != null) icon = nb;
        if (changed) {
            ver++;
            Runnable r = onChange;
            if (r != null) { try { r.run(); } catch (Throwable ignored) { } }
        }
    }

    static void clear() {
        if (!active && icon == null && dist.isEmpty() && instr.isEmpty() && sub.isEmpty()) return;
        active = false;
        dist = "";
        instr = "";
        sub = "";
        icon = null;
        ver++;
        Runnable r = onChange;
        if (r != null) { try { r.run(); } catch (Throwable ignored) { } }
    }

    private static String str(CharSequence c) {
        return c == null ? "" : c.toString().trim();
    }

    /** Flecha de la maniobra: el icono grande (mapa de bits de 48 px) o, si no, el pequeño del aviso. */
    private static Bitmap iconOf(Context ctx, Notification n) {
        try {
            Object lg = n.extras.get("android.largeIcon");
            if (lg instanceof Bitmap) return (Bitmap) lg;
            if (lg != null && Build.VERSION.SDK_INT >= 23) {
                Bitmap b = viaIcon(ctx, lg, 96);
                if (b != null) return b;
            }
        } catch (Throwable ignored) { }
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                Object si = Notification.class.getMethod("getSmallIcon").invoke(n);
                if (si != null) return viaIcon(ctx, si, 96);
            } catch (Throwable ignored) { }
        }
        return null;
    }

    /** android.graphics.drawable.Icon#loadDrawable(Context) sin nombrar la clase (minSdk 16). */
    private static Bitmap viaIcon(Context ctx, Object icon, int size) {
        try {
            Object d = icon.getClass().getMethod("loadDrawable", Context.class).invoke(icon, ctx);
            if (d instanceof Drawable) return draw((Drawable) d, size);
        } catch (Throwable ignored) { }
        return null;
    }

    private static Bitmap draw(Drawable d, int size) {
        try {
            int w = d.getIntrinsicWidth(), h = d.getIntrinsicHeight();
            Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            if (w > 0 && h > 0) {
                float k = Math.min((float) size / w, (float) size / h);
                int dw = Math.max(1, Math.round(w * k)), dh = Math.max(1, Math.round(h * k));
                d.setBounds((size - dw) / 2, (size - dh) / 2, (size + dw) / 2, (size + dh) / 2);
            } else {
                d.setBounds(0, 0, size, size);
            }
            d.draw(c);
            return b;
        } catch (Throwable e) {
            return null;
        }
    }
}
