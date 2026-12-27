package com.stradaos.launcher;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.PowerManager;

import java.io.File;
import java.util.ArrayList;

/**
 * Recitación del Corán por internet (mp3quran.net, archive.org y quranicaudio.com como alterno) y la
 * Ruqya Shariya, incluida la de Abu Fawzi Al-Kuwaiti (grabaciones dentro de la app, sin internet).
 * Se elige el recitador y la sura (o pista); al terminar una pasa a la siguiente. Usa el foco de
 * audio (el adhan y otras apps la pausan) y un wake lock mientras suena, para que siga con la pantalla apagada.
 *
 * KuwaitStyle: lo transmitido no se guarda en el dispositivo; solo las suras que el usuario descarga
 * para escucharlas sin conexión (QuranOffline).
 */
class Quran {

    static final String PREF_BAR = "quran_top";
    static final String PREF_RECITER = "quran_reciter";
    static final String PREF_SURAH = "quran_surah";
    // 1.0.16: estado guardado para continuar la recitación al cerrar el programa y volver a él
    static final String PREF_RESUME = "quran_resume";
    static final String PREF_RESUME_SURAH = "quran_resume_surah";
    static final String PREF_RESUME_POS = "quran_resume_pos";
    static final String PREF_RESUME_RECITER = "quran_resume_reciter";
    static final String PREF_RESUME_PLAYING = "quran_resume_playing";
    static final String PREF_RESUME_DUR = "quran_resume_dur";

    static final int IDLE = 0, LOADING = 1, PLAYING = 2, PAUSED = 3;

    private static final String MP = "https://cdn.mp3quran.net/audio/";
    private static final String QDC = "https://download.quranicaudio.com/quran/";
    private static final String IA = "https://archive.org/download/";
    private static final String IA2 = "https://archive.org/compress/";
    private static final String HAFS = "حفص عن عاصم";

    /**
     * Un recitador: base de cada sura (%03d.mp3) con su servidor alterno, o una lista propia de pistas
     * (Ruqya: título y URL de cada una; «asset:» = archivo incluido en la app).
     * spec: suras disponibles, p. ej. «1,12,36-37,67-114» (null = las 114). files: nombre de archivo
     * especial por número de sura (null = %03d.mp3).
     */
    static final class Rec {
        final String url, alt, ar, en, rewAr, rewEn, spec;
        final String[] files, tAr, tEn, tUrl;

        Rec(String url, String alt, String ar, String en, String rewAr, String rewEn, String spec,
            String[] files, String[] tAr, String[] tEn, String[] tUrl) {
            this.url = url; this.alt = alt; this.ar = ar; this.en = en;
            this.rewAr = rewAr; this.rewEn = rewEn; this.spec = spec;
            this.files = files; this.tAr = tAr; this.tEn = tEn; this.tUrl = tUrl;
        }
    }

    /** Todas las suras, Hafs. */
    private static Rec full(String url, String alt, String ar, String en) {
        return new Rec(url, alt, ar, en, HAFS, "Hafs", null, null, null, null, null);
    }

    /** Hafs con algunas suras disponibles. */
    private static Rec part(String url, String alt, String ar, String en, String spec) {
        return new Rec(url, alt, ar, en, HAFS, "Hafs", spec, null, null, null, null);
    }

    /** Lista propia de pistas (Ruqya). */
    private static Rec tracks(String ar, String en, String[] tAr, String[] tEn, String[] tUrl) {
        return new Rec("", "", ar, en, "", "", null, null, tAr, tEn, tUrl);
    }

    /** رياض الخليفي: dos suras con otro nombre de archivo en archive.org. */
    private static String[] riyadFiles() {
        String[] f = new String[115];
        f[1] = "001---.mp3";
        f[55] = "055-.mp3";
        return f;
    }

