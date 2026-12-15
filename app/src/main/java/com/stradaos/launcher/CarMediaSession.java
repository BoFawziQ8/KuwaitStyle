package com.stradaos.launcher;

import android.content.Context;
import android.content.Intent;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.KeyEvent;

/**
 * 1.0.18: botones multimedia del coche (siguiente, anterior, play-pausa) para YouTube y el Corán.
 * Android 5+: sesión multimedia propia; solo se activa cuando los botones apuntan a YouTube o al Corán, así en
 * «Audio player» las teclas siguen yendo a la app de música como siempre.
 */
public class CarMediaSession {
    interface Listener {
        boolean onCarKey(int code);
    }

    private final Context ctx;
    private final Listener listener;
    private MediaSession session;
    private int handled = -1;

    CarMediaSession(Context c, Listener l) {
        ctx = c.getApplicationContext();
        listener = l;
    }

    void setActive(boolean on) {
        try {
            if (on) {
                if (session == null) create();
                if (session == null) return;
                PlaybackState st = new PlaybackState.Builder()
                        .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                                | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SKIP_TO_NEXT
                                | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                        .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                        .build();
                session.setPlaybackState(st);
                session.setActive(true);
            } else if (session != null) {
                session.setActive(false);
            }
        } catch (Throwable ignored) { }
    }

    private void create() {
        MediaSession s = new MediaSession(ctx, "KuwaitStyle");
        s.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        s.setCallback(new MediaSession.Callback() {
            @Override public boolean onMediaButtonEvent(Intent intent) {
                if (intent != null && Intent.ACTION_MEDIA_BUTTON.equals(intent.getAction())) {
                    KeyEvent ev = intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                    if (ev != null) {
                        if (ev.getAction() == KeyEvent.ACTION_DOWN) {
                            if (ev.getRepeatCount() == 0 && listener != null && listener.onCarKey(ev.getKeyCode())) {
                                handled = ev.getKeyCode();
                                return true;
                            }
                        } else if (ev.getAction() == KeyEvent.ACTION_UP && ev.getKeyCode() == handled) {
                            handled = -1;
                            return true;
                        }
                    }
                }
                return super.onMediaButtonEvent(intent);
            }
        });
        session = s;
    }

    void release() {
        try {
            if (session != null) {
                session.setActive(false);
                session.release();
            }
        } catch (Throwable ignored) { }
        session = null;
    }
}
