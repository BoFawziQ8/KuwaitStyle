package com.stradaos.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;

/**
 * Pantalla auxiliar para dividir la pantalla con un toque (Android 12L+).
 * Mientras está a pantalla completa abre la app derecha con FLAG_ACTIVITY_LAUNCH_ADJACENT (el sistema divide
 * la pantalla y la pone al lado) y luego la app izquierda encima, que sustituye a esta pantalla; al final se cierra.
 * Misma técnica que usan las cajas CarlinKit (DuoPanel / split nativo): no pide permisos extra.
 */
public class SplitPairActivity extends Activity {
    private static final int FLAG_LAUNCH_ADJACENT = 0x00001000;
    private static long lastToken;
    private final Handler h = new Handler();

    public static boolean supported() { return Build.VERSION.SDK_INT >= 32; }

    public static void launch(Context c, String left, String right, boolean swap) {
        if (!supported()) return;
        Intent i = new Intent(c, SplitPairActivity.class)
                .putExtra("l", left).putExtra("r", right).putExtra("s", swap)
                .putExtra("t", SystemClock.elapsedRealtime())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        c.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setBackgroundDrawable(new ColorDrawable(0xFF15171C));
        // la división puede recrear esta pantalla: no repetir la secuencia
        long token = getIntent().getLongExtra("t", 0);
        if (b != null || token == lastToken) return;
        lastToken = token;
        final String l = getIntent().getStringExtra("l");
        final String r = getIntent().getStringExtra("r");
        if (l == null || r == null) { finish(); return; }
        boolean swap = getIntent().getBooleanExtra("s", false);
        final String adjacent = swap ? l : r;
        final String same = swap ? r : l;
        h.postDelayed(new Runnable() { public void run() { open(adjacent, FLAG_LAUNCH_ADJACENT); } }, 400);
        h.postDelayed(new Runnable() { public void run() { open(same, 0); } }, 1800);
        h.postDelayed(new Runnable() { public void run() {
            finish();
            overridePendingTransition(0, 0);
        } }, 2700);
    }

    private void open(String spec, int flags) {
        try {
            Intent i = appIntent(this, spec);
            if (i == null) return;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | flags);
            try { startActivity(i); }
            catch (Exception e) {
                // si rechaza el lanzamiento adyacente, se abre normal para que no quede en blanco
                i = appIntent(this, spec);
                if (i == null) return;
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }
        } catch (Throwable ignored) { }
    }

    static Intent appIntent(Context c, String spec) {
        if (spec == null || spec.length() == 0) return null;
        String comp = spec.startsWith("app:") ? spec.substring(4) : spec;
        ComponentName cn = ComponentName.unflattenFromString(comp);
        try {
            if (cn != null) {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_LAUNCHER);
                i.setComponent(cn);
                i.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                if (c.getPackageManager().resolveActivity(i, 0) != null) return i;
            }
            String pkg = cn != null ? cn.getPackageName() : comp;
            return c.getPackageManager().getLaunchIntentForPackage(pkg);
        } catch (Throwable e) { return null; }
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
