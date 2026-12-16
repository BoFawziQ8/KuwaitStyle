package com.stradaos.launcher;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * KuwaitStyle: búsqueda por voz para el mapa. Escucha con SpeechRecognizer en el idioma de la app y, si no entiende
 * o no hay resultados, reintenta una vez en el otro idioma (árabe ↔ inglés) sin que el usuario haga nada.
 * Diálogo propio (TB/Dlg) con el micrófono, el idioma que escucha y el texto parcial.
 */
final class VoiceSearch {
    interface Listener {
        void onVoiceResult(String text, String lang);
        void onVoiceFail(String messageKey);
    }

    private final Main a;
    private Listener listener;
    private SpeechRecognizer speech;
    private android.app.AlertDialog dlg;
    private TextView statusTv, heardTv;
    private String lang = "en", otherLang = "ar";
    private boolean triedOther, running, allowRetry, dead;
    private int idx, gen, tries;
    private long createdAt;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());

    VoiceSearch(Main activity, Listener l) {
        a = activity;
        listener = l;
    }

    /** Crea el SpeechRecognizer antes de que haga falta: en Android 9 la conexión es asíncrona y un startListening inmediato se pierde. */
    void warm() {
        if (dead || speech != null || !available(a)) return;
        try {
            speech = SpeechRecognizer.createSpeechRecognizer(a);
            createdAt = android.os.SystemClock.uptimeMillis();
        } catch (Throwable e) { speech = null; }
    }

    static boolean available(Context c) {
        try { return SpeechRecognizer.isRecognitionAvailable(c); } catch (Throwable e) { return false; }
    }

    void start(String appLang) {
        if (dead) return;
        lang = "ar".equals(appLang) ? "ar" : "en";
        otherLang = "ar".equals(lang) ? "en" : "ar";
        triedOther = false;
        idx = 0;
        tries = 0;
        running = true;
        allowRetry = false;
        showDlg();
        listen();
    }

    /** Tras una búsqueda sin resultados en un idioma, vuelve a escuchar una vez en el otro. */
    boolean retryOtherLanguage() {
        if (dead || !allowRetry || triedOther) return false;
        allowRetry = false;
        triedOther = true;
        lang = otherLang;
        idx = 0;
        running = true;
        showDlg();
        listen();
        return true;
    }

    void cancel() {
        gen++;
        running = false;
        allowRetry = false;
        stopSpeech();
        dismissDlg();
    }

    void destroy() {
        dead = true;
        cancel();
        if (speech != null) {
            try { speech.destroy(); } catch (Throwable ignored) { }
            speech = null;
        }
        listener = null;
    }

    private String[] variants() {
        return "ar".equals(lang) ? new String[]{"ar-KW", "ar-SA"} : new String[]{"en-US", "en-GB"};
    }

    private void stopSpeech() {
        if (speech != null) try { speech.cancel(); } catch (Throwable ignored) { }
    }

    private void dismissDlg() {
        if (dlg != null) {
            try { dlg.dismiss(); } catch (Throwable ignored) { }
            dlg = null;
        }
        statusTv = null;
        heardTv = null;
    }

    private void showDlg() {
        dismissDlg();
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        int sw = dm.widthPixels, sh = dm.heightPixels;
        float sc = sw >= sh ? Math.min(sw / 1024f, sh / 600f) : Math.min(sw / 600f, sh / 1024f);
        if (sc <= 0) sc = 1f;
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        wrap.setPadding((int) (24 * sc), (int) (8 * sc), (int) (24 * sc), (int) (6 * sc));

        FrameLayout circle = new FrameLayout(a);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Main.RED);
        circle.setBackground(g);
        Faro.Icon mic = new Faro.Icon(a, Faro.I_MIC, 0xFFFFFFFF);
        mic.setStroke(1.8f);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams((int) (36 * sc), (int) (36 * sc));
        mlp.gravity = Gravity.CENTER;
        circle.addView(mic, mlp);
        wrap.addView(circle, new LinearLayout.LayoutParams((int) (78 * sc), (int) (78 * sc)));

        statusTv = text(16, Main.TEXT, true);
        statusTv.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = (int) (12 * sc);
        wrap.addView(statusTv, slp);

        TextView hint = text(13, Main.MUTED, false);
        hint.setText(I18n.t("Say an address or place in Arabic or English"));
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        hint.setMaxLines(3);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = (int) (6 * sc);
        wrap.addView(hint, hlp);

        heardTv = text(15, Main.SOFT, false);
        heardTv.setGravity(Gravity.CENTER_HORIZONTAL);
        heardTv.setSingleLine(true);
        heardTv.setEllipsize(TextUtils.TruncateAt.END);
        heardTv.setText(" ");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, (int) (30 * sc));
        tlp.topMargin = (int) (8 * sc);
        wrap.addView(heardTv, tlp);

        setListeningUi();
        dlg = new TB(a, Main.dlg())
            .setTitle("Voice search")
            .setView(wrap)
            .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { cancel(); }
            })
            .setOnCancelListener(new DialogInterface.OnCancelListener() {
                public void onCancel(DialogInterface d) { cancel(); }
            })
            .show();
    }

    private TextView text(float size, int color, boolean medium) {
        TextView v = new TextView(a);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * a.getResources().getDisplayMetrics().density * Main.FONT);
        v.setIncludeFontPadding(false);
        v.setTypeface(android.graphics.Typeface.create(medium ? "sans-serif-medium" : "sans-serif", android.graphics.Typeface.NORMAL));
        return v;
    }

    private void setListeningUi() {
        if (statusTv != null) statusTv.setText(I18n.t("Listening…") + " · " + ("ar".equals(lang) ? "العربية" : "English"));
    }

    private Intent intent(String variant) {
        Intent it = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        it.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        it.putExtra(RecognizerIntent.EXTRA_LANGUAGE, variant);
        it.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, variant);
        it.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        it.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        it.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, a.getPackageName());
        return it;
    }

    private void listen() {
        final int my = ++gen;
        warm();
        if (speech == null) { fail("Speech recognition isn't available on this device"); return; }
        final boolean[] got = {false};
        try {
            speech.setRecognitionListener(new RecognitionListener() {
                public void onReadyForSpeech(Bundle params) { if (my != gen) return; got[0] = true; setListeningUi(); }
                public void onBeginningOfSpeech() { got[0] = true; }
                public void onRmsChanged(float rms) { }
                public void onBufferReceived(byte[] buf) { }
                public void onEndOfSpeech() { }
                public void onEvent(int type, Bundle params) { }
                public void onRlsChanged() { }
                public void onPartialResults(Bundle b) {
                    if (my != gen) return;
                    got[0] = true;
                    ArrayList<String> list = b != null ? b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
                    if (list != null && !list.isEmpty() && heardTv != null) {
                        String t = list.get(0);
                        if (t != null) heardTv.setText(t.trim());
                    }
                }
                public void onResults(Bundle b) {
                    if (my != gen) return;
                    got[0] = true;
                    ArrayList<String> list = b != null ? b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) : null;
                    String best = null;
                    if (list != null) for (String t : list) { if (t != null && t.trim().length() > 0) { best = t.trim(); break; } }
                    if (best == null) noMatch(my);
                    else success(best);
                }
                public void onError(int err) {
                    if (my != gen) return;
                    got[0] = true;
                    onErr(err);
                }
            });
        } catch (Throwable e) {
            fail("Couldn't start voice search");
            return;
        }
        final Runnable kick = new Runnable() { public void run() {
            if (my != gen || speech == null) return;
            try {
                speech.startListening(intent(variants()[idx]));
            } catch (Throwable e) {
                fail("Couldn't start voice search");
                return;
            }
            // Si el servicio aún no estaba conectado, Android 9 se traga el startListening: se reintenta una vez.
            h.postDelayed(new Runnable() { public void run() {
                if (my != gen || got[0]) return;
                if (++tries <= 1) { stopSpeech(); listen(); }
                else fail("Couldn't start voice search");
            }}, 6000);
        }};
        long wait = 450 - (android.os.SystemClock.uptimeMillis() - createdAt);
        if (wait > 0) h.postDelayed(kick, wait); else kick.run();
    }

    /** El reconocedor no entendió o no hubo voz: prueba una vez en el otro idioma antes de rendirse. */
    private void noMatch(int my) {
        if (my != gen) return;
        if (!triedOther) {
            triedOther = true;
            lang = otherLang;
            idx = 0;
            listen();
            setListeningUi();
            return;
        }
        fail("Didn't catch that. Tap the microphone and try again");
    }

    private void onErr(int err) {
        // 12 = LANGUAGE_NOT_SUPPORTED, 13 = LANGUAGE_UNAVAILABLE (Android 12+)
        if (err == 12 || err == 13) {
            String[] vs = variants();
            if (idx + 1 < vs.length) { idx++; listen(); return; }
            if (!triedOther) {
                triedOther = true;
                lang = otherLang;
                idx = 0;
                listen();
                setListeningUi();
                return;
            }
            fail("Speech recognition isn't available on this device");
            return;
        }
        if (err == 6 || err == 7) { noMatch(gen); return; }          // SPEECH_TIMEOUT / NO_MATCH
        if (err == 9) { fail("Without microphone permission voice search can't listen"); return; }
        if (err == 8) { fail("Couldn't start voice search"); return; }   // BUSY
        if (err == 1) { fail("Couldn't start voice search"); return; }    // AUDIO
        if (err == 2 || err == 3 || err == 4 || err == 11) {
            fail("Speech recognition failed. Check the connection and try again");
            return;
        }
        fail("Couldn't start voice search");
    }

    private void success(String text) {
        gen++;
        running = false;
        allowRetry = true;
        stopSpeech();
        dismissDlg();
        Listener l = listener;
        if (l != null) l.onVoiceResult(text, lang);
    }

    private void fail(String key) {
        gen++;
        running = false;
        allowRetry = false;
        stopSpeech();
        dismissDlg();
        Listener l = listener;
        if (l != null) l.onVoiceFail(key);
    }
}
