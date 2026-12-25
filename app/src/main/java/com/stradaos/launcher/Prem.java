package com.stradaos.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;

/**
 * Temas premium (2.24): el tema en uso y sus colores. Main pide aquí los colores y el fondo, así Aurora y Cobalto
 * comparten la barra de arriba, «Solo mapa», las transiciones y la barra de apps.
 */
final class Prem {
    private Prem() { }

    static final String[] IDS = {Aurora.ID, Cobalto.ID, Faro.ID, Carbono.ID, Cards.ID, Cockpit.ID, Mirage.ID, Otis.ID, Otis.ID1, Otis.ID2, Otis.IDW, Nights.ID, Punisher.ID};
    static String style = Aurora.ID;

    static boolean known(String id) { return Aurora.ID.equals(id) || Cobalto.ID.equals(id) || Faro.ID.equals(id) || Carbono.ID.equals(id) || Cards.ID.equals(id) || Cockpit.ID.equals(id) || Mirage.ID.equals(id) || Nights.ID.equals(id) || Punisher.ID.equals(id) || Otis.owns(id); }

    /** KuwaitStyle: todos los temas incluidos, sin pagos ni códigos. */
    static boolean free(String id) { return known(id); }
    /** Cuántos temas se desbloquean con donación. Con dos o más, la app ofrece sola el paquete de 8 USD por dos temas. */
    static int paidCount() { return 0; }
    /** Solo para las pruebas en el emulador (gancho «paquete:1»): ver el paquete antes de que exista el segundo tema. */
    static boolean forceBundle;
    static boolean bundle() { return false; }
    static boolean cob() { return Cobalto.ID.equals(style); }
    static boolean faro() { return Faro.ID.equals(style); }
    static boolean carb() { return Carbono.ID.equals(style); }
    static boolean cards() { return Cards.ID.equals(style); }
    static boolean cockpit() { return Cockpit.ID.equals(style); }
    /** Mirage Glass (2.46): vidrio sobre un fondo elegido; no es de la familia Faro (arma todo con sus propias piezas). */
    static boolean mirage() { return Mirage.ID.equals(style); }
    /** OTIS Style: azul noche con dorado, velocímetro neón y tarjetas con marco dorado. */
    static boolean otis() { return Otis.ID.equals(style); }
    /** OTIS Style 1: fibra de carbono, tacómetro a la izquierda, mapa, oraciones y música oscura. */
    static boolean otis1() { return Otis.ID1.equals(style); }
    /** OTIS Style 2: variante con el coche bajo el tacómetro y la tarjeta de la iqama ámbar. */
    static boolean otis2() { return Otis.ID2.equals(style); }
    /** Los temas OTIS (y Kuwait Sky, que usa su mismo armado) comparten la barra de apps al costado y las piezas propias de Otis. */
    static boolean otFam() { return otis() || otis1() || otis2() || sky(); }
    /** Kuwait Sky: el tema vivo del clima, con el cielo animado detrás y la paleta tomada del tiempo de met.gov.kw. */
    static boolean sky() { return Otis.IDW.equals(style); }
    /** OTIS Nights: mapa nocturno a pantalla completa con tarjetas de vidrio azul noche y toques dorados. */
    static boolean nights() { return Nights.ID.equals(style); }
    /** Punisher (بنشر): mapa nocturno azul marino a pantalla completa, tarjetas de vidrio con bordes dorados y velocímetro dorado. */
    static boolean pun() { return Punisher.ID.equals(style); }
    /** Faro, Carbono, Premium Cards, Sport Cockpit, OTIS Style, OTIS Nights y Punisher comparten el mapa limpio y las piezas de las tarjetas. */
    static boolean faroFam() { return faro() || carb() || cards() || cockpit() || otFam() || nights() || pun(); }
    /** Solo Aurora tiene «Solo mapa» (Cobalto y Faro son fijos). */
    static boolean mapOnlyOk() { return Aurora.ID.equals(style); }

