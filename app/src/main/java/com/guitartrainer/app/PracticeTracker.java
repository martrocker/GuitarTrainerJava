package com.guitartrainer.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Tracks daily practice seconds, 15-minute goal, streak, and 14-day history using SharedPreferences.
 */
public final class PracticeTracker {

    public static final float GOAL_SEC = 900f;
    private static final String PREFS = "gsat.practice.v1";

    public static final class DayInfo {
        public final int dayOfMonth;
        public final float seconds;
        public final boolean completed;
        public final boolean partial;

        DayInfo(int dayOfMonth, float seconds) {
            this.dayOfMonth = dayOfMonth;
            this.seconds = seconds;
            this.completed = seconds >= GOAL_SEC;
            this.partial = seconds > 0f && seconds < GOAL_SEC;
        }
    }

    private final SharedPreferences prefs;
    private final SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    public PracticeTracker(Context context) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private String dateKey(Calendar cal) {
        return fmt.format(cal.getTime());
    }

    public float getTodaySeconds() {
        return prefs.getFloat(dateKey(Calendar.getInstance()), 0f);
    }

    public void addSeconds(float dt) {
        if (dt <= 0f) return;
        String key = dateKey(Calendar.getInstance());
        float cur = prefs.getFloat(key, 0f);
        prefs.edit().putFloat(key, cur + dt).apply();
    }

    public int getStreakDays() {
        Calendar d = Calendar.getInstance();
        if (prefs.getFloat(dateKey(d), 0f) < GOAL_SEC) {
            d.add(Calendar.DAY_OF_MONTH, -1);
        }
        int streak = 0;
        while (prefs.getFloat(dateKey(d), 0f) >= GOAL_SEC) {
            streak++;
            d.add(Calendar.DAY_OF_MONTH, -1);
        }
        return streak;
    }

    public List<DayInfo> getLast14Days() {
        List<DayInfo> out = new ArrayList<>(14);
        Calendar now = Calendar.getInstance();
        for (int k = 13; k >= 0; k--) {
            Calendar x = (Calendar) now.clone();
            x.add(Calendar.DAY_OF_MONTH, -k);
            float sec = prefs.getFloat(dateKey(x), 0f);
            out.add(new DayInfo(x.get(Calendar.DAY_OF_MONTH), sec));
        }
        return out;
    }

    public void resetAll() {
        prefs.edit().clear().apply();
    }

    public static String formatMMSS(float sec) {
        int s = Math.max(0, (int) Math.floor(sec));
        return (s / 60) + ":" + String.format(Locale.US, "%02d", s % 60);
    }
}
