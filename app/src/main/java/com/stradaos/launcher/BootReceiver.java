package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** «Abrir StradaOS al encender»: para pantallas que siempre arrancan en su menú de fábrica (funciona en Android 4 a 9). */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        try { Adhan.schedule(c); } catch (Throwable ignored) { }
        // 1.0.16: al encender el equipo se busca actualización en cuanto abre KuwaitStyle (una vez por arranque)
        try { c.getSharedPreferences("launcher", 0).edit().putBoolean("upd_boot", true).apply(); } catch (Throwable ignored) { }
        if (!c.getSharedPreferences("launcher", 0).getBoolean("boot_open", false)) return;
        try {
            c.startActivity(new Intent(c, Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        } catch (Throwable ignored) { }
    }
}
