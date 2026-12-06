package com.rightnow.anchors;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The full-screen "incoming call" for an anchor. */
public class CallActivity extends Activity {
    static final String CLOSE = "com.rightnow.anchors.CLOSE_CALL";
    private String id, day;

    private final BroadcastReceiver closer = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        IntentFilter f = new IntentFilter(CLOSE);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(closer, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(closer, f);
        show(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        show(i);
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(closer); } catch (Exception ignored) {}
        super.onDestroy();
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void show(Intent i) {
        id = i.getStringExtra("id");
        day = i.getStringExtra("day");
        if (id == null || day == null) { finish(); return; }
        String name = Alerts.title(this, id, day);
        String sub = Alerts.until(this, id, day);
        Store.Anchor a = Alerts.TEST_ID.equals(id) ? null : Store.find(this, day, id);
        int accent = Store.color(a != null ? a.color : "orange");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(28), dp(72), dp(28), dp(40));
        root.setBackgroundColor(Color.parseColor("#101820"));

        TextView eyebrow = new TextView(this);
        eyebrow.setText("ANCHORS IS CALLING");
        eyebrow.setTextColor(accent);
        eyebrow.setTextSize(13);
        eyebrow.setLetterSpacing(0.16f);
        eyebrow.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(eyebrow);

        View ring = new View(this);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(accent);
        ring.setBackground(circle);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(110), dp(110));
        rp.topMargin = dp(40);
        rp.bottomMargin = dp(28);
        root.addView(ring, rp);
        ring.animate().scaleX(1.12f).scaleY(1.12f).setDuration(700).withEndAction(new Runnable() {
            boolean up = false;
            @Override public void run() {
                ring.animate().scaleX(up ? 1.12f : 1f).scaleY(up ? 1.12f : 1f).setDuration(700).withEndAction(this);
                up = !up;
            }
        });

        TextView title = new TextView(this);
        title.setText(name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(40);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextColor(Color.parseColor("#b4bfcb"));
        s.setTextSize(17);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, dp(8), 0, 0);
        root.addView(s);

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        root.addView(button("I'm on it", accent, Color.WHITE, v -> { Alerts.dismiss(this, id); finish(); }));
        root.addView(button("Snooze " + Alerts.SNOOZE_MIN + " min", Color.parseColor("#2a3541"), Color.WHITE, v -> { Alerts.snooze(this, id, day); finish(); }));
        root.addView(button("Already done ✓", Color.TRANSPARENT, Color.parseColor("#b4bfcb"), v -> { Alerts.markDone(this, id, day); finish(); }));

        setContentView(root);
    }

    private Button button(String text, int bg, int fg, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(18);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(fg);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(18));
        btn.setBackground(g);
        btn.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58));
        p.topMargin = dp(12);
        btn.setLayoutParams(p);
        return btn;
    }

    @Override
    public void onBackPressed() {
        Alerts.dismiss(this, id);
        finish();
    }
}
