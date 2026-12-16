package com.stradaos.launcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * KuwaitStyle: limpia lo que se dice al micrófono del mapa antes de buscar. Es Java puro (sin Android) para poder
 * probarlo aparte. Quita las frases de mandato («llévame a…», «take me to…»), normaliza el árabe (tashkeel,
 * tatweel, أ/إ/آ → ا, ى → ي, dígitos ٠-٩ → 0-9) y pasa los números dichos a cifras («شارع أربعة» → «شارع 4»,
 * «block twenty one» → «block 21»), en árabe y en inglés.
 */
final class VoiceText {
    private VoiceText() { }

    private static final String[] COMMANDS = {
        // inglés
        "please ", "take me to ", "navigate to ", "directions to ", "drive me to ", "drive to ", "go to ",
        "route to ", "head to ", "where is ", "where's ", "search for ", "look for ", "find ", "address ",
        // árabe (ya normalizado: sin hamza, ى → ي)
        "من فضلك ", "لو سمحت ", "خذني الي ", "خذني الي ", "ودني الي ", "ودني الي ", "اذهب الي ", "اذهب الي ",
        "روح الي ", "روح الي ", "الذهاب الي ", "الذهاب الي ", "ابحث عن ", "ابحث عن ", "بحث عن ", "بحث عن ",
        "ابي اروح ", "ابغي اروح ", "ابي اذهب ", "ابغي اذهب ", "عايز اروح ", "اريد الذهاب الي ", "اريد الذهاب الي ",
        "عنوان ", "العنوان "
    };

    private static final HashMap<String, Integer> EN_NUM = new HashMap<String, Integer>();
    private static final HashMap<String, Integer> AR_NUM = new HashMap<String, Integer>();

