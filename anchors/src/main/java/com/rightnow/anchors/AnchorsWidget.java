package com.rightnow.anchors;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

public class AnchorsWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Alerts.refresh(c); }

    @Override
    public void onEnabled(Context c) { Alerts.refresh(c); }
}