    static final Rec[] RECS = {
        // 0..17: los recitadores originales; su orden no cambia (el índice se guarda en preferencias)
        full(MP + "mishary-alafasy/r1/", QDC + "mishaari_raashid_al_3afaasee/", "مشاري راشد العفاسي", "Mishary Alafasy"),
        full(MP + "abdulbasit-abdulsamad/r3/", QDC + "abdul_basit_murattal/", "عبد الباسط عبد الصمد", "Abdul Basit Abdul Samad"),
        full(MP + "abdulrahman-sudais/r1/", QDC + "abdurrahmaan_as-sudays/", "عبد الرحمن السديس", "Abdulrahman As-Sudais"),
        new Rec(MP + "maher-muaiqly/r3/", QDC + "maher_256/", "ماهر المعيقلي", "Maher Al Muaiqly", "حفص عن عاصم (مجود)", "Hafs (Mujawwad)", null, null, null, null, null),
        full(MP + "muhammad-minshawi/r4/", QDC + "muhammad_siddeeq_al-minshaawee/", "محمد صديق المنشاوي", "Muhammad Al-Minshawi"),
        new Rec(MP + "mahmoud-husary/r5/", QDC + "mahmood_khaleel_al-husaree/", "محمود خليل الحصري", "Mahmoud Khalil Al-Husary", "قالون عن نافع", "Qalun", null, null, null, null, null),
        full(MP + "abubakr-shatri/r1/", QDC + "abu_bakr_ash-shaatree/", "أبو بكر الشاطري", "Abu Bakr Ash-Shatri"),
        full(MP + "ahmad-ajmi/r1/", QDC + "ahmed_ibn_3ali_al-3ajamy/", "أحمد بن علي العجمي", "Ahmed Al-Ajmi"),
        new Rec(MP + "ali-hudhaifi/r3/", QDC + "huthayfi/", "علي الحذيفي", "Ali Al-Hudhaify", "شعبة عن عاصم", "Shu'bah", null, null, null, null, null),
        full(MP + "muhammad-ayyub/r2/", QDC + "muhammad_ayyoob/", "محمد أيوب", "Muhammad Ayyoub"),
        full(MP + "muhammad-jibreel/r1/", QDC + "muhammad_jibreel/complete/", "محمد جبريل", "Muhammad Jibreel"),
        full(MP + "saud-shuraim/r1/", QDC + "sa3ood_al-shuraym/", "سعود الشريم", "Saud Ash-Shuraim"),
        full(MP + "abdullah-basfar/r1/", QDC + "abdullaah_basfar/", "عبدالله بصفر", "Abdullah Basfar"),
        full(MP + "ibrahim-akhdar/r1/", QDC + "ibrahim_al_akhdar/", "إبراهيم الأخضر", "Ibrahim Al-Akhdar"),
        full(MP + "yasser-dosari/r1/", QDC + "yasser_ad-dussary/", "ياسر الدوسري", "Yasser Ad-Dosari"),
        full(MP + "saad-ghamdi/r1/", QDC + "sa3d_al-ghaamidi/complete/", "سعد الغامدي", "Saad Al-Ghamdi"),
        full(MP + "khalid-jalil/r1/", "", "خالد الجليل", "Khalid Al-Jalil"),
        new Rec(MP + "omar-kazabri/r1/", "", "عمر القزابري", "Omar Al-Kazabri", "ورش عن نافع", "Warsh", null, null, null, null, null),

        // pedidos (18..24): mp3quran.net y archive.org
        full(MP + "ali-jaber/r1/", "", "علي جابر", "Ali Jaber"),
        full(MP + "khalid-abdulkafi/r1/", "", "خالد عبدالكافي", "Khalid Abdul Kafi"),
        full(MP + "ahmad-nufais/r1/", "", "أحمد النفيس", "Ahmad Al-Nufais"),
        full(MP + "mahmoud-rifai/r1/", "", "محمود الرفاعي", "Mahmoud Al-Rifai"),
        full(MP + "abdulbari-thubaiti/r1/", "", "عبدالبارئ الثبيتي", "Abdulbari Al-Thubaiti"),
        full(IA + "fahad-almutairi/", IA2 + "fahad-almutairi/", "فهد واصل المطيري", "Fahad Wasel Al-Mutairi"),
        full(IA + "khaled-yousef-al-juhaim/", IA + "khalid-aljahim/", "خالد الجهيم", "Khalid Al-Juhaim"),

        // قراء الكويت (25..44): mp3quran.net o archive.org; solo aparecen las suras disponibles
        part(MP + "muhammad-barrak/r1/", "", "محمد البراك", "Muhammad Al-Barrak", "1,12,14,36-37,44-45,50-57,67-114"),
        full(MP + "ahmad-tarabulsi/r2/", "", "أحمد خضر الطرابلسي", "Ahmad Khader Al-Tarabulsi"),
        full(MP + "salah-hashim/r1/", "", "صلاح الهاشم", "Salah Al-Hashim"),
        part(MP + "fahad-kandari/r1/", "", "فهد الكندري", "Fahad Al-Kandari", "1-2,6,12,14,17-19,22-23,30-31,36,42,51-64,66-114"),
        full(IA + "Hamad_Sinan/", IA + "hamad-sinnan/", "حمد سنان", "Hamad Sinan"),
        new Rec(MP + "mahmoud-sheimy/r1/", "", "محمود الشيمي", "Mahmoud Al-Sheimy", "الدوري عن الكسائي", "Al-Duri 'an Al-Kisa'i", null, null, null, null, null),
        new Rec(MP + "yasser-mazrouei/r1/", "", "ياسر المزروعي", "Yasser Al-Mazrouei", "يعقوب الحضرمي (رويس وروح)", "Ya'qub (Ruways & Rawh)", null, null, null, null, null),
        part(MP + "lafi-oni/r1/", "", "لافي العوني", "Lafi Al-Ouni", "3,8-24,27-33,35-45,67-114"),
        full(IA + "Al-Quran_Hafs_tilawat_Jazza_Alswaileh/", IA + "002yyy20y0425yyyyyyyyyyyyyyyyyyyyyyyyy/", "جزاع الصويلح", "Jazza Al-Suwaileh"),
        part(MP + "sami-hassan/r1/", "", "سامي الحسن", "Sami Al-Hassan", "1,19-20,24,26-27,32,34,50,55,81-82,86-88,91-95,97,102,104-105,109-112"),
        full(MP + "abdullah-kandari/r1/", "", "عبدالله الكندري", "Abdullah Al-Kandari"),
        part(IA + "alfirdwsiy1433_gmail_7777777774679026_20170404/", IA2 + "alfirdwsiy1433_gmail_7777777774679026_20170404/", "محمد صالح اليمني", "Muhammad Salih Al-Yamani", "1,7,12,14,25-26,28,30-32,36-37,39-40,43-44,46,50,52,54-56,62-63,69-73,75-76,85,109,112"),
        part(IA + "4694694692004_yahoo_037/", IA2 + "4694694692004_yahoo_037/", "مسعود عبد الرشيد الحلفاوي", "Masoud Abdul Rashid Al-Halafawi", "15,37,44,51-114"),
        part(MP + "majed-anazi/r1/", "", "ماجد العنزي", "Majed Al-Anazi", "1,3-114"),
        new Rec(IA + "rabieaaa2015_yahoo_026346/", IA2 + "rabieaaa2015_yahoo_026346/", "رياض الخليفي", "Riyad Al-Khulaifi", HAFS, "Hafs", "1,25-26,51-57", riyadFiles(), null, null, null),
        part(IA + "ibrahim-al-thuwaini/", IA2 + "ibrahim-al-thuwaini/", "إبراهيم الثويني", "Ibrahim Al-Thuwaini", "36,47"),
        part(IA + "alfirdws356835863568356835683568y1433_gmail_002/", IA2 + "alfirdws356835863568356835683568y1433_gmail_002/", "معاذ بن سامي الدلال", "Muadh bin Sami Al-Dallal", "1-2,12-13,35-39,44-45,50,54-56,67-77"),
        part(IA + "ibrahim-al-wahid/", IA2 + "ibrahim-al-wahid/", "إبراهيم الوحيد", "Ibrahim Al-Wahid", "78-114"),
        full(IA + "salman-obaid-al-mutairi/", IA2 + "salman-obaid-al-mutairi/", "سلمان عبيد المطيري", "Salman Obaid Al-Mutairi"),
        part(IA + "rabieaa4679469679679796446794679769/", IA2 + "rabieaa4679469679679796446794679769/", "خالد السعيدي", "Khalid Al-Saidi", "1-3,12,18-19,32,35-37,51,58-66,78-114"),

        // الرقية الشرعية: مدمجة في التطبيق (بدون إنترنت) + رقية شرعية عامة من archive.org
        tracks("الرقية الشرعية بصوت أبوفوزي الكويتي", "Ruqyah — Abu Fawzi Al-Kuwaiti",
            new String[]{"الرقية الشرعية لعارض المس", "الرقية الشرعية للمستعجلين"},
            new String[]{"Ruqyah for jinn affliction (full)", "Ruqyah for the hurried (short)"},
            new String[]{"asset:ruqyah/abufawzi_ruqyah_mas.mp3", "asset:ruqyah/abufawzi_ruqyah_mustaajileen.mp3"}),
        tracks("الرقية الشرعية — نخبة من القراء", "Ruqyah — Selected reciters",
            new String[]{"مشاري راشد العفاسي", "ماهر المعيقلي", "أحمد بن علي العجمي", "إدريس أبكر", "محمد المحيسني", "محمد اللحيدان"},
            new String[]{"Mishary Alafasy", "Maher Al Muaiqly", "Ahmed Al-Ajmi", "Idrees Abkar", "Muhammad Al-Mohaisany", "Muhammad Al-Laheidan"},
            new String[]{
                IA + "RuqyahAs-shariahBySheikhMisharyRashidAl-afasy/QuranI-podDownloding.mp3",
                IA + "alroqya/maher_elmeeqly.mp3",
                IA + "Ar-ruqyahAs-shariahRecitationBySheikhAhmadAlAjmi/Sheikh_Ahmed_Bin_Ali_Al-Ajmy_Ruqya.mp3",
                IA + "alroqya/edrees_abkar.mp3",
                IA + "alroqya/mohammed_almhesny.mp3",
                IA + "alroqya/mohammed_allahedan.mp3"
            })
    };