    static String name(String id) { return Punisher.ID.equals(id) ? "Punisher" : Nights.ID.equals(id) ? "OTIS Nights" : Cobalto.ID.equals(id) ? "Cobalt" : Faro.ID.equals(id) ? "Faro" : Carbono.ID.equals(id) ? "Carbono" : Cards.ID.equals(id) ? "Premium Cards" : Cockpit.ID.equals(id) ? "Sport Cockpit" : Mirage.ID.equals(id) ? "Mirage Glass" : Otis.IDW.equals(id) ? "Kuwait Sky" : Otis.ID.equals(id) ? "OTIS Style" : Otis.ID1.equals(id) ? "OTIS Style 1" : Otis.ID2.equals(id) ? "OTIS Style 2" : "Aurora"; }
    static String desc(String id) {
        if (Punisher.ID.equals(id))
            return "A luxury night dashboard on a full-screen deep navy map: a gold-ringed speedometer with the speed limit and the car with green leaves at the bottom left, the route card beside it, a glass prayer card with the mosque, the six prayers and the next prayer highlighted in gold, the clock and weather card with its four readings, and the player with a gold waveform and volume slider. A search pill, a compass and zoom rail, a Kuwait emblem and a labelled app dock complete it. Light mode turns it pearl white with gold borders.";
        if (Nights.ID.equals(id))
            return "A night drive: a full-screen navy city map with soft vignette edges, glass cards with gold touches. On the left, a round speedometer with a glowing teal-to-gold ring, needle, gear and Kuwait shield, and below it the filter and oil status with its ring. On the right, the prayer times card with the golden crescent, the mosque, the next prayer and the ring countdown beside the six prayers, and the player with the waveform, controls and a volume slider. A search pill and the weather card float over the map, the speed-limit sign sits by the player, and the apps ride in a bottom pill.";
        if (Otis.IDW.equals(id))
            return "A living theme that follows the weather from Kuwait Met: the sky, the sun or moon, the clouds, the rain, the dust, the wind and the humidity move and change with the real weather and with day and night. The frames, icons and lights take the color of the sky, and the glass cards let the atmosphere show through.";
        if (Otis.ID1.equals(id))
            return "Sport-luxury carbon theme: red glow line and glass tab with the date and time on top, a slim app rail on the side, a 0–8 tachometer with red and cyan arcs on the left, the night map with its search pill, compass and zoom, the prayer card with the golden mosque icon, the next prayer and the iqama countdown, and the player with the cover flanked by cyan and red waveforms, three controls and the oil strip below.";
        if (Otis.ID2.equals(id))
            return "Sport carbon theme with the clock and weather at the top left: a slim app rail on the side, the 0–8 tachometer with cyan and red arcs and the vehicle pill under it, the night map with the search pill, compass and zoom, the prayer card with the highlighted next prayer and the amber iqama box, and the player with the cover, a centered two-tone waveform, the progress row and the big round pause button.";
        if (Otis.ID.equals(id))
            return "Deep night blue with gold trim: a golden line and a glass tab with the clock, date and weather on top. On the side, a slim app rail; the map framed in gold with the destination search and the compass; the prayer card with the golden mosque, the next prayer, the iqama countdown and the five prayers with their icons; the player with cover art, a glowing waveform, the title, the progress and its controls; the neon speedometer; and the oil box with its bar. Light mode turns everything pearl white with gold borders.";
        if (Mirage.ID.equals(id))
            return "Glass cards over the wallpaper you choose (9 included or your own image). The live map sits on one side in a glass window. The time, the weather, the speedometer in its three styles and the player with the album art behind the glass. Long-press an empty spot of the wallpaper to change it.";
        if (Cockpit.ID.equals(id))
            return "A pill-shaped dashboard with your accent color: the sporty speedometer and the map in circles with the logo in the middle, plus the time, weather and date on its tab. Swipe the pill to enlarge the map or watch a video. Below, the player with round cover art and your upcoming maintenance (swap their sides). The app bar goes on one side or at the bottom.";
        if (Cards.ID.equals(id))
            return "Clean cards in three columns with your accent color: a tall player with big cover art (it slides away to one side and the map grows), the map with your city, a large clock, the weather for the coming days and your next maintenance with three app shortcuts. The app bar goes at the bottom or on one side.";
        if (Carbono.ID.equals(id))
            return "Clean cards on a textured carbon background with a soft light from below (or pearl gray in light mode). Your vehicle up large with the speedometer and the two nearest services, the map with the player and weather floating on top, and a pill-shaped app bar.";
        if (Faro.ID.equals(id))
            return "Charcoal background (pearl in light mode) with a diagonal beam of light. On the left, the speedometer and a top-down car that turns its headlights on at night; in the center, the map blended into the background; on the right, the hourly weather and your upcoming maintenance, with the player and the app bar below.";
        return Cobalto.ID.equals(id)
            ? "Night blue in three columns: the map fades into the player with a round cover, and your vehicle shows the speedometer on top, its photo in the middle and maintenance below. The temperature sits above the map."
            : "Background with a soft, grainy color arc, translucent cards, a big clock with audio, vehicle and weather on top, a full-width map and a pill-shaped bar. The «Map only» button enlarges the map.";
    }

