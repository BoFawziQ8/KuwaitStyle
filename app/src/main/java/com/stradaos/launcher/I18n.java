package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * KuwaitStyle languages (English base, Arabic, Portuguese, Italian, German, Malay, Turkish, French, Chinese,
 * Hungarian, Polish, Russian; Spanish only as an explicit choice). Text is written in English in the code and
 * translated when shown (tv(), toast(), TB windows, etc.) looking it up in assets/i18n/LANG.txt.
 *
 * File format: one text per line, «English<TAB>translation». «\n» is a line break.
 * A text with {} is a pattern: «Saved: {}<TAB>Guardado: {}». The part in {} is translated too if it is in the
 * table. In the translation, {1}, {2}… reorder the parts. If a text is not in the table it stays as written.
 */
public class I18n {
    static final String[] CODES = {"en", "ar", "pt", "it", "de", "ms", "tr", "fr", "zh", "hu", "pl", "ru", "es"};
    static final String[] NAMES = {"English", "العربية", "Português", "Italiano", "Deutsch", "Melayu", "Türkçe", "Français", "中文", "Magyar", "Polski", "Русский", "Español"};

    static String lang = "en";
    static Locale loc = Locale.US;
    /** Locale de los números: en árabe se usan dígitos latinos (0-9), no ٠-٩. */
    static Locale num = loc;
    private static final HashMap<String, String> map = new HashMap<String, String>();
    private static final List<Pat> pats = new ArrayList<Pat>();
    private static final HashMap<String, String> cache = new HashMap<String, String>();
    /** KuwaitStyle 1.0.9: traducción al árabe aparte, para el idioma propio del cuadro de oraciones. */
    private static Context appCtx;
    private static HashMap<String, String> mapAr;
    /** Solo en StradaOS Prueba: anota en el logcat (StradaI18n) cada texto que quedó sin traducir. */
    private static boolean audit;
    private static final java.util.HashSet<String> missed = new java.util.HashSet<String>();
    private static final java.util.regex.Pattern WORD = java.util.regex.Pattern.compile("[a-záéíóúñ]{3,}");

    private static class Pat {
        Pattern re;
        String out;
        int lit;   // letras fijas: se prueban primero los patrones más específicos
    }

    /**
     * Saved language («auto», «en», …, «ru», «es»). English by default. Old installs that had Spanish from the
     * original project move to English; Spanish is used only when the user picks it (lang_es_ok).
     */
    static String pref(SharedPreferences p) {
        String v = p.getString("lang", null);
        if (v == null) {
            v = p.getBoolean("setup_done", false) ? "en" : "auto";
            p.edit().putString("lang", v).apply();
        } else if ("es".equals(v) && !p.getBoolean("lang_es_ok", false)) {
            v = "en";
            p.edit().putString("lang", v).apply();
        } else if (!"auto".equals(v) && !isCode(v)) {
            v = "en";
            p.edit().putString("lang", v).apply();
        }
        return v;
    }

    private static boolean isCode(String v) {
        for (String c : CODES) if (c.equals(v)) return true;
        return false;
    }

    /** System language if it is one of the available ones; Spanish only when the user picks it; else English. */
    static String system() {
        String l = Locale.getDefault().getLanguage();
        if ("es".equals(l)) return "en";
        for (String c : CODES) if (c.equals(l)) return l;
        return "en";
    }

    static void init(Context c, SharedPreferences p) {
        String v = pref(p);
        set(c, "auto".equals(v) ? system() : v);
    }

