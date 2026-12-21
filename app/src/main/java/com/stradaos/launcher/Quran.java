package com.stradaos.launcher;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.PowerManager;

/**
 * Recitación del Corán por internet (mp3quran.net). Se elige el recitador y la sura; al terminar una
 * sura pasa a la siguiente. Usa el foco de audio (el adhan y otras apps la pausan) y un wake lock
 * mientras suena, para que siga con la pantalla apagada.
 *
 * KuwaitStyle: el audio no se guarda en el dispositivo; cada sura se transmite en MP3.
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

    /** Recitadores incluidos (servidor de cada uno en mp3quran.net), con su rewaya. */
    static final String[] REC_SERVER = {
        "https://cdn.mp3quran.net/audio/mishary-alafasy/r1/",
        "https://cdn.mp3quran.net/audio/abdulbasit-abdulsamad/r3/",
        "https://cdn.mp3quran.net/audio/abdulrahman-sudais/r1/",
        "https://cdn.mp3quran.net/audio/maher-muaiqly/r3/",
        "https://cdn.mp3quran.net/audio/muhammad-minshawi/r4/",
        "https://cdn.mp3quran.net/audio/mahmoud-husary/r5/",
        "https://cdn.mp3quran.net/audio/abubakr-shatri/r1/",
        "https://cdn.mp3quran.net/audio/ahmad-ajmi/r1/",
        "https://cdn.mp3quran.net/audio/ali-hudhaifi/r3/",
        "https://cdn.mp3quran.net/audio/muhammad-ayyub/r2/",
        "https://cdn.mp3quran.net/audio/muhammad-jibreel/r1/",
        "https://cdn.mp3quran.net/audio/saud-shuraim/r1/",
        "https://cdn.mp3quran.net/audio/abdullah-basfar/r1/",
        "https://cdn.mp3quran.net/audio/ibrahim-akhdar/r1/",
        "https://cdn.mp3quran.net/audio/yasser-dosari/r1/",
        "https://cdn.mp3quran.net/audio/saad-ghamdi/r1/",
        "https://cdn.mp3quran.net/audio/khalid-jalil/r1/",
        "https://cdn.mp3quran.net/audio/omar-kazabri/r1/"
    };
    /** Segundo proveedor (quranicaudio.com): si el primero falla o tarda, la misma sura suena de aquí. */
    static final String QDC = "https://download.quranicaudio.com/quran/";
    static final String[] REC_FALLBACK = {
        "mishaari_raashid_al_3afaasee/", "abdul_basit_murattal/", "abdurrahmaan_as-sudays/",
        "maher_256/", "muhammad_siddeeq_al-minshaawee/", "mahmood_khaleel_al-husaree/",
        "abu_bakr_ash-shaatree/", "ahmed_ibn_3ali_al-3ajamy/", "huthayfi/",
        "muhammad_ayyoob/", "muhammad_jibreel/complete/", "sa3ood_al-shuraym/",
        "abdullaah_basfar/", "ibrahim_al_akhdar/", "yasser_ad-dussary/",
        "sa3d_al-ghaamidi/complete/", "", ""
    };
    static final String[] REC_AR = {
        "مشاري راشد العفاسي", "عبد الباسط عبد الصمد", "عبد الرحمن السديس", "ماهر المعيقلي",
        "محمد صديق المنشاوي", "محمود خليل الحصري", "أبو بكر الشاطري", "أحمد بن علي العجمي",
        "علي الحذيفي", "محمد أيوب", "محمد جبريل", "سعود الشريم",
        "عبدالله بصفر", "إبراهيم الأخضر", "ياسر الدوسري", "سعد الغامدي",
        "خالد الجليل", "عمر القزابري"
    };
    static final String[] REC_EN = {
        "Mishary Alafasy", "Abdul Basit Abdul Samad", "Abdulrahman As-Sudais", "Maher Al Muaiqly",
        "Muhammad Al-Minshawi", "Mahmoud Khalil Al-Husary", "Abu Bakr Ash-Shatri", "Ahmed Al-Ajmi",
        "Ali Al-Hudhaify", "Muhammad Ayyoub", "Muhammad Jibreel", "Saud Ash-Shuraim",
        "Abdullah Basfar", "Ibrahim Al-Akhdar", "Yasser Ad-Dosari", "Saad Al-Ghamdi",
        "Khalid Al-Jalil", "Omar Al-Kazabri"
    };
    static final String[] REW_AR = {
        "حفص عن عاصم", "حفص عن عاصم", "حفص عن عاصم", "حفص عن عاصم (مجود)",
        "حفص عن عاصم", "قالون عن نافع", "حفص عن عاصم", "حفص عن عاصم",
        "شعبة عن عاصم", "حفص عن عاصم", "حفص عن عاصم", "حفص عن عاصم",
        "حفص عن عاصم", "حفص عن عاصم", "حفص عن عاصم", "حفص عن عاصم",
        "حفص عن عاصم", "ورش عن نافع"
    };
    static final String[] REW_EN = {
        "Hafs", "Hafs", "Hafs", "Hafs (Mujawwad)",
        "Hafs", "Qalun", "Hafs", "Hafs",
        "Shu'bah", "Hafs", "Hafs", "Hafs",
        "Hafs", "Hafs", "Hafs", "Hafs",
        "Hafs", "Warsh"
    };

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

    static String surahName(boolean ar, int n) {
        int i = Math.max(0, Math.min(113, n - 1));
        return ar ? SURAH_AR[i] : SURAH_EN[i];
    }

    static String reciterLabel(boolean ar, int idx) {
        int i = Math.max(0, Math.min(REC_AR.length - 1, idx));
        return (ar ? REC_AR[i] : REC_EN[i]) + " — " + (ar ? REW_AR[i] : REW_EN[i]);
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
        am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        if (am != null && !Main.callAudioOn) {
            int r = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            if (r != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { fail(); return; }
            haveFocus = true;
        }
        resumeOnFocus = false;
        curReciter = Math.max(0, Math.min(REC_SERVER.length - 1, reciter));
        curSurah = Math.max(1, Math.min(114, surah));
        tries = 0;
        lastWhich = 0;
        pendingSeek = Math.max(0, startPos);
        if (Main.callAudioOn) { callHeld = true; callResume = true; }   // 1.0.30: se oye al terminar la llamada
        open(0);
    }

    /** URL del proveedor 0 (mp3quran) o 1 (quranicaudio); "" si ese recitador no está en el segundo. */
    private static String url(int which) {
        String n = String.format(java.util.Locale.US, "%03d", curSurah) + ".mp3";
        if (which == 0) return REC_SERVER[curReciter] + n;
        String dir = REC_FALLBACK[curReciter];
        return dir.length() == 0 ? "" : QDC + dir + n;
    }

    /** Abre la sura en el proveedor indicado; si no responde en 15 s o da error, reintenta. */
    private static void open(final int which) {
        final String u = url(which);
        if (u.length() == 0) { retry(); return; }
        final int g = ++gen;
        lastWhich = which;
        state = LOADING;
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
                        return;
                    }
                    state = PLAYING;
                    holdWake();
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
                    retry();
                    return true;
                }
            });
            p.setDataSource(u);
            p.prepareAsync();
        } catch (Throwable e) {
            retry();
            return;
        }
        handler().postDelayed(new Runnable() {
            public void run() {
                if (g == gen && state == LOADING) retry();
            }
        }, PREPARE_TIMEOUT_MS);
    }

    /**
     * Reintenta la misma sura: alterna entre los dos proveedores y, si el corte fue a mitad de la recitación,
     * vuelve a conectar desde donde iba (un poco antes) en vez de perder la posición o rendirse al primer fallo.
     */
    private static void retry() {
        int cp = 0;
        if (mp != null) {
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
    }

    static void resume() {
        if (state != PAUSED || mp == null || callHeld) return;
        if (am != null) {
            int r = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            if (r != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
            haveFocus = true;
        }
        try {
            mp.start();
            state = PLAYING;
            holdWake();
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

    private static void pauseInternal(boolean keepFocus) {
        if (state == LOADING) { stopInternal(); return; }   // aún cargando: no hay nada que reanudar
        if (state == PLAYING) try { mp.pause(); } catch (Throwable ignored) { }
        state = PAUSED;
        releaseWake();
        if (!keepFocus) abandonFocus();
    }

    private static void startInternal() {
        if (state != PAUSED || mp == null || callHeld) return;
        if (am != null) {
            int r = am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            if (r != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
            haveFocus = true;
        }
        try { mp.start(); state = PLAYING; holdWake(); }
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
    }

    private static void fail() {
        state = IDLE;
        gen++;
        releaseMp();
        releaseWake();
        abandonFocus();
        callHeld = false;
        callResume = false;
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

    static int position() {
        try { return mp != null ? mp.getCurrentPosition() : 0; } catch (Throwable e) { return 0; }
    }

    /** Posición a guardar: mientras carga aún no hay posición real, se conserva la de continuación. */
    static int savedPos() {
        return state == LOADING ? pendingSeek : position();
    }

    static int duration() {
        try { return mp != null ? mp.getDuration() : 0; } catch (Throwable e) { return 0; }
    }

    static void seek(int ms) {
        try { if (mp != null && state != LOADING) mp.seekTo(Math.max(0, ms)); } catch (Throwable ignored) { }
    }
}
