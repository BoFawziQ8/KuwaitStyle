package com.stradaos.launcher;

/**
 * Fecha del calendario hijri. En Android 7+ usa Umm al-Qura (ICU); en pantallas antiguas, el algoritmo
 * kuwaití tabular, que puede ir un día por delante o por detrás del avistamiento oficial.
 */
class Hijri {

    static final String[] MONTHS_AR = {
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };
    static final String[] MONTHS_EN = {
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
        "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    };

    /** "2 Rajab 1448": el instante debe venir ya desplazado a la hora local deseada (UTC). */
    static String format(boolean ar, long utcMillis) {
        int[] h = of(utcMillis);
        return h[2] + " " + (ar ? MONTHS_AR[h[1] - 1] : MONTHS_EN[h[1] - 1]) + " " + h[0];
    }

    static int[] of(long utcMillis) {
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            try { return HijriIcu.of(utcMillis); } catch (Throwable ignored) { }
        }
        return tabular(utcMillis);
    }

    /** Algoritmo kuwaití (tabular): suficiente cuando el sistema no trae Umm al-Qura. */
    private static int[] tabular(long ms) {
        long jd = Math.floorDiv(ms, 86400000L) + 2440588L;
        long l = jd - 1948440 + 10632;
        long n = (l - 1) / 10631;
        l = l - 10631 * n + 354;
        long j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238);
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29;
        long month = 24 * l / 709;
        long day = l - (709 * month) / 24;
        long year = 30 * n + j - 30;
        return new int[]{(int) year, (int) month, (int) day};
    }
}