    static synchronized void set(Context c, String code) {
        if (code == null) code = "en";
        if (c != null) appCtx = c;
        lang = code;
        audit = c != null && c.getPackageName().endsWith(".debug");
        missed.clear();
        loc = "en".equals(code) ? Locale.US : "pt".equals(code) ? new Locale("pt", "BR")
            : "it".equals(code) ? Locale.ITALY : "de".equals(code) ? Locale.GERMANY
            : "ms".equals(code) ? new Locale("ms", "MY") : "ar".equals(code) ? new Locale("ar")
            : "tr".equals(code) ? new Locale("tr", "TR") : "fr".equals(code) ? Locale.FRANCE
            : "zh".equals(code) ? Locale.SIMPLIFIED_CHINESE : "hu".equals(code) ? new Locale("hu", "HU")
            : "pl".equals(code) ? new Locale("pl", "PL") : "ru".equals(code) ? new Locale("ru", "RU")
            : "es".equals(code) ? new Locale("es", "ES")
            : Locale.US;
        num = "ar".equals(code) ? Locale.US : loc;
        map.clear();
        pats.clear();
        cache.clear();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("i18n/" + code + ".txt"), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.length() == 0 || line.startsWith("#")) continue;
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                String k = line.substring(0, tab).replace("\\n", "\n");
                String t = line.substring(tab + 1).replace("\\n", "\n");
                if (k.contains("{}")) addPattern(k, t);
                else map.put(k, t);
            }
            r.close();
        } catch (Throwable e) {
            Guard.log("No se pudo cargar el idioma " + code + ": " + e);
        }
        java.util.Collections.sort(pats, new java.util.Comparator<Pat>() {
            public int compare(Pat a, Pat b) { return b.lit - a.lit; }
        });
    }

    private static void addPattern(String k, String t) {
        StringBuilder re = new StringBuilder("^");
        String[] parts = k.split("\\{\\}", -1);
        int lit = 0;
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) re.append("(.+?)");
            re.append(Pattern.quote(parts[i]));
            lit += parts[i].length();
        }
        re.append("$");
        Pat p = new Pat();
        p.re = Pattern.compile(re.toString(), Pattern.DOTALL);
        p.out = t;
        p.lit = lit;
        pats.add(p);
    }

    static String t(CharSequence cs) {
        if (cs == null) return null;
        String key = cs.toString();
        if (key.length() == 0) return key;
        String out = tr(key, 0);
        return credit(key) ? out : brand(out);
    }

    /** Credits to the original project: there «StradaOS» stays as it is. */
    private static boolean credit(String s) {
        return s.contains("Based on StradaOS") || s.startsWith("Original project by lordnordic-debug")
                || s.startsWith("KuwaitStyle is a fork of StradaOS") || s.startsWith("StradaOS (original project");
    }

    /** KuwaitStyle: el texto heredado dice «StradaOS»; se muestra la marca del fork (StradaOS Link no). */
    private static String brand(String s) {
        if (s.indexOf("StradaOS") < 0) return s;
        s = s.replace("StradaOS Link", "\u0000LINK\u0000");
        s = s.replace("StradaOS", "KuwaitStyle");
        return s.replace("\u0000LINK\u0000", "StradaOS Link");
    }

    /** Is there a translation for this text in the current language? */
    static synchronized boolean has(String s) {
        if (s == null) return false;
        return map.containsKey(s) || !tr(s, 0).equals(s);      // exact entry or pattern («… {}.»)
    }

    /** Multi-line text (diagnostics): each line is translated on its own. */
    static String lines(String s) {
        if (s == null) return s;
        String[] ls = s.split("\n", -1);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ls.length; i++) {
            if (i > 0) b.append('\n');
            String l = ls[i];
            // eventos con la hora adelante («12:03:11 el celular empezó a sonar»): la hora queda y se traduce el resto
            boolean timed = l.length() > 9 && l.charAt(2) == ':' && l.charAt(5) == ':' && l.charAt(8) == ' ' && Character.isDigit(l.charAt(0));
            b.append(l.length() == 0 ? "" : timed ? l.substring(0, 9) + t(l.substring(9)) : t(l));
        }
        return b.toString();
    }

    /** Texto con %s, %d… (formato de Java) traducido y luego completado. */
    static String f(String es, Object... args) {
        return String.format(num, t(es), args);
    }

    /** Traducción al árabe de un texto inglés, aunque la app esté en otro idioma (idioma del cuadro de oraciones). */
    static synchronized String ar(String s) {
        if (s == null) return null;
        if (mapAr == null) {
            mapAr = new HashMap<String, String>();
            try {
                BufferedReader r = new BufferedReader(new InputStreamReader(
                        appCtx.getAssets().open("i18n/ar.txt"), "UTF-8"));
                String line;
                while ((line = r.readLine()) != null) {
                    int tab = line.indexOf('\t');
                    if (tab <= 0 || line.startsWith("#")) continue;
                    mapAr.put(line.substring(0, tab), line.substring(tab + 1));
                }
                r.close();
            } catch (Throwable e) {
                Guard.log("I18n árabe: " + e);
            }
        }
        String out = mapAr.get(s);
        return out == null ? brand(s) : out;
    }

    private static synchronized String tr(String s, int depth) {
        String hit = map.get(s);
        if (hit != null) return hit;
        if (depth > 3 || s.length() > 600) return s;
        String c = cache.get(s);
        if (c != null) return c;
        String out = s;
        // espacios alrededor (p. ej. «  Cerrar ✕»): se traducen sin ellos
        String trim = s.trim();
        if (trim.length() != s.length() && trim.length() > 0) {
            String in = tr(trim, depth + 1);
            if (!in.equals(trim)) out = s.replace(trim, in);
        }
        if (out == s) {
            for (Pat p : pats) {
                Matcher m = p.re.matcher(s);
                if (!m.matches()) continue;
                String r = p.out;
                int seq = 0;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < r.length(); i++) {
                    char ch = r.charAt(i);
                    if (ch == '{' && i + 1 < r.length()) {
                        int close = r.indexOf('}', i);
                        if (close > i) {
                            String inner = r.substring(i + 1, close);
                            int g = -1;
                            if (inner.length() == 0) g = ++seq;
                            else try { g = Integer.parseInt(inner); } catch (NumberFormatException ignored) { }
                            if (g >= 1 && g <= m.groupCount()) {
                                sb.append(tr(m.group(g), depth + 1));
                                i = close;
                                continue;
                            }
                        }
                    }
                    sb.append(ch);
                }
                out = sb.toString();
                break;
            }
        }
        if (audit && out.equals(s) && missed.size() < 3000 && WORD.matcher(s).find() && missed.add(s))
            android.util.Log.w("StradaI18n", lang + "\t" + s.replace("\n", "\\n"));
        if (cache.size() > 3000) cache.clear();
        cache.put(s, out);
        return out;
    }

    /** Números enteros con el locale de los números (dígitos latinos en árabe). */
    static String integer(long v) {
        return java.text.NumberFormat.getIntegerInstance(num).format(v);
    }

    /** Fecha/hora con nombres del idioma pero dígitos latinos (en árabe, Android usaría ٠-٩). */
    static java.text.DateFormat latin(java.text.DateFormat df) {
        if (num != loc) {
            java.text.NumberFormat nf = java.text.NumberFormat.getIntegerInstance(num);
            nf.setGroupingUsed(false);
            df.setNumberFormat(nf);
        }
        return df;
    }

    static java.text.SimpleDateFormat sdf(String pattern) {
        return (java.text.SimpleDateFormat) latin(new java.text.SimpleDateFormat(pattern, loc));
    }

    /** Patrón de la fecha de la pantalla de inicio. */
    static String datePattern() {
        if ("en".equals(lang)) return "EEEE, MMMM d";
        if ("it".equals(lang) || "fr".equals(lang)) return "EEEE d MMMM";
        if ("de".equals(lang)) return "EEEE, d. MMMM";
        if ("ms".equals(lang) || "tr".equals(lang)) return "EEEE, d MMMM";
        if ("ar".equals(lang)) return "EEEE، d MMMM";
        if ("zh".equals(lang)) return "EEEE, M月d日";
        if ("hu".equals(lang)) return "MMMM d., EEEE";
        if ("es".equals(lang)) return "EEEE, d 'de' MMMM";
        return "EEEE, d MMMM";
    }
}
