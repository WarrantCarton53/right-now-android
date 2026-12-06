package com.rightnow.anchors;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Call-style alerts, gentle reminders, snoozes and the widget. */
public final class Alerts {
    private Alerts() {}

    static final String CH_CALL = "calls";
    static final String CH_GENTLE = "gentle";
    static final String ACTION_TICK = "com.rightnow.anchors.TICK";
    static final String TEST_ID = "__test";
    static final int SNOOZE_MIN = 10;

    static int nowMin() { LocalTime t = LocalTime.now(); return t.getHour() * 60 + t.getMinute(); }

    // ---------- channels ----------
    static void ensureChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH_CALL) == null) {
            NotificationChannel ch = new NotificationChannel(CH_CALL, "Call-style alerts", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Rings and vibrates like a phone call until you answer");
            Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (sound == null) sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ch.setSound(sound, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 900, 500, 900, 500, 900, 500, 900});
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            ch.setBypassDnd(true);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_GENTLE) == null) {
            NotificationChannel ch = new NotificationChannel(CH_GENTLE, "Gentle reminders", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("A normal notification when a window opens");
            nm.createNotificationChannel(ch);
        }
    }

    // ---------- snoozes (also used for the test call) ----------
    static JSONArray snoozes(Context c) {
        try { return new JSONArray(Store.prefs(c).getString("snoozes", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    static void saveSnoozes(Context c, JSONArray a) { Store.prefs(c).edit().putString("snoozes", a.toString()).apply(); }

    static void addSnooze(Context c, String id, String day, long at) {
        JSONArray a = snoozes(c);
        try { a.put(new JSONObject().put("id", id).put("day", day).put("at", at)); } catch (Exception ignored) {}
        saveSnoozes(c, a);
    }

    // ---------- the next wake-up ----------
    static void refresh(Context c) {
        updateWidgets(c);
        scheduleNext(c);
    }

    static void scheduleNext(Context c) {
        LocalDate today = LocalDate.now();
        int mins = nowMin();
        long nowMs = System.currentTimeMillis();
        Long best = null;
        boolean callNext = false;

        for (Store.Anchor a : Store.anchorsFor(c, today)) {
            for (int t : new int[]{a.from, a.to}) {
                if (t <= mins) continue;
                long at = at(today, t);
                boolean isCall = t == a.from && "call".equals(a.alert);
                if (best == null || at < best) { best = at; callNext = isCall; }
                else if (at == best && isCall) callNext = true;
            }
        }
        if (Desk.enabled(c)) {
            int df = Desk.from(c);
            long at = df > mins ? at(today, df) : at(today.plusDays(1), df);
            if (best == null || at < best) { best = at; callNext = true; }
        }
        JSONArray sn = snoozes(c);
        for (int i = 0; i < sn.length(); i++) {
            long at = sn.optJSONObject(i).optLong("at");
            if (at <= nowMs) at = nowMs + 2000;
            if (best == null || at < best) { best = at; callNext = true; }
        }
        long midnight = LocalDateTime.of(today.plusDays(1), LocalTime.MIDNIGHT).plusSeconds(5)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if (best == null || midnight < best) { best = midnight; callNext = false; }

        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, new Intent(c, TickReceiver.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean exactOk = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        try {
            if (exactOk && callNext) {
                PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(best, show), pi);
            } else if (exactOk) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, best, pi);
        }
    }

    static long at(LocalDate d, int mins) {
        return d.atStartOfDay().plusMinutes(mins).plusSeconds(1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    // ---------- what to do when we wake up ----------
    static void fire(Context c) {
        LocalDate today = LocalDate.now();
        String day = today.toString();
        int mins = nowMin();
        SharedPreferences p = Store.prefs(c);
        Set<String> sent = new HashSet<>();
        for (String k : p.getStringSet("sent", new HashSet<>())) if (k.startsWith(day)) sent.add(k);
        Set<String> done = Store.doneSet(c, day);

        for (Store.Anchor a : Store.anchorsFor(c, today)) {
            if ("none".equals(a.alert) || done.contains(a.id)) continue;
            if (a.from < mins - 3 || a.from > mins + 1) continue;
            String key = day + "|" + a.id + "|" + a.from;
            if (sent.contains(key)) continue;
            sent.add(key);
            if ("call".equals(a.alert)) ring(c, a.id, day); else gentle(c, a);
        }
        if (Desk.enabled(c)) {
            int df = Desk.from(c);
            String key = day + "|desk";
            if (df >= mins - 3 && df <= mins + 1 && !sent.contains(key)) { sent.add(key); Desk.wake(c); }
        }
        p.edit().putStringSet("sent", sent).apply();

        long nowMs = System.currentTimeMillis();
        JSONArray sn = snoozes(c), keep = new JSONArray();
        for (int i = 0; i < sn.length(); i++) {
            JSONObject o = sn.optJSONObject(i);
            if (o == null) continue;
            if (o.optLong("at") <= nowMs + 60_000) {
                String id = o.optString("id"), d = o.optString("day");
                if (TEST_ID.equals(id) || !Store.doneSet(c, d).contains(id)) ring(c, id, d);
            } else keep.put(o);
        }
        saveSnoozes(c, keep);
    }

    static int notifId(String id) { return ("call" + id).hashCode(); }

    static String title(Context c, String id, String day) {
        if (TEST_ID.equals(id)) return "Test call";
        Store.Anchor a = Store.find(c, day, id);
        return a != null ? a.name : "Anchor";
    }

    static String until(Context c, String id, String day) {
        if (TEST_ID.equals(id)) return "This is what your alerts will look like.";
        Store.Anchor a = Store.find(c, day, id);
        return a != null ? "Window open until " + Store.fmt(a.to, Store.clock24(c)) : "";
    }

    /** A call-style alert: rings and vibrates until you answer, and shows a full screen over the lock screen. */
    static void ring(Context c, String id, String day) {
        ensureChannels(c);
        String name = title(c, id, day), sub = until(c, id, day);
        Store.Anchor a = TEST_ID.equals(id) ? null : Store.find(c, day, id);
        int color = Store.color(a != null ? a.color : "orange");

        Intent call = new Intent(c, CallActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .putExtra("id", id).putExtra("day", day);
        PendingIntent full = PendingIntent.getActivity(c, notifId(id), call,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = new Notification.Builder(c, CH_CALL)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(color)
                .setContentTitle("It's time: " + name)
                .setContentText(sub)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .setOngoing(true)
                .setAutoCancel(false)
                .setTimeoutAfter(120_000)
                .addAction(action(c, id, day, ActionReceiver.DONE, "✓ Done", 10))
                .addAction(action(c, id, day, ActionReceiver.SNOOZE, "Snooze " + SNOOZE_MIN + " min", 11))
                .addAction(action(c, id, day, ActionReceiver.DISMISS, "I'm on it", 12));
        Notification n = b.build();
        n.flags |= Notification.FLAG_INSISTENT;
        try { c.getSystemService(NotificationManager.class).notify(notifId(id), n); } catch (SecurityException ignored) {}
    }

    static Notification.Action action(Context c, String id, String day, String what, String label, int code) {
        Intent i = new Intent(c, ActionReceiver.class).setAction(what).putExtra("id", id).putExtra("day", day);
        PendingIntent pi = PendingIntent.getBroadcast(c, code * 1000 + (notifId(id) & 0x3ff), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_stat), label, pi).build();
    }

    static void gentle(Context c, Store.Anchor a) {
        ensureChannels(c);
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CH_GENTLE)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(Store.color(a.color))
                .setContentTitle(a.name + " window is open")
                .setContentText("Any time until " + Store.fmt(a.to, Store.clock24(c)))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try { c.getSystemService(NotificationManager.class).notify(("g" + a.id).hashCode(), n); } catch (SecurityException ignored) {}
    }

    static void stopRing(Context c, String id) {
        c.getSystemService(NotificationManager.class).cancel(notifId(id));
    }

    static void markDone(Context c, String id, String day) {
        stopRing(c, id);
        if (!TEST_ID.equals(id)) Store.setDoneFlag(c, day, id, true);
        refresh(c);
    }

    static void snooze(Context c, String id, String day) {
        stopRing(c, id);
        addSnooze(c, id, day, System.currentTimeMillis() + SNOOZE_MIN * 60_000L);
        refresh(c);
    }

    static void dismiss(Context c, String id) {
        stopRing(c, id);
    }

    static void testCall(Context c) {
        addSnooze(c, TEST_ID, LocalDate.now().toString(), System.currentTimeMillis() + 10_000);
        scheduleNext(c);
    }

    // ---------- widget ----------
    static void updateWidgets(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, AnchorsWidget.class));
        if (ids == null || ids.length == 0) return;
        boolean h24 = Store.clock24(c);
        LocalDate today = LocalDate.now();
        String day = today.toString();
        int mins = nowMin();
        List<Store.Anchor> list = Store.anchorsFor(c, today);
        Set<String> done = Store.doneSet(c, day);

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        int[] rows = {R.id.row1, R.id.row2, R.id.row3, R.id.row4};
        int doneCount = 0;
        Store.Anchor open = null, next = null;
        for (Store.Anchor a : list) {
            if (done.contains(a.id)) doneCount++;
            else if (open == null && mins >= a.from && mins < a.to) open = a;
            else if (next == null && a.from > mins) next = a;
        }
        for (int i = 0; i < rows.length; i++) {
            if (i < list.size()) {
                Store.Anchor a = list.get(i);
                boolean isDone = done.contains(a.id);
                String mark = isDone ? "✓ " : (mins >= a.to ? "– " : (mins >= a.from ? "● " : "○ "));
                v.setViewVisibility(rows[i], View.VISIBLE);
                v.setTextViewText(rows[i], mark + a.name + "   " + Store.fmt(a.from, h24) + "–" + Store.fmt(a.to, h24));
                v.setTextColor(rows[i], isDone ? 0xff7d8896 : (a == open ? Store.color(a.color) : 0xffe8edf2));
            } else {
                v.setViewVisibility(rows[i], View.GONE);
            }
        }
        if (list.isEmpty()) {
            v.setViewVisibility(R.id.row1, View.VISIBLE);
            v.setTextViewText(R.id.row1, "No anchors today");
        }
        v.setTextViewText(R.id.count, list.isEmpty() ? "" : doneCount + "/" + list.size() + " done");
        String nextText;
        if (!list.isEmpty() && doneCount == list.size()) nextText = "All done today. Nice.";
        else if (open != null) nextText = open.name + " is open until " + Store.fmt(open.to, h24);
        else if (next != null) nextText = "Next: " + next.name + " opens " + Store.fmt(next.from, h24);
        else nextText = "";
        v.setTextViewText(R.id.next, nextText);

        Intent openApp = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, openApp, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (open != null) {
            v.setViewVisibility(R.id.done, View.VISIBLE);
            Intent d = new Intent(c, ActionReceiver.class).setAction(ActionReceiver.DONE).putExtra("id", open.id).putExtra("day", day);
            v.setOnClickPendingIntent(R.id.done, PendingIntent.getBroadcast(c, 2, d, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } else {
            v.setViewVisibility(R.id.done, View.GONE);
        }
        mgr.updateAppWidget(ids, v);
    }
}
