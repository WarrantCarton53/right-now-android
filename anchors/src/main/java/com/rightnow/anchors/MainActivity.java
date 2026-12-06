package com.rightnow.anchors;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int REQ_SAVE = 10, REQ_PICK = 11, REQ_NOTIF = 12;
    private WebView web;
    private ValueCallback<Uri[]> pickCallback;
    private String pendingText;
    private long lastCheck = 0;
    private String updateUrl = null;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pickCallback != null) pickCallback.onReceiveValue(null);
                pickCallback = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                try { startActivityForResult(i, REQ_PICK); } catch (Exception e) { pickCallback = null; return false; }
                return true;
            }
        });
        web.loadUrl("file:///android_asset/index.html");

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        Alerts.ensureChannels(this);
        Alerts.refresh(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.anRefresh&&anRefresh()", null);
        Alerts.refresh(this);
        long now = System.currentTimeMillis();
        if (now - lastCheck > 3600_000L) { lastCheck = now; runCheck(false); }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (web != null) web.evaluateJavascript("window.anRefresh&&anRefresh()", null);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.anBack?anBack():false", v -> { if (!"true".equals(v)) finish(); });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK) {
            if (pickCallback != null) pickCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            pickCallback = null;
        } else if (req == REQ_SAVE) {
            if (res == RESULT_OK && data != null && data.getData() != null && pendingText != null) {
                try (OutputStream o = getContentResolver().openOutputStream(data.getData())) {
                    o.write(pendingText.getBytes(StandardCharsets.UTF_8));
                    Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Couldn't save the file", Toast.LENGTH_LONG).show();
                }
            }
            pendingText = null;
        }
    }

    private static String q(String s) { return JSONObject.quote(s); }

    private void js(String code) { if (web != null) web.evaluateJavascript(code, null); }

    private void runCheck(boolean manual) {
        long mine = Updater.installedVersion(this);
        Updater.check((latest, url, err) -> runOnUiThread(() -> {
            if (err != null) { if (manual) js("window.anUpdate&&anUpdate(" + q(err) + ",false)"); }
            else if (latest > mine) { updateUrl = url; js("window.anUpdate&&anUpdate(" + q("Version " + latest + " is ready (you have " + mine + ").") + ",true)"); }
            else if (manual) js("window.anUpdate&&anUpdate(" + q("You have the newest version (" + mine + ").") + ",false)");
        }));
    }

    private boolean notifOk() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false;
        return getSystemService(NotificationManager.class).areNotificationsEnabled();
    }

    class Bridge {
        @JavascriptInterface public String getState() { return Store.getState(MainActivity.this); }
        @JavascriptInterface public void saveState(String json) { Store.saveState(MainActivity.this, json); Alerts.refresh(MainActivity.this); }
        @JavascriptInterface public String getDone(String day) { return Store.getDone(MainActivity.this, day); }
        @JavascriptInterface public void setDone(String day, String json) {
            Store.setDone(MainActivity.this, day, json);
            Alerts.updateWidgets(MainActivity.this);
        }
        @JavascriptInterface public void openDesk() {
            runOnUiThread(() -> startActivity(new Intent(MainActivity.this, DeskActivity.class)));
        }
        @JavascriptInterface public boolean charging() { return Desk.charging(MainActivity.this); }
        @JavascriptInterface public void testCall() { Alerts.testCall(MainActivity.this); }

        @JavascriptInterface public String perms() {
            try {
                AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                NotificationManager nm = getSystemService(NotificationManager.class);
                return new JSONObject()
                        .put("notif", notifOk())
                        .put("call", Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent())
                        .put("exact", Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                        .put("battery", pm.isIgnoringBatteryOptimizations(getPackageName()))
                        .toString();
            } catch (Exception e) { return "{}"; }
        }

        @JavascriptInterface public void openSetting(String which) {
            runOnUiThread(() -> {
                Intent i;
                Uri pkg = Uri.parse("package:" + getPackageName());
                switch (which) {
                    case "notif":
                        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
                            return;
                        }
                        i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                        break;
                    case "call":
                        i = Build.VERSION.SDK_INT >= 34 ? new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)
                                : new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                        break;
                    case "exact":
                        i = Build.VERSION.SDK_INT >= 31 ? new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
                                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg);
                        break;
                    case "battery":
                        i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg);
                        break;
                    case "sound":
                        i = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                                .putExtra(Settings.EXTRA_CHANNEL_ID, Alerts.CH_CALL);
                        break;
                    default:
                        i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg);
                }
                try { startActivity(i); }
                catch (Exception e) {
                    try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)); } catch (Exception ignored) {}
                }
            });
        }

        @JavascriptInterface public void saveFile(String name, String text, String mime) {
            runOnUiThread(() -> {
                pendingText = text;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(mime == null || mime.isEmpty() ? "application/json" : mime)
                        .putExtra(Intent.EXTRA_TITLE, name);
                try { startActivityForResult(i, REQ_SAVE); } catch (Exception e) { pendingText = null; }
            });
        }

        @JavascriptInterface public String appVersion() { return String.valueOf(Updater.installedVersion(MainActivity.this)); }
        @JavascriptInterface public void checkUpdate() { runOnUiThread(() -> runCheck(true)); }
        @JavascriptInterface public void installUpdate() {
            runOnUiThread(() -> {
                if (updateUrl == null) { runCheck(true); return; }
                if (Updater.needsPermission(MainActivity.this)) {
                    js("window.anUpdate&&anUpdate(" + q("Turn on \"Allow from this source\" for Anchors, then come back and tap Update again.") + ",true)");
                    Updater.openPermission(MainActivity.this);
                    return;
                }
                js("window.anUpdate&&anUpdate(" + q("Downloading the update…") + ",false)");
                Updater.install(MainActivity.this, updateUrl, (a, b2, err) -> runOnUiThread(() -> {
                    if (err != null) js("window.anUpdate&&anUpdate(" + q(err) + ",true)");
                }));
            });
        }
    }
}