    static int base(boolean l) { return pun() ? Punisher.base(l) : nights() ? Nights.base(l) : otFam() ? Otis.base(l) : mirage() ? Mirage.base(l) : faroFam() ? Faro.base(l) : cob() ? Cobalto.base(l) : Aurora.base(l); }
    static int glass(boolean l) { return pun() ? Punisher.glass(l) : nights() ? Nights.glass(l) : otFam() ? Otis.glass(l) : faroFam() ? Faro.glass(l) : cob() ? Cobalto.glassTop(l) : Aurora.glass(l); }
    static int glassEdge(boolean l) { return pun() ? Punisher.glassEdge(l) : nights() ? Nights.glassEdge(l) : otFam() ? Otis.glassEdge(l) : faroFam() ? Faro.glassEdge(l) : cob() ? Cobalto.glassEdge(l) : Aurora.glassEdge(l); }
    static int pill(boolean l) { return pun() ? Punisher.pill(l) : nights() ? Nights.pill(l) : otFam() ? Otis.pill(l) : faroFam() ? Faro.pill(l) : cob() ? Cobalto.pill(l) : Aurora.pill(l); }
    static int pillEdge(boolean l) { return pun() ? Punisher.pillEdge(l) : nights() ? Nights.pillEdge(l) : otFam() ? Otis.pillEdge(l) : faroFam() ? Faro.pillEdge(l) : cob() ? Cobalto.pillEdge(l) : Aurora.pillEdge(l); }
    static int pillIcon(boolean l) { return pun() ? Punisher.pillIcon(l) : nights() ? Nights.pillIcon(l) : otFam() ? Otis.pillIcon(l) : faroFam() ? Faro.pillIcon(l) : cob() ? Cobalto.pillIcon(l) : Aurora.pillIcon(l); }
    static int soft(boolean l) { return pun() ? Punisher.softCol(l) : nights() ? Nights.softCol(l) : otFam() ? Otis.softCol(l) : faroFam() ? Faro.soft(l) : cob() ? Cobalto.soft(l) : Aurora.soft(l); }
    static float mapAlpha(boolean l) { return pun() ? Punisher.mapAlpha(l) : nights() ? Nights.mapAlpha(l) : otFam() ? Otis.mapAlpha(l) : faroFam() ? Faro.mapAlpha(l) : cob() ? Cobalto.mapAlpha(l) : Aurora.mapAlpha(l); }

    private static Bitmap cache;
    private static String cacheKey;

    /** Fondo del tema en uso a media resolución, con grano; se guarda hasta que cambie el tamaño, el modo o el tema. */
    static Bitmap background(int w, int h, boolean light, int accent) {
        if (mirage() && Mirage.app != null) {
            // Mirage Glass: el fondo elegido casi a resolución completa (es lo que más se ve) y su copia desenfocada
            String mk = style + ":" + w + "x" + h + ":" + light + ":" + Mirage.key();
            if (cache != null && !cache.isRecycled() && mk.equals(cacheKey) && Mirage.blur != null) return cache;
            Bitmap mb = Mirage.background(Math.max(64, w), Math.max(64, h), light);
            cache = mb;
            cacheKey = mk;
            return mb;
        }
        // en pantallas HD o mayores (p. ej. 12,3" 1920x720) el fondo se pinta a resolución nativa: sin estirarlo ni perder el grano
        boolean nativeRes = w * h >= 1280 * 720;
        int bw = Math.max(64, nativeRes ? w : w / 2), bh = Math.max(64, nativeRes ? h : h / 2);
        String key = style + ":" + bw + "x" + bh + ":" + light + ":" + accent + (sky() ? ":" + Sky.key() : "");
        if (cache != null && !cache.isRecycled() && key.equals(cacheKey)) return cache;
        Bitmap b;
        try {
            b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        } catch (Throwable e) {
            b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            b.eraseColor(base(light));
            return b;
        }
        Canvas c = new Canvas(b);
        if (pun()) Punisher.paint(c, bw, bh, light, accent);
        else if (nights()) Nights.paint(c, bw, bh, light, accent);
        else if (otFam()) Otis.paint(c, bw, bh, light, accent);
        else if (cockpit()) Cockpit.paint(c, bw, bh, light, accent);
        else if (cards()) Cards.paint(c, bw, bh, light, accent);
        else if (carb()) Carbono.paint(c, bw, bh, light, accent);
        else if (faro()) Faro.paint(c, bw, bh, light, accent);
        else if (cob()) Cobalto.paint(c, bw, bh, light, accent);
        else Aurora.paint(c, bw, bh, light, accent);
        if (otFam()) Aurora.grain(b, Otis.grain(light));
        else if (pun()) Aurora.grain(b, Punisher.grain(light));
        else if (nights()) Aurora.grain(b, Nights.grain(light));
        else if (cockpit()) Aurora.grain(b, Cockpit.grain(light));
        else if (cards()) Aurora.grain(b, Cards.grain(light));
        else if (carb()) Carbono.texture(b, light);
        else if (faro()) Aurora.grain(b, Faro.grain(light)); else Aurora.grain(b, light);
        cache = b;
        cacheKey = key;
        return b;
    }
}
