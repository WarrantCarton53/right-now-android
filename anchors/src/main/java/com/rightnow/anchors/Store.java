package com.rightnow.anchors;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Keeps your anchors on the phone and answers "what's open right now?". */
public final class Store {
    private Store() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("anchors", Context.MODE_PRIVATE);
    }

    static String getState(Context c) { return prefs(c).getString("state", ""); }
    static void saveState(Context c, String json) { prefs(c).edit().putString("state", json).apply(); }
    static String getDone(Context c, String day) { return prefs(c).getString("done-" + day, "[]"); }
    static void setDone(Context c, String day, String json) { prefs(c).edit().putString("done-" + day, json).apply(); }

    static Set<String> doneSet(Context c, String day) {
        Set<String> out = new HashSet<>();
        try {
            JSONArray a = new JSONArray(getDone(c, day));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Exception ignored) {}
        return out;
    }

    static void setDoneFlag(Context c, String day, String id, boolean on) {
        Set<String> s = doneSet(c, day);
        if (on) s.add(id); else s.remove(id);
        JSONArray a = new JSONArray();
        for (String x : s) a.put(x);
        setDone(c, day, a.toString());
    }

    static final class Anchor {
        String id, name, color, alert;
        int from, to;
    }

    static int toMin(String t) {
        String[] p = t.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    static boolean clock24(Context c) {
        try { return "24".equals(new JSONObject(getState(c)).getJSONObject("settings").optString("clock")); }
        catch (Exception e) { return false; }
    }

    static String fmt(int mins, boolean h24) {
        int h = (mins / 60) % 24, m = mins % 60;
        if (h24) return String.format("%02d:%02d", h, m);
        return String.format("%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h >= 12 ? "PM" : "AM");
    }

    static List<Anchor> anchorsFor(Context c, LocalDate d) {
        List<Anchor> out = new ArrayList<>();
        try {
            JSONArray groups = new JSONObject(getState(c)).getJSONArray("groups");
            int day = d.getDayOfWeek().getValue() % 7; // Sunday = 0
            for (int i = 0; i < groups.length(); i++) {
                JSONObject g = groups.getJSONObject(i);
                JSONArray days = g.optJSONArray("days");
                boolean match = false;
                if (days != null) for (int k = 0; k < days.length(); k++) if (days.optInt(k, -1) == day) match = true;
                if (!match) continue;
                JSONArray list = g.getJSONArray("anchors");
                for (int j = 0; j < list.length(); j++) {
                    JSONObject o = list.getJSONObject(j);
                    Anchor a = new Anchor();
                    a.id = o.optString("id");
                    a.name = o.optString("name");
                    a.color = o.optString("color", "orange");
                    a.alert = o.optString("alert", "none");
                    a.from = toMin(o.getString("from"));
                    a.to = toMin(o.getString("to"));
                    out.add(a);
                }
                break;
            }
        } catch (Exception ignored) {}
        Collections.sort(out, (a, b) -> Integer.compare(a.from, b.from));
        return out;
    }

    static Anchor find(Context c, String day, String id) {
        try {
            for (Anchor a : anchorsFor(c, LocalDate.parse(day))) if (a.id.equals(id)) return a;
        } catch (Exception ignored) {}
        return null;
    }

    static int color(String name) {
        switch (name == null ? "" : name) {
            case "gray": return Color.parseColor("#8d99a8");
            case "blue": return Color.parseColor("#5b8def");
            case "teal": return Color.parseColor("#22a597");
            case "purple": return Color.parseColor("#9a6ff0");
            case "red": return Color.parseColor("#e5534b");
            case "green": return Color.parseColor("#3fae6a");
            case "indigo": return Color.parseColor("#6f7ccf");
            case "pink": return Color.parseColor("#e06c9f");
            default: return Color.parseColor("#e0703a");
        }
    }
}
