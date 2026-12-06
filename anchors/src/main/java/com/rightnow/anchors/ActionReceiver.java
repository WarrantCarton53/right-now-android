package com.rightnow.anchors;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Buttons on the call alert and the widget. */
public class ActionReceiver extends BroadcastReceiver {
    static final String DONE = "com.rightnow.anchors.DONE";
    static final String SNOOZE = "com.rightnow.anchors.SNOOZE";
    static final String DISMISS = "com.rightnow.anchors.DISMISS";

    @Override
    public void onReceive(Context c, Intent i) {
        String id = i.getStringExtra("id"), day = i.getStringExtra("day");
        if (id == null || day == null) return;
        String a = i.getAction();
        if (DONE.equals(a)) Alerts.markDone(c, id, day);
        else if (SNOOZE.equals(a)) Alerts.snooze(c, id, day);
        else Alerts.dismiss(c, id);
        c.sendBroadcast(new Intent(CallActivity.CLOSE).setPackage(c.getPackageName()));
    }
}