    static {
        String[] enUnits = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
                "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
        for (int i = 0; i < enUnits.length; i++) EN_NUM.put(enUnits[i], i);
        String[] enTens = {"twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
        for (int i = 0; i < enTens.length; i++) EN_NUM.put(enTens[i], (i + 2) * 10);
        EN_NUM.put("hundred", 100);

        // árabe estándar y formas habladas del Golfo (ya normalizadas: أ → ا, sin tashkeel)
        AR_NUM.put("صفر", 0);
        AR_NUM.put("واحد", 1); AR_NUM.put("واحدة", 1); AR_NUM.put("احد", 1); AR_NUM.put("احدة", 1);
        AR_NUM.put("اثنان", 2); AR_NUM.put("اثنين", 2); AR_NUM.put("اثنتان", 2); AR_NUM.put("اثنتين", 2);
        AR_NUM.put("ثلاثة", 3); AR_NUM.put("ثلاث", 3);
        AR_NUM.put("اربعة", 4); AR_NUM.put("اربع", 4);
        AR_NUM.put("خمسة", 5); AR_NUM.put("خمس", 5);
        AR_NUM.put("ستة", 6); AR_NUM.put("ست", 6);
        AR_NUM.put("سبعة", 7); AR_NUM.put("سبع", 7);
        AR_NUM.put("ثمانية", 8); AR_NUM.put("ثمان", 8); AR_NUM.put("ثماني", 8);
        AR_NUM.put("تسعة", 9); AR_NUM.put("تسع", 9);
        AR_NUM.put("عشرة", 10); AR_NUM.put("عشر", 10);
        AR_NUM.put("عشرون", 20); AR_NUM.put("عشرين", 20);
        AR_NUM.put("ثلاثون", 30); AR_NUM.put("ثلاثين", 30);
        AR_NUM.put("اربعون", 40); AR_NUM.put("اربعين", 40);
        AR_NUM.put("خمسون", 50); AR_NUM.put("خمسين", 50);
        AR_NUM.put("ستون", 60); AR_NUM.put("ستين", 60);
        AR_NUM.put("سبعون", 70); AR_NUM.put("سبعين", 70);
        AR_NUM.put("ثمانون", 80); AR_NUM.put("ثمانين", 80);
        AR_NUM.put("تسعون", 90); AR_NUM.put("تسعين", 90);
        AR_NUM.put("مئة", 100); AR_NUM.put("مائة", 100); AR_NUM.put("ميه", 100);
    }

    static boolean hasArabic(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x0600 && ch <= 0x06FF) return true;
        }
        return false;
    }

    /** Texto listo para buscar: normalizado, sin frases de mandato, con los números en cifras. */
    static String clean(String raw) {
        if (raw == null) return "";
        String s = normalize(raw);
        s = stripCommands(s);
        s = cleanPunct(s);
        s = numbers(s);
        return cleanPunct(s);
    }

    /** Letras y cifras uniformes: sin tashkeel ni tatweel, hamza sobre/bajo alef → alef, ى → ي, ٠-٩ → 0-9. */
    static String normalize(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if ((ch >= 0x064B && ch <= 0x0652) || ch == 0x0670 || ch == 0x0640) continue;     // tashkeel, tatweel
            if (ch == 0x0623 || ch == 0x0625 || ch == 0x0622 || ch == 0x0671) ch = 0x0627;      // أ إ آ ٱ → ا
            else if (ch == 0x0649) ch = 0x064A;                                                   // ى → ي
            else if (ch >= 0x0660 && ch <= 0x0669) ch = (char) ('0' + (ch - 0x0660));             // ٠-٩
            else if (ch >= 0x06F0 && ch <= 0x06F9) ch = (char) ('0' + (ch - 0x06F0));             // ۰-۹
            else if (Character.isWhitespace(ch) || ch == '\u00A0') ch = ' ';
            sb.append(ch);
        }
        return sb.toString().replaceAll(" +", " ").trim();
    }

    private static String stripCommands(String s) {
        boolean changed = true;
        while (changed && s.length() > 0) {
            changed = false;
            String low = s.toLowerCase(Locale.US);
            for (String cmd : COMMANDS) {
                if (!low.startsWith(cmd) || s.length() < cmd.length()) continue;
                s = s.substring(cmd.length()).trim();
                changed = true;
                break;
            }
        }
        return s;
    }

    private static String cleanPunct(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == ' ' || ch == ',' || ch == '.' || ch == '-') sb.append(ch);
            else sb.append(' ');   // también ، ؛ ؟ « » …
        }
        return sb.toString().replaceAll(" +", " ").trim().replaceAll("^[,.\\-]+|[,.\\-]+$", "").trim();
    }

    /** Palabras-número → cifras; respeta el orden árabe (unidad + عشرين) e inglés (twenty + one). */
    static String numbers(String s) {
        if (s == null || s.length() == 0) return "";
        String[] tok = s.split(" ", -1);
        List<String> out = new ArrayList<String>();
        int i = 0;
        while (i < tok.length) {
            String w = tok[i];
            boolean arabic = hasArabic(w);
            String key = arabic ? w : w.toLowerCase(Locale.US);
            String stripped = key;
            boolean withWaw = false;
            if (arabic && key.length() > 1 && key.charAt(0) == '\u0648') {
                String noW = key.substring(1);
                if (AR_NUM.containsKey(noW)) { stripped = noW; withWaw = true; }
            }
            Integer v = arabic ? AR_NUM.get(stripped) : EN_NUM.get(key);
            if (v == null) { out.add(w); i++; continue; }
            int val = v;
            boolean isTens = val >= 20 && val <= 90 && val % 10 == 0;
            if (isTens && out.size() > 0) {
                int prev = lastNumber(out, arabic);
                if (prev >= 1 && prev <= 9) {
                    out.set(out.size() - 1, String.valueOf(prev + val));
                    i++;
                    continue;
                }
            }
            if (arabic && (val == 10 || (val >= 20 && val <= 90))) {
                // «خمسة عشر» / «واحد وعشرين»: unidad antes del diez o de la decena con «و»
                if (out.size() > 0) {
                    int prev = lastNumber(out, true);
                    boolean compound = val == 10 || withWaw;
                    if (compound && prev >= 1 && prev <= 9) {
                        out.set(out.size() - 1, String.valueOf(prev + val));
                        i++;
                        continue;
                    }
                }
            }
            if (!arabic && val >= 20 && val <= 90 && i + 1 < tok.length) {
                Integer nx = EN_NUM.get(tok[i + 1].toLowerCase(Locale.US));
                if (nx != null && nx >= 1 && nx <= 9) {
                    int prev = lastNumber(out, false);
                    if (prev >= 100 && prev % 100 == 0) out.set(out.size() - 1, String.valueOf(prev + val + nx));
                    else out.add(String.valueOf(val + nx));
                    i += 2;
                    continue;
                }
            }
            if (!arabic && val == 100 && out.size() > 0 && lastNumber(out, false) >= 1 && lastNumber(out, false) <= 9) {
                int prev = lastNumber(out, false);
                out.set(out.size() - 1, String.valueOf(prev * 100));
                i++;
                continue;
            }
            out.add(String.valueOf(val));
            i++;
        }
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < out.size(); k++) {
            if (k > 0) sb.append(' ');
            sb.append(out.get(k));
        }
        return sb.toString();
    }

    private static int lastNumber(List<String> out, boolean arabic) {
        if (out.isEmpty()) return -1;
        String last = out.get(out.size() - 1);
        if (last.length() == 0) return -1;
        for (int i = 0; i < last.length(); i++) if (!Character.isDigit(last.charAt(i))) return -1;
        try { return Integer.parseInt(last); } catch (Throwable e) { return -1; }
    }
}
