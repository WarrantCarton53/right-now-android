package com.rightnow.anchors;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

/** Full-screen Desk mode: on during your hours while charging, dark and asleep the rest of the time. */
public class DeskActivity extends Activity {
    private WebView web;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Boolean lastAwake = null;

    private final Runnable tick = new Runnable() {
        @Override public void run() { apply(); h.postDelayed(this, 30_000); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setTextZoom(100);
        web.setBackgroundColor(0xff0b1015);
        web.addJavascriptInterface(new DeskBridge(), "Android");
        web.loadUrl("file:///android_asset/index.html#desk");
        Desk.clearWakeNotice(this);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        Desk.clearWakeNotice(this);
        lastAwake = null;
        apply();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideBars();
        lastAwake = null;
        h.removeCallbacks(tick);
        h.post(tick);
        if (web != null) web.evaluateJavascript("window.anRefresh&&anRefresh()", null);
    }

    @Override
    protected void onPause() {
        h.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) hideBars();
    }

    private void hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    /** Daytime + charging: keep the screen on. Otherwise let the phone sleep, and go dark at night. */
    private void apply() {
        boolean hours = Desk.inHours(this), plugged = Desk.charging(this);
        boolean awake = hours && plugged;
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        if (awake) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            lp.screenBrightness = hours ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : 0.02f;
        }
        getWindow().setAttributes(lp);
        if (lastAwake == null || lastAwake != awake) {
            lastAwake = awake;
            if (web != null) web.evaluateJavascript("window.anDesk&&anDesk(" + hours + "," + plugged + ")", null);
        }
    }

    class DeskBridge {
        @JavascriptInterface public String getState() { return Store.getState(DeskActivity.this); }
        @JavascriptInterface public void saveState(String json) { Store.saveState(DeskActivity.this, json); Alerts.refresh(DeskActivity.this); }
        @JavascriptInterface public String getDone(String day) { return Store.getDone(DeskActivity.this, day); }
        @JavascriptInterface public void setDone(String day, String json) {
            Store.setDone(DeskActivity.this, day, json);
            Alerts.updateWidgets(DeskActivity.this);
        }
        @JavascriptInterface public boolean charging() { return Desk.charging(DeskActivity.this); }
        @JavascriptInterface public void exitDesk() { runOnUiThread(DeskActivity.this::finish); }
    }
}
