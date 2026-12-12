package com.stradaos.launcher;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * KuwaitStyle: un widget de Android en el hueco del mapa del inicio (Ajustes → Mapa y clima → Tarjeta del centro).
 * Android solo deja mostrarlos a la pantalla de inicio: si KuwaitStyle no es el inicio, el widget no se puede
 * añadir y la tarjeta lo explica. El permiso se pide una vez con el cuadro del sistema.
 */
public class WidgetCard {

    private static final int HOST_ID = 0x5A17;      // fijo: los widgets elegidos siguen valiendo al reiniciar
    static final String PREF_ID = "widget_id";

    private static AppWidgetHost host;
    /** La vista ya creada se reutiliza: crear otra en cada dibujado del inicio las iría acumulando. */
    private static AppWidgetHostView cached;
    private static int cachedId = -1;

    /** Un widget que se puede añadir (para la lista de Ajustes). */
    public static class Provider {
        public ComponentName cn;
        public String app;
        public String pkg;
        public int minW, minH;      // dp
        public Drawable icon;
    }

    private static AppWidgetHost host(Context c) {
        if (host == null) host = new AppWidgetHost(c.getApplicationContext(), HOST_ID);
        return host;
    }

    static void start(Activity a) {
        try { host(a).startListening(); } catch (Throwable ignored) { }
    }

    static void stop() {
        try { if (host != null) host.stopListening(); } catch (Throwable ignored) { }
    }

    static int savedId(Context c) {
        return c.getSharedPreferences("launcher", 0).getInt(PREF_ID, -1);
    }

    static AppWidgetProviderInfo info(Context c, int id) {
        try { return AppWidgetManager.getInstance(c).getAppWidgetInfo(id); } catch (Throwable e) { return null; }
    }

    /** Vista del widget guardado, ya medida para el hueco de la tarjeta; null si no hay o ya no existe. */
    static View build(Activity a, float wPx, float hPx) {
        int id = savedId(a);
        if (id < 0) { drop(); return null; }
        AppWidgetProviderInfo i = info(a, id);
        if (i == null) {                                           // la app del widget se desinstaló
            delete(a, id);
            a.getSharedPreferences("launcher", 0).edit().remove(PREF_ID).apply();
            drop();
            return null;
        }
        try {
            AppWidgetHostView v;
            if (cached != null && cachedId == id) {
                v = cached;
            } else {
                v = host(a).createView(a, id, i);
                cached = v;
                cachedId = id;
            }
            ViewGroup p = v.getParent() instanceof ViewGroup ? (ViewGroup) v.getParent() : null;
            if (p != null) p.removeView(v);
            float d = a.getResources().getDisplayMetrics().density;
            int w = Math.max(1, Math.round(wPx / d)), h = Math.max(1, Math.round(hPx / d));
            v.updateAppWidgetSize(null, w, h, w, h);
            return v;
        } catch (Throwable e) {
            Guard.log("Widget: " + e);
            return null;
        }
    }

    private static void drop() { cached = null; cachedId = -1; }

    static int newId(Activity a) {
        try { return host(a).allocateAppWidgetId(); } catch (Throwable e) { return -1; }
    }

    static boolean bind(Context c, int id, ComponentName cn) {
        try { return AppWidgetManager.getInstance(c).bindAppWidgetIdIfAllowed(id, cn); } catch (Throwable e) { return false; }
    }

    /** Cuadro del sistema que concede a KuwaitStyle el permiso de mostrar ese widget. */
    static Intent bindRequest(int id, ComponentName cn) {
        Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, cn);
        return i;
    }

    static void saveId(Context c, int id) {
        c.getSharedPreferences("launcher", 0).edit().putInt(PREF_ID, id).apply();
    }

    static void delete(Context c, int id) {
        if (id < 0) return;
        try { host(c).deleteAppWidgetId(id); } catch (Throwable ignored) { }
    }

    static void remove(Context c) {
        delete(c, savedId(c));
        c.getSharedPreferences("launcher", 0).edit().remove(PREF_ID).apply();
        drop();
    }

    /** Nombre del widget guardado («Reloj · StradaOS»), o null. */
    static String describe(Context c) {
        int id = savedId(c);
        if (id < 0) return null;
        AppWidgetProviderInfo i = info(c, id);
        if (i == null) return null;
        try {
            String l = i.loadLabel(c.getPackageManager());
            if (l != null) return l;
        } catch (Throwable ignored) { }
        return i.provider != null ? i.provider.getPackageName() : "Widget";
    }

    /** Widgets instalados, con app, paquete, tamaño mínimo e ícono (para la lista de Ajustes). */
    static List<Provider> providers(Context c) {
        List<Provider> out = new ArrayList<Provider>();
        PackageManager pm = c.getPackageManager();
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                for (AppWidgetProviderInfo i : AppWidgetManager.getInstance(c).getInstalledProviders()) {
                    if (i == null || i.provider == null) continue;
                    out.add(make(c, pm, i.provider, i));
                }
            } catch (Throwable ignored) { }
        } else {
            try {
                Intent q = new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                for (ResolveInfo ri : pm.queryBroadcastReceivers(q, 0)) {
                    ActivityInfo ai = ri.activityInfo;
                    if (ai == null || ai.applicationInfo == null) continue;
                    if (ai.metaData == null || !ai.metaData.containsKey("android.appwidget.provider")) continue;
                    Provider p = new Provider();
                    p.cn = new ComponentName(ai.packageName, ai.name);
                    p.pkg = ai.packageName;
                    p.app = String.valueOf(pm.getApplicationLabel(ai.applicationInfo));
                    p.minW = p.minH = 0;
                    try { p.icon = pm.getApplicationIcon(ai.packageName); } catch (Throwable ignored) { }
                    out.add(p);
                }
            } catch (Throwable ignored) { }
        }
        Collections.sort(out, new Comparator<Provider>() {
            public int compare(Provider a, Provider b) { return a.app.compareToIgnoreCase(b.app); }
        });
        return out;
    }

    private static Provider make(Context c, PackageManager pm, ComponentName cn, AppWidgetProviderInfo i) {
        Provider p = new Provider();
        p.cn = cn;
        p.pkg = cn.getPackageName();
        String l = i.loadLabel(pm);
        p.app = l != null ? l : cn.getPackageName();
        p.minW = i.minWidth;
        p.minH = i.minHeight;
        try { p.icon = pm.getApplicationIcon(cn.getPackageName()); } catch (Throwable ignored) { }
        return p;
    }
}
