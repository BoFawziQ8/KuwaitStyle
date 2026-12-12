package com.stradaos.launcher;

/** Umm al-Qura por ICU (Android 7+). En una clase aparte: Dalvik antiguo no debe resolver android.icu. */
class HijriIcu {

    static int[] of(long utcMillis) {
        android.icu.util.Calendar c = android.icu.util.Calendar.getInstance(
            android.icu.util.TimeZone.getTimeZone("UTC"),
            new android.icu.util.ULocale("en_US@calendar=islamic-umalqura"));
        c.setTimeInMillis(utcMillis);
        return new int[]{c.get(android.icu.util.Calendar.YEAR),
            c.get(android.icu.util.Calendar.MONTH) + 1,
            c.get(android.icu.util.Calendar.DAY_OF_MONTH)};
    }
}
