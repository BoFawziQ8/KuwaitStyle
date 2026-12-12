package com.stradaos.launcher;

import android.app.Activity;
import android.content.Context;

/**
 * KuwaitStyle no vende nada: esta clase existe solo para que el código heredado de StradaOS compile.
 * Todo queda en UNAVAILABLE y las funciones de pago nunca se llaman.
 */
final class Pay {
    private Pay() { }

    static final int OK = 0, CANCEL = 1, PENDING = 2, UNAVAILABLE = 3, ERROR = 4, NOT_FOR_SALE = 5, NET = 6;

    interface Cb { void done(int code); }

    static String lastDebug = "";

    static boolean owns(Context c, String theme) { return false; }
    static boolean pending(Context c, String theme) { return false; }
    static int ownedCount(Context c) { return 0; }
    static void init(Context c, Runnable changed) { }
    static void end() { }
    static void prices(Context c, Cb cb) { if (cb != null) cb.done(UNAVAILABLE); }
    static String price(String theme) { return null; }
    static boolean forSale(String theme) { return false; }
    static void buy(Activity a, String theme, Cb cb) { if (cb != null) cb.done(UNAVAILABLE); }
    static void refresh(Context c, Cb cb) { if (cb != null) cb.done(UNAVAILABLE); }
}
