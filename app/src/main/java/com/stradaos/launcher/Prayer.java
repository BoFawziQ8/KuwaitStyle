package com.stradaos.launcher;

import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Horarios de oración sin internet (KuwaitStyle). Fórmula NOAA (declinación del sol y ecuación del tiempo) y los
 * ángulos de cada método. Kuwait por defecto: Fajr 18°, Isha 17.5°, Asr estándar (sombra 1).
 */
public class Prayer {

    static final int FAJR = 0, SHURUQ = 1, DHUHR = 2, ASR = 3, MAGHRIB = 4, ISHA = 5;

    /** Nombres tal como se muestran (el I18n los traduce). */
    static final String[] NAMES = {"Fajr", "Shuruq", "Dhuhr", "Asr", "Maghrib", "Isha"};
    static final String[] LABELS = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};

    static final String[] METHODS = {"Kuwait", "Umm al-Qura", "Muslim World League", "ISNA (North America)", "Karachi", "Egypt"};
    // {fajrAngle, ishaAngle, ishaMinutesAfterMaghrib (0 = por ángulo)}
    private static final double[][] PARAMS = {
            {18.0, 17.5, 0},
            {18.5, 0, 90},
            {18.0, 17.0, 0},
            {15.0, 15.0, 0},
            {18.0, 18.0, 0},
            {19.5, 17.5, 0},
    };

    /** Minutos desde la medianoche local, en el orden NAMES. NaN si ese día no ocurre. */
    public static double[] times(double lat, double lon, int method, boolean hanafi, Date when) {
        return times(lat, lon, method, hanafi, when, TimeZone.getDefault().getOffset(when.getTime()) / 60000);
    }

    /** Igual, con la zona horaria indicada en minutos (por ejemplo 180 para Kuwait). */
    public static double[] times(double lat, double lon, int method, boolean hanafi, Date when, int tzMinutes) {
        double[] out = new double[6];
        int m = Math.max(0, Math.min(PARAMS.length - 1, method));
        double fajrA = PARAMS[m][0], ishaA = PARAMS[m][1];
        double ishaMin = PARAMS[m][2];

        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        cal.setTime(when);
        cal.add(Calendar.MINUTE, tzMinutes);
        int doy = cal.get(Calendar.DAY_OF_YEAR);
        int offset = tzMinutes;

        double[] sd = declinationAndEqTime(doy);
        double decl = sd[0], eq = sd[1];
        double noonUtc = 720.0 - 4.0 * lon - eq;          // minutos UTC del mediodía solar

        out[DHUHR] = noonUtc + offset + 1.0;
        out[SHURUQ] = noonUtc - hourAngle(decl, lat, 0.833) * 4.0 + offset;
        out[MAGHRIB] = noonUtc + hourAngle(decl, lat, 0.833) * 4.0 + offset;
        out[FAJR] = noonUtc - hourAngle(decl, lat, fajrA) * 4.0 + offset;
        if (ishaMin > 0) out[ISHA] = out[MAGHRIB] + ishaMin;
        else out[ISHA] = noonUtc + hourAngle(decl, lat, ishaA) * 4.0 + offset;

        // Asr: cuando la sombra mide «factor» veces el objeto más la sombra del mediodía
        double factor = hanafi ? 2.0 : 1.0;
        double alt = Math.toDegrees(Math.atan(1.0 / (factor + Math.tan(Math.toRadians(Math.abs(lat - decl))))));
        out[ASR] = noonUtc + hourAngle(decl, lat, -alt) * 4.0 + offset;

        for (int i = 0; i < out.length; i++) out[i] = norm1440(out[i]);
        return out;
    }

    /** Declinación (grados) y ecuación del tiempo (minutos) para el día del año. */
    private static double[] declinationAndEqTime(int doy) {
        double g = 2.0 * Math.PI / 365.0 * (doy - 1 + 0.5);
        double eq = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g)
                - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g)
                - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g)
                - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        return new double[]{Math.toDegrees(decl), eq};
    }

    /** Ángulo horario (grados) para que el sol esté «angle» grados bajo el horizonte. NaN si no ocurre. */
    private static double hourAngle(double declDeg, double lat, double angle) {
        double d = Math.toRadians(declDeg), p = Math.toRadians(lat), a = Math.toRadians(angle);
        double cosH = (Math.sin(-a) - Math.sin(p) * Math.sin(d)) / (Math.cos(p) * Math.cos(d));
        if (cosH > 1 || cosH < -1) return Double.NaN;
        return Math.toDegrees(Math.acos(cosH));
    }

    private static double norm1440(double min) {
        if (Double.isNaN(min)) return Double.NaN;
        min = min % 1440.0;
        return min < 0 ? min + 1440.0 : min;
    }

    /** «4:53» o «16:53», según el formato de hora del launcher. */
    static String hm(double minutes, boolean h24) {
        if (Double.isNaN(minutes)) return "—";
        int m = (int) Math.round(minutes);
        m = ((m % 1440) + 1440) % 1440;
        int hh = m / 60, mm = m % 60;
        if (h24) return String.format(Locale.US, "%02d:%02d", hh, mm);
        int h12 = hh % 12;
        if (h12 == 0) h12 = 12;
        return h12 + ":" + (mm < 10 ? "0" : "") + mm;
    }

    /** Índice de la próxima oración (Fajr..Isha) a partir de ahora, o -1. */
    static int next(double[] t, Date now) {
        return next(t, now, TimeZone.getDefault().getOffset(now.getTime()) / 60000);
    }

    /** Igual, contando la hora actual en la zona horaria indicada (minutos). */
    static int next(double[] t, Date now, int tzMinutes) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTime(now);
        double cur = c.get(Calendar.HOUR_OF_DAY) * 60.0 + c.get(Calendar.MINUTE) + c.get(Calendar.SECOND) / 60.0 + tzMinutes;
        cur = ((cur % 1440.0) + 1440.0) % 1440.0;
        for (int i = 0; i < t.length; i++) {
            if (i == SHURUQ) continue;               // la salida del sol no es una oración
            if (!Double.isNaN(t[i]) && t[i] > cur) return i;
        }
        return FAJR;                                  // mañana
    }
}
