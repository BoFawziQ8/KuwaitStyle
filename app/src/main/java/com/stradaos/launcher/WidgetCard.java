package com.stradaos.launcher;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * KuwaitStyle: widgets de Android en el hueco del mapa del inicio (Ajustes → Mapa y clima → Tarjeta del centro).
 * Se pueden elegir varios: la tarjeta pasa de uno a otro deslizando. Android solo deja mostrarlos a la pantalla de
 * inicio: si KuwaitStyle no es el inicio, el widget no se puede añadir y la tarjeta lo explica.
 */
public class WidgetCard {

    private static final int HOST_ID = 0x5A17;      // fijo: los widgets elegidos siguen valiendo al reiniciar
    static final String PREF_ID = "widget_id";      // versión anterior: un solo widget
    static final String PREF_IDS = "widget_ids";    // lista separada por comas
    static final String PREF_PLACE = "widget_place_"; // + id: tarjeta donde se muestra (center, split, side, car)

    private static AppWidgetHost host;
    /** Las vistas ya creadas se reutilizan por id: crear otra en cada dibujado del inicio las iría acumulando. */
    private static final Map<Integer, AppWidgetHostView> cache = new HashMap<Integer, AppWidgetHostView>();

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

    /** Ids guardados; migra el antiguo widget único la primera vez. */
    static int[] ids(Context c) {
        SharedPreferences p = c.getSharedPreferences("launcher", 0);
        String raw = p.getString(PREF_IDS, "");
        List<Integer> out = new ArrayList<Integer>();
        if (raw.length() > 0) {
            for (String part : raw.split(",")) {
                try {
                    int id = Integer.parseInt(part.trim());
                    if (id >= 0 && !out.contains(id)) out.add(id);
                } catch (Throwable ignored) { }
            }
        } else {
            int legacy = p.getInt(PREF_ID, -1);
            if (legacy >= 0) {
                out.add(legacy);
                writeIds(c, out);
                p.edit().remove(PREF_ID).apply();
            }
        }
        int[] a = new int[out.size()];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        return a;
    }

    static int count(Context c) { return ids(c).length; }

    static int savedId(Context c) {
        int[] a = ids(c);
        return a.length > 0 ? a[0] : -1;
    }

    private static void writeIds(Context c, List<Integer> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(list.get(i));
        }
        c.getSharedPreferences("launcher", 0).edit().putString(PREF_IDS, sb.toString()).apply();
    }

    /** Tarjeta donde se muestra el widget: center (tarjeta del centro), split (ventana extra), side (derecha), car. */
    static String place(Context c, int id) {
        String p = c.getSharedPreferences("launcher", 0).getString(PREF_PLACE + id, "center");
        return p == null || p.length() == 0 ? "center" : p;
    }

    static void setPlace(Context c, int id, String place) {
        c.getSharedPreferences("launcher", 0).edit().putString(PREF_PLACE + id, place == null ? "center" : place).apply();
    }

    static int[] idsInPlace(Context c, String place) {
        String want = place == null ? "center" : place;
        List<Integer> out = new ArrayList<Integer>();
        for (int id : ids(c)) if (want.equals(place(c, id))) out.add(id);
        int[] a = new int[out.size()];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        return a;
    }

    static int countInPlace(Context c, String place) { return idsInPlace(c, place).length; }

    static AppWidgetProviderInfo info(Context c, int id) {
        try { return AppWidgetManager.getInstance(c).getAppWidgetInfo(id); } catch (Throwable e) { return null; }
    }

    /** Vista del primer widget guardado (compatibilidad); null si no hay o ya no existe. */
    static View build(Activity a, float wPx, float hPx) {
        int id = savedId(a);
        return id < 0 ? null : build(a, id, wPx, hPx);
    }

    /** Vista del widget indicado, ya medida para el hueco de la tarjeta; null si ya no existe. */
    static View build(Activity a, int id, float wPx, float hPx) {
        if (id < 0) return null;
        AppWidgetProviderInfo i = info(a, id);
        if (i == null) {                                           // la app del widget se desinstaló
            delete(a, id);
            removeId(a, id);
            return null;
        }
        try {
            AppWidgetHostView v = cache.get(id);
            if (v == null) {
                v = host(a).createView(a, id, i);
                if (v == null) return null;
                cache.put(id, v);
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

    /** Añade un widget a la lista (sin duplicados). */
    static void saveId(Context c, int id) {
        if (id < 0) return;
        List<Integer> list = new ArrayList<Integer>();
        for (int v : ids(c)) list.add(v);
        if (!list.contains(id)) list.add(id);
        writeIds(c, list);
    }

    static void delete(Context c, int id) {
        if (id < 0) return;
        try { host(c).deleteAppWidgetId(id); } catch (Throwable ignored) { }
    }

    /** Libera un widget que no está en la lista (celdas del inicio desde cero). */
    static void drop(Context c, int id) {
        if (id < 0) return;
        AppWidgetHostView v = cache.remove(id);
        if (v != null) {
            ViewGroup p = v.getParent() instanceof ViewGroup ? (ViewGroup) v.getParent() : null;
            if (p != null) p.removeView(v);
        }
        delete(c, id);
        c.getSharedPreferences("launcher", 0).edit().remove(PREF_PLACE + id).apply();
    }

    /** Quita un widget de la lista y lo libera. */
    static void removeId(Context c, int id) {        List<Integer> list = new ArrayList<Integer>();
        for (int v : ids(c)) if (v != id) list.add(v);
        writeIds(c, list);
        c.getSharedPreferences("launcher", 0).edit().remove(PREF_PLACE + id).apply();
        AppWidgetHostView v = cache.remove(id);
        if (v != null) {
            ViewGroup p = v.getParent() instanceof ViewGroup ? (ViewGroup) v.getParent() : null;
            if (p != null) p.removeView(v);
        }
        delete(c, id);
    }

    /** Quita todos los widgets del centro. */
    static void remove(Context c) {
        SharedPreferences.Editor e = c.getSharedPreferences("launcher", 0).edit();
        for (int id : ids(c)) {
            delete(c, id);
            cache.remove(id);
            e.remove(PREF_PLACE + id);
        }
        for (String k : new ArrayList<String>(c.getSharedPreferences("launcher", 0).getAll().keySet())) {
            if (k.startsWith(PREF_PLACE)) e.remove(k);
        }
        e.remove(PREF_ID).remove(PREF_IDS).apply();
        cache.clear();
    }

    /** Nombre del primer widget guardado («Reloj · StradaOS»), o null. */
    static String describe(Context c) {
        int id = savedId(c);
        return id < 0 ? null : describe(c, id);
    }

    static String describe(Context c, int id) {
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