    /** Suras disponibles por recitador (null = 1..114), a partir de spec. */
    private static final int[][] AVAIL = new int[RECS.length][];
    static {
        for (int i = 0; i < RECS.length; i++) {
            String sp = RECS[i].spec;
            if (sp == null || sp.length() == 0) continue;
            ArrayList<Integer> l = new ArrayList<Integer>();
            for (String tok : sp.split(",")) {
                int d = tok.indexOf('-');
                if (d < 0) {
                    l.add(Integer.parseInt(tok.trim()));
                } else {
                    int a = Integer.parseInt(tok.substring(0, d).trim());
                    int b = Integer.parseInt(tok.substring(d + 1).trim());
                    for (int v = a; v <= b; v++) l.add(v);
                }
            }
            int[] arr = new int[l.size()];
            for (int k = 0; k < arr.length; k++) arr[k] = l.get(k);
            AVAIL[i] = arr;
        }
    }

    static final String[] SURAH_AR = {
        "الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة",
        "الأنعام", "الأعراف", "الأنفال", "التوبة", "يونس",
        "هود", "يوسف", "الرعد", "إبراهيم", "الحجر",
        "النحل", "الإسراء", "الكهف", "مريم", "طه",
        "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان",
        "الشعراء", "النمل", "القصص", "العنكبوت", "الروم",
        "لقمان", "السجدة", "الأحزاب", "سبأ", "فاطر",
        "يس", "الصافات", "ص", "الزمر", "غافر",
        "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية",
        "الأحقاف", "محمد", "الفتح", "الحجرات", "ق",
        "الذاريات", "الطور", "النجم", "القمر", "الرحمن",
        "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة",
        "الصف", "الجمعة", "المنافقون", "التغابن", "الطلاق",
        "التحريم", "الملك", "القلم", "الحاقة", "المعارج",
        "نوح", "الجن", "المزمل", "المدثر", "القيامة",
        "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس",
        "التكوير", "الانفطار", "المطففين", "الانشقاق", "البروج",
        "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد",
        "الشمس", "الليل", "الضحى", "الشرح", "التين",
        "العلق", "القدر", "البينة", "الزلزلة", "العاديات",
        "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل",
        "قريش", "الماعون", "الكوثر", "الكافرون", "النصر",
        "المسد", "الإخلاص", "الفلق", "الناس"
    };
    static final String[] SURAH_EN = {
        "Al-Faatiha", "Al-Baqara", "Aal-i-Imraan", "An-Nisaa", "Al-Maaida",
        "Al-An'aam", "Al-A'raaf", "Al-Anfaal", "At-Tawba", "Yunus",
        "Hud", "Yusuf", "Ar-Ra'd", "Ibrahim", "Al-Hijr",
        "An-Nahl", "Al-Israa", "Al-Kahf", "Maryam", "Taa-Haa",
        "Al-Anbiyaa", "Al-Hajj", "Al-Muminoon", "An-Noor", "Al-Furqaan",
        "Ash-Shu'araa", "An-Naml", "Al-Qasas", "Al-Ankaboot", "Ar-Room",
        "Luqman", "As-Sajda", "Al-Ahzaab", "Saba", "Faatir",
        "Yaseen", "As-Saaffaat", "Saad", "Az-Zumar", "Ghafir",
        "Fussilat", "Ash-Shura", "Az-Zukhruf", "Ad-Dukhaan", "Al-Jaathiya",
        "Al-Ahqaf", "Muhammad", "Al-Fath", "Al-Hujuraat", "Qaaf",
        "Adh-Dhaariyat", "At-Tur", "An-Najm", "Al-Qamar", "Ar-Rahmaan",
        "Al-Waaqia", "Al-Hadid", "Al-Mujaadila", "Al-Hashr", "Al-Mumtahana",
        "As-Saff", "Al-Jumu'a", "Al-Munaafiqoon", "At-Taghaabun", "At-Talaaq",
        "At-Tahrim", "Al-Mulk", "Al-Qalam", "Al-Haaqqa", "Al-Ma'aarij",
        "Nooh", "Al-Jinn", "Al-Muzzammil", "Al-Muddaththir", "Al-Qiyaama",
        "Al-Insaan", "Al-Mursalaat", "An-Naba", "An-Naazi'aat", "Abasa",
        "At-Takwir", "Al-Infitaar", "Al-Mutaffifin", "Al-Inshiqaaq", "Al-Burooj",
        "At-Taariq", "Al-A'laa", "Al-Ghaashiya", "Al-Fajr", "Al-Balad",
        "Ash-Shams", "Al-Lail", "Ad-Dhuhaa", "Ash-Sharh", "At-Tin",
        "Al-Alaq", "Al-Qadr", "Al-Bayyina", "Az-Zalzala", "Al-Aadiyaat",
        "Al-Qaari'a", "At-Takaathur", "Al-Asr", "Al-Humaza", "Al-Fil",
        "Quraish", "Al-Maa'un", "Al-Kawthar", "Al-Kaafiroon", "An-Nasr",
        "Al-Masad", "Al-Ikhlaas", "Al-Falaq", "An-Naas"
    };

