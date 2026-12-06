package com.rightnow.anchors;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.PowerManager;

import org.json.JSONObject;

/** Desk mode: the always-on screen for a phone that sits on a charger. */
public final class Desk {
    private Desk() {}

    static final String CH_DESK = "desk";
    static final int NOTIF = 4242;

    static JSONObject cfg(Context c) {
        try {
            JSONObject d = new JSONObject(Store.getState(c)).getJSONObject("settings").optJSONObject("desk");
            if (d != null) return d;
        } catch (Exception ignored) {}
        try { return new JSONObject().put("on", true).put("from", "10:00").put("to", "22:00"); }
        catch (Exception e) { return new JSONObject(); }
    }

    static boolean enabled(Context c) { return cfg(c).optBoolean("on", true); }
    static int from(Context c) { return Store.toMin(cfg(c).optString("from", "10:00")); }
    static int to(Context c) { return Store.toMin(cfg(c).optString("to", "22:00")); }

    static boolean inHours(Context c) {
        int m = Alerts.nowMin(), f = from(c), t = to(c);
        return f <= t ? (m >= f && m < t) : (m >= f || m < t);
    }

    static boolean charging(Context c) {
        Intent b = c.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return b != null && b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    /** At the start time: turn the screen on and open Desk mode, if the phone is on its charger. */
    static void wake(Context c) {
        if (!enabled(c) || !charging(c)) return;
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            @SuppressWarnings("deprecation")
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "anchors:desk");
            wl.acquire(15_000);
        } catch (Exception ignored) {}

        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH_DESK) == null) {
            NotificationChannel ch = new NotificationChannel(CH_DESK, "Desk mode", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Opens Desk mode in the morning");
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
        Intent i = new Intent(c, DeskActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CH_DESK)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Desk mode")
                .setContentText("Tap to show today's anchors")
                .setCategory(Notification.CATEGORY_REMINDER)
                .setFullScreenIntent(pi, true)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setTimeoutAfter(600_000)
                .build();
        try { nm.notify(NOTIF, n); } catch (SecurityException ignored) {}
    }

    static void clearWakeNotice(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTIF);
    }
}
