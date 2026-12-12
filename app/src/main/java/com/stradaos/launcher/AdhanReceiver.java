package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Despierta al oyente de la alarma: arranca el servicio con el audio y repone los avisos de los días siguientes. */
public class AdhanReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent in) {
        int prayer = in.getIntExtra("prayer", -1);
        if (prayer < 0 || prayer > Prayer.ISHA) return;
        if (!Adhan.enabled(c)) return;
        try {
            Adhan.schedule(c);
        } catch (Throwable e) {
            Guard.log("AdhanReceiver: " + e);
        }
        Intent svc = new Intent(c, AdhanService.class).setAction(AdhanService.ACTION_PLAY)
                .putExtra("prayer", prayer);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(svc);
            else c.startService(svc);
        } catch (Throwable e) {
            Guard.log("AdhanReceiver servicio: " + e);
        }
    }
}