    interface Listener { void onFinished(); void onError(); }

    private static Listener listener;
    private static Context app;
    private static MediaPlayer mp;
    private static int state = IDLE;
    private static int gen;
    private static int tries, lastWhich, curReciter, curSurah;
    private static final int MAX_TRIES = 4;
    private static final long PREPARE_TIMEOUT_MS = 15000L;
    private static final long PREPARE_TIMEOUT_IA_MS = 30000L;   // archive.org redirige a un nodo y tarda más en arrancar
    private static final long[] RETRY_DELAY_MS = {1200L, 2200L, 3500L};
    private static android.os.Handler ui;
    private static AudioManager am;
    private static PowerManager.WakeLock lock;
    private static boolean haveFocus, resumeOnFocus;
    private static boolean callHeld, callResume;   // 1.0.30: pausada por una llamada en curso
    private static int pendingSeek;

    private static android.os.Handler handler() {
        if (ui == null) ui = new android.os.Handler(android.os.Looper.getMainLooper());
        return ui;
    }

    private static final AudioManager.OnAudioFocusChangeListener focus = new AudioManager.OnAudioFocusChangeListener() {
        public void onAudioFocusChange(int f) {
            if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                if (state == PLAYING) { resumeOnFocus = true; pauseInternal(true); }
            } else if (f == AudioManager.AUDIOFOCUS_LOSS) {
                resumeOnFocus = false;
                if (state == PLAYING || state == LOADING) pauseInternal(false);
            } else if (f == AudioManager.AUDIOFOCUS_GAIN) {
                if (resumeOnFocus && state == PAUSED) { resumeOnFocus = false; startInternal(); }
            }
        }
    };

    static void setListener(Listener l) { listener = l; }

    /** 1.0.41: avisa al inicio tras cada cambio de estado (reproduce, pausa, carga, se detiene). */
    private static Runnable stateCb;
    static void setStateCb(Runnable r) { stateCb = r; }
    private static void fireState() {
        final Runnable r = stateCb;
        if (r != null) handler().post(r);
    }

    private static int idx(int reciter) { return Math.max(0, Math.min(RECS.length - 1, reciter)); }

    static int count() { return RECS.length; }

    static String surahName(boolean ar, int n) {
        int i = Math.max(0, Math.min(113, n - 1));
        return ar ? SURAH_AR[i] : SURAH_EN[i];
    }

    /** ¿El recitador es una lista de pistas (Ruqya) en vez de suras numeradas? */
    static boolean isList(int reciter) { return RECS[idx(reciter)].tUrl != null; }

    static int trackCount(int reciter) {
        int i = idx(reciter);
        if (RECS[i].tUrl != null) return RECS[i].tUrl.length;
        return AVAIL[i] == null ? 114 : AVAIL[i].length;
    }

    /** Valor guardado (sura 1..114, o pista 1..n en las listas) de la posición k (0..trackCount-1). */
    static int trackAt(int reciter, int k) {
        int i = idx(reciter);
        if (RECS[i].tUrl != null) return k + 1;
        if (AVAIL[i] == null) return k + 1;
        return AVAIL[i][Math.max(0, Math.min(AVAIL[i].length - 1, k))];
    }

    /** Ajusta la sura/pista a una que exista en ese recitador (la siguiente disponible, o la primera). */
    static int clampTrack(int reciter, int n) {
        int i = idx(reciter);
        Rec x = RECS[i];
        if (x.tUrl != null) return Math.max(1, Math.min(x.tUrl.length, n));
        int[] a = AVAIL[i];
        if (a == null) return Math.max(1, Math.min(114, n));
        for (int v : a) if (v >= n) return v;
        return a[0];
    }

    /** Siguiente sura/pista disponible; 0 si la actual era la última. */
    static int nextTrack(int reciter, int cur) {
        int i = idx(reciter);
        Rec x = RECS[i];
        if (x.tUrl != null) return cur < x.tUrl.length ? cur + 1 : 0;
        int[] a = AVAIL[i];
        if (a == null) return cur < 114 ? cur + 1 : 0;
        for (int v : a) if (v > cur) return v;
        return 0;
    }

    /** Anterior/siguiente entre las disponibles, dando la vuelta (botones del reproductor). */
    static int stepTrack(int reciter, int cur, int dir) {
        int n = trackCount(reciter), k = 0;
        for (int i = 0; i < n; i++) if (trackAt(reciter, i) == cur) { k = i; break; }
        k = ((k + dir) % n + n) % n;
        return trackAt(reciter, k);
    }

    /** 1.0.43: grabación incluida en la app (Ruqya de Abu Fawzi): no necesita internet ni descarga. */
    static boolean isBundled(int reciter, int track) {
        Rec x = RECS[idx(reciter)];
        if (x.tUrl == null) return false;
        int t = clampTrack(reciter, track);
        return x.tUrl[t - 1].startsWith("asset:");
    }

    /** ¿Esta pista necesita internet? Las incluidas en la app y las descargadas para uso sin conexión no. */
    static boolean needsNetwork(int reciter, int track) {
        if (isBundled(reciter, track)) return false;
        int r = idx(reciter);
        return !QuranOffline.isDownloaded(r, clampTrack(r, track));
    }

    static String reciterLabel(boolean ar, int reciter) {
        Rec x = RECS[idx(reciter)];
        String n = ar ? x.ar : x.en, w = ar ? x.rewAr : x.rewEn;
        return w.length() == 0 ? n : n + " — " + w;
    }

    /** 1.0.43: nombre del recitador sin la riwaya (para las etiquetas de las descargas). */
    static String reciterName(boolean ar, int reciter) {
        Rec x = RECS[idx(reciter)];
        return ar ? x.ar : x.en;
    }

    /** Nombre de la sura o de la pista (Ruqya) que se muestra como «sura». */
    static String trackName(boolean ar, int reciter, int n) {
        Rec x = RECS[idx(reciter)];
        if (x.tUrl != null) {
            int i = Math.max(0, Math.min(x.tAr.length - 1, n - 1));
            return ar ? x.tAr[i] : x.tEn[i];
        }
        return surahName(ar, n);
    }

    static boolean isPlaying() { return state == PLAYING; }
    static boolean isPaused() { return state == PAUSED; }
    static boolean isLoading() { return state == LOADING; }
    static boolean isActive() { return state != IDLE; }
    static int currentSurah() { return curSurah; }
    static int currentReciter() { return curReciter; }

    static void play(Context c, int reciter, int surah) { play(c, reciter, surah, 0); }

    /** 1.0.16: empieza la sura en la posición guardada (continuar donde se quedó). */
    static void playFrom(Context c, int reciter, int surah, int posMs) { play(c, reciter, surah, posMs); }

    private static void play(Context c, int reciter, int surah, int startPos) {
        stopInternal();
        app = c.getApplicationContext();
        QuranOffline.ensure(c);
        skipLocal = false;
        am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        if (am != null && !Main.callAudioOn) {
            int r = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            if (r != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { fail(); return; }
            haveFocus = true;
        }
        resumeOnFocus = false;
        curReciter = idx(reciter);
        curSurah = clampTrack(curReciter, surah);
        tries = 0;
        lastWhich = 0;
        pendingSeek = Math.max(0, startPos);
        if (Main.callAudioOn) { callHeld = true; callResume = true; }   // 1.0.30: se oye al terminar la llamada
        open(0);
    }

    private static String altOf(String u) {
        return u.startsWith(IA) ? IA2 + u.substring(IA.length()) : "";
    }

    /** URL del proveedor 0 (principal) o 1 (alterno); "" si no hay alterno. */
    private static String url(int which) {
        return urlFor(curReciter, curSurah, which);
    }

    /** 1.0.43: URL de cualquier par recitador/sura/pista en el proveedor indicado (para descargar también). */
    static String urlFor(int reciter, int track, int which) {
        int i = idx(reciter);
        Rec x = RECS[i];
        int s = clampTrack(i, track);
        if (x.tUrl != null) {
            String u = x.tUrl[Math.max(0, Math.min(x.tUrl.length - 1, s - 1))];
            return which == 0 ? u : altOf(u);
        }
        String n = x.files != null && x.files[s] != null
                ? x.files[s] : String.format(java.util.Locale.US, "%03d", s) + ".mp3";
        if (which == 0) return x.url + n;
        return x.alt == null || x.alt.length() == 0 ? "" : x.alt + n;
    }

    /** Si el archivo descargado no se puede abrir (dañado), el siguiente intento vuelve a internet. */
    private static boolean skipLocal;

    /** Abre la sura en el proveedor indicado; si no responde en 15 s o da error, reintenta. */
    private static void open(final int which) {
        final String u = url(which);
        final File local = skipLocal ? null : QuranOffline.localFile(curReciter, curSurah);
        if (u.length() == 0 && local == null) { retry(); return; }
        final int g = ++gen;
        lastWhich = which;
        state = LOADING;
        fireState();
        try {
            final MediaPlayer p = new MediaPlayer();
            mp = p;
            p.setAudioStreamType(AudioManager.STREAM_MUSIC);
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer m) {
                    if (g != gen) return;
                    if (pendingSeek > 0) {
                        try { m.seekTo(pendingSeek); } catch (Throwable ignored) { }
                        pendingSeek = 0;
                    }
                    if (callHeld) {   // 1.0.30: cargó durante una llamada; espera a que termine
                        state = PAUSED;
                        abandonFocus();
                        fireState();
                        return;
                    }
                    state = PLAYING;
                    holdWake();
                    fireState();
                    try { m.start(); } catch (Throwable e) { retry(); }
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer m) {
                    if (g != gen) return;
                    releaseAll();
                    if (listener != null) listener.onFinished();
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer m, int what, int extra) {
                    if (g != gen) return true;
                    if (local != null) skipLocal = true;
                    retry();
                    return true;
                }
            });
            if (local != null) {   // 1.0.43: sura descargada para escuchar sin internet
                p.setDataSource(local.getAbsolutePath());
            } else if (u.startsWith("asset:")) {   // grabación incluida en la app (Ruqya de Abu Fawzi)
                AssetFileDescriptor afd = app.getAssets().openFd(u.substring(6));
                try { p.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength()); }
                finally { afd.close(); }
            } else {
                p.setDataSource(u);
            }
            p.prepareAsync();
        } catch (Throwable e) {
            if (local != null) skipLocal = true;
            retry();
            return;
        }
        handler().postDelayed(new Runnable() {
            public void run() {
                if (g == gen && state == LOADING) retry();
            }
        }, local == null && u.contains("archive.org/") ? PREPARE_TIMEOUT_IA_MS : PREPARE_TIMEOUT_MS);
    }

    /**
     * Reintenta la misma sura: alterna entre los dos proveedores y, si el corte fue a mitad de la recitación,
     * vuelve a conectar desde donde iba (un poco antes) en vez de perder la posición o rendirse al primer fallo.
     */
    private static void retry() {
        int cp = 0;
        if (mp != null && (state == PLAYING || state == PAUSED)) {   // en PREPARING, getCurrentPosition genera un MEDIA_ERROR falso
            try { cp = mp.getCurrentPosition(); } catch (Throwable ignored) { }
        }
        if (cp > 1500) pendingSeek = cp - 1500;
        gen++;
        releaseMp();
        tries++;
        if (tries >= MAX_TRIES) { fail(); return; }
        boolean hasFb = url(1).length() > 0;
        final int next = hasFb ? (lastWhich == 0 ? 1 : 0) : 0;
        long delay = RETRY_DELAY_MS[Math.min(tries - 1, RETRY_DELAY_MS.length - 1)];
        state = LOADING;
        fireState();
        final int myGen = gen;
        handler().postDelayed(new Runnable() {
            public void run() {
                if (myGen != gen || state != LOADING) return;
                open(next);
            }
        }, delay);
    }

    /** Reproduce o pausa; si no hay nada, empieza por la sura indicada. */
    static void toggle(Context c, int reciter, int surah) {
        if (state == PLAYING) pause();
        else if (state == PAUSED) resume();
        else play(c, reciter, surah);
    }

    static void pause() {
        if (state != PLAYING) return;
        callResume = false;
        try { mp.pause(); } catch (Throwable ignored) { }
        state = PAUSED;
        releaseWake();
        abandonFocus();
        fireState();
    }

    static void resume() {
        if (state != PAUSED || mp == null || callHeld) return;
        resumeOnFocus = false;
        if (am != null) {
            int r = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            if (r != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
            haveFocus = true;
        }
        try {
            mp.start();
            state = PLAYING;
            holdWake();
            fireState();
        } catch (Throwable e) { fail(); }
    }

    /** 1.0.30: hay una llamada en curso: pausa la recitación y recuerda si debe seguir al colgar. */
    static void callPause() {
        if (callHeld) return;
        if (state == PLAYING) {
            callResume = true;
            callHeld = true;
            try { mp.pause(); } catch (Throwable ignored) { }
            state = PAUSED;
            releaseWake();
            abandonFocus();
            fireState();
        } else if (state == LOADING) {
            callResume = true;
            callHeld = true;
            abandonFocus();
        } else if (state == PAUSED && resumeOnFocus) {
            // pausada temporalmente por el foco de audio (el tono del sistema, por ejemplo): la llamada toma el control
            resumeOnFocus = false;
            callResume = true;
            callHeld = true;
        }
    }

    /** 1.0.30: terminó la llamada: reanuda solo si la llamada fue la que pausó la recitación. */
    static void callResume() {
        if (!callHeld) return;
        boolean r = callResume;
        callHeld = false;
        callResume = r && state == PAUSED;
        if (callResume) resume();
    }

    /** 1.0.30: reintento tras la llamada: el foco de audio puede tardar unos ms en volver del teléfono. */
    static void retryCallResume() {
        if (callHeld || !callResume || Main.callAudioOn) return;
        if (state == PAUSED) resume();
        if (state != PAUSED) callResume = false;
    }

    static void stop() { stopInternal(); }

    /**
     * 1.0.41: otro audio del inicio (YouTube u otro video con sonido) empieza a sonar con «خانة التلاوة»:
     * pausa la recitación y conserva su posición, sin reanudarse sola cuando vuelva el foco de audio.
     */
    static void pauseForOther() {
        resumeOnFocus = false;
        callResume = false;
        if (state == PLAYING) {
            try { if (mp != null) mp.pause(); } catch (Throwable ignored) { }
            state = PAUSED;
            releaseWake();
            abandonFocus();
            fireState();
        } else if (state == LOADING) {
            stopInternal();
        } else if (state == PAUSED) {
            abandonFocus();
        }
    }

    private static void pauseInternal(boolean keepFocus) {
        if (state == LOADING) { stopInternal(); return; }   // aún cargando: no hay nada que reanudar
        if (state == PLAYING) try { mp.pause(); } catch (Throwable ignored) { }
        state = PAUSED;
        releaseWake();
        if (!keepFocus) abandonFocus();
        fireState();
    }

    private static void startInternal() {
        if (state != PAUSED || mp == null || callHeld) return;
        if (am != null) {
            int r = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            if (r != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
            haveFocus = true;
        }
        try { mp.start(); state = PLAYING; holdWake(); fireState(); }
        catch (Throwable e) { fail(); }
    }

    private static void stopInternal() {
        state = IDLE;
        gen++;
        releaseMp();
        releaseWake();
        abandonFocus();
        resumeOnFocus = false;
        callHeld = false;
        callResume = false;
        fireState();
    }

    private static void fail() {
        state = IDLE;
        gen++;
        releaseMp();
        releaseWake();
        abandonFocus();
        callHeld = false;
        callResume = false;
        fireState();
        if (listener != null) listener.onError();
    }

    private static void releaseMp() {
        MediaPlayer p = mp;
        mp = null;
        if (p != null) try { p.release(); } catch (Throwable ignored) { }
    }

    /** Al terminar o fallar: suelta el reproductor y el foco, y avisa a quien escucha. */
    private static void releaseAll() {
        state = IDLE;
        gen++;
        releaseMp();
        releaseWake();
        abandonFocus();
        callHeld = false;
        callResume = false;
        fireState();
    }

    private static void abandonFocus() {
        if (am != null && haveFocus) try { am.abandonAudioFocus(focus); } catch (Throwable ignored) { }
        haveFocus = false;
    }

    private static void holdWake() {
        try {
            if (app == null) return;
            if (lock == null) {
                PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
                if (pm == null) return;
                lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "KuwaitStyle:quran");
                lock.setReferenceCounted(false);
            }
            lock.acquire(4 * 3600000L);
        } catch (Throwable ignored) { }
    }

    private static void releaseWake() {
        try { if (lock != null && lock.isHeld()) lock.release(); } catch (Throwable ignored) { }
    }

    /** Mientras carga (PREPARING) no se consulta MediaPlayer: Android emite un MEDIA_ERROR falso. */
    static int position() {
        if (state != PLAYING && state != PAUSED) return 0;
        try { return mp != null ? mp.getCurrentPosition() : 0; } catch (Throwable e) { return 0; }
    }

    /** Posición a guardar: mientras carga aún no hay posición real, se conserva la de continuación. */
    static int savedPos() {
        return state == LOADING ? pendingSeek : position();
    }

    static int duration() {
        if (state != PLAYING && state != PAUSED) return 0;
        try { return mp != null ? mp.getDuration() : 0; } catch (Throwable e) { return 0; }
    }

    static void seek(int ms) {
        try { if (mp != null && state != LOADING) mp.seekTo(Math.max(0, ms)); } catch (Throwable ignored) { }
    }
}
