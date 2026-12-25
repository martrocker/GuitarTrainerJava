package com.guitartrainer.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Tracks daily practice seconds with a 2-level habit goal:
 * - Minimum viable goal (2 min) to save the streak on busy days
 * - Configurable ideal goal (5 / 10 / 15 min)
 * Also persists the user's last practice session and personal clean BPM records.
 */
public final class PracticeTracker {

    public static final float MIN_GOAL_SEC = 120f; // 2 min saves the streak
    public static final float DEFAULT_GOAL_SEC = 600f; // 10 min default ideal goal

    private static final String PREFS = "gsat.practice.v1";
    private static final String STATE_PREFS = "gsat.state.v1";
    private static final String REC_PREFS = "gsat.records.v1";

    public static final class DayInfo {
        public final int dayOfMonth;
        public final float seconds;
        public final boolean completed;
        public final boolean saved;

        DayInfo(int dayOfMonth, float seconds, float goalSec) {
            this.dayOfMonth = dayOfMonth;
            this.seconds = seconds;
            this.completed = seconds >= goalSec;
            this.saved = seconds >= MIN_GOAL_SEC && seconds < goalSec;
        }
    }

    public static final class SavedSession {
        public String mode = "esc";
        public boolean hasChosenLevel = false;
        public int userLevel = 0; // 0=Principiante, 1=Intermedio, 2=Avanzado
        public boolean octave3Str = true;
        public boolean zoomFretboard = true;
        public int root = 9; // A
        public int scaleIdx = 17; // Pentatónica menor
        public int chordIdx = 0;
        public int styleIdx = 0;
        public int progIdx = 1;
        public String pracType = "tono";
        public boolean diatonicModeExercise = false;
        public int diatonicReps = 5;
        public int pos = 4;
        public int selS = 0;
        public int selJ = 0;
        public int area = 7;
        public int bpm = 60;
        public int sub = 1;
        public boolean guideOn = true;
        public boolean headphones = false;
        public boolean spanishNames = false;
        public boolean showFingers = false;
        public boolean kidsMode = false;
        public String timbre = "ac";
        public int goalMinutes = 10;
        public String theme = "modern"; // "modern" (default) or "marshall"
    }

    private final SharedPreferences prefs;
    private final SharedPreferences statePrefs;
    private final SharedPreferences recPrefs;
    private final SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    public PracticeTracker(Context context) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.statePrefs = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE);
        this.recPrefs = context.getSharedPreferences(REC_PREFS, Context.MODE_PRIVATE);
    }

    private String dateKey(Calendar cal) {
        return fmt.format(cal.getTime());
    }

    public float getGoalSec() {
        int mins = statePrefs.getInt("goalMinutes", 10);
        if (mins != 5 && mins != 10 && mins != 15) mins = 10;
        return mins * 60f;
    }

    public void setGoalMinutes(int mins) {
        if (mins != 5 && mins != 10 && mins != 15) mins = 10;
        statePrefs.edit().putInt("goalMinutes", mins).apply();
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

    /**
     * Streak stays alive on any day with at least MIN_GOAL_SEC (2 minutes).
     */
    public int getStreakDays() {
        Calendar d = Calendar.getInstance();
        if (prefs.getFloat(dateKey(d), 0f) < MIN_GOAL_SEC) {
            d.add(Calendar.DAY_OF_MONTH, -1);
        }
        int streak = 0;
        while (prefs.getFloat(dateKey(d), 0f) >= MIN_GOAL_SEC) {
            streak++;
            d.add(Calendar.DAY_OF_MONTH, -1);
        }
        return streak;
    }

    public List<DayInfo> getLast14Days() {
        float goal = getGoalSec();
        List<DayInfo> out = new ArrayList<>(14);
        Calendar now = Calendar.getInstance();
        for (int k = 13; k >= 0; k--) {
            Calendar x = (Calendar) now.clone();
            x.add(Calendar.DAY_OF_MONTH, -k);
            float sec = prefs.getFloat(dateKey(x), 0f);
            out.add(new DayInfo(x.get(Calendar.DAY_OF_MONTH), sec, goal));
        }
        return out;
    }

    public void resetAll() {
        prefs.edit().clear().apply();
    }

    public boolean hasSavedSession() {
        return statePrefs.getBoolean("hasSession", false);
    }

    public SavedSession loadSession() {
        SavedSession s = new SavedSession();
        s.mode = statePrefs.getString("mode", s.mode);
        s.hasChosenLevel = statePrefs.getBoolean("hasChosenLevel", false);
        s.userLevel = statePrefs.getInt("userLevel", s.userLevel);
        s.octave3Str = statePrefs.getBoolean("octave3Str", s.octave3Str);
        s.zoomFretboard = statePrefs.getBoolean("zoomFretboard", s.zoomFretboard);
        s.root = statePrefs.getInt("root", s.root);
        s.scaleIdx = statePrefs.getInt("scaleIdx", s.scaleIdx);
        s.chordIdx = statePrefs.getInt("chordIdx", s.chordIdx);
        s.styleIdx = statePrefs.getInt("styleIdx", s.styleIdx);
        s.progIdx = statePrefs.getInt("progIdx", s.progIdx);
        s.pracType = statePrefs.getString("pracType", s.pracType);
        s.diatonicModeExercise = statePrefs.getBoolean("diatonicModeExercise", false);
        s.diatonicReps = statePrefs.getInt("diatonicReps", 5);
        s.pos = statePrefs.getInt("pos", s.pos);
        s.selS = statePrefs.getInt("selS", s.selS);
        s.selJ = statePrefs.getInt("selJ", s.selJ);
        s.area = statePrefs.getInt("area", s.area);
        s.bpm = statePrefs.getInt("bpm", s.bpm);
        s.sub = statePrefs.getInt("sub", s.sub);
        s.guideOn = statePrefs.getBoolean("guideOn", s.guideOn);
        s.headphones = statePrefs.getBoolean("headphones", s.headphones);
        s.spanishNames = statePrefs.getBoolean("spanishNames", s.spanishNames);
        s.showFingers = statePrefs.getBoolean("showFingers", s.showFingers);
        s.kidsMode = statePrefs.getBoolean("kidsMode", false);
        s.timbre = statePrefs.getString("timbre", s.timbre);
        s.goalMinutes = statePrefs.getInt("goalMinutes", s.goalMinutes);
        s.theme = statePrefs.getString("theme", s.theme);
        return s;
    }

    public void saveSession(SavedSession s) {
        statePrefs.edit()
                .putBoolean("hasSession", true)
                .putString("mode", s.mode)
                .putBoolean("hasChosenLevel", s.hasChosenLevel)
                .putInt("userLevel", s.userLevel)
                .putBoolean("octave3Str", s.octave3Str)
                .putBoolean("zoomFretboard", s.zoomFretboard)
                .putInt("root", s.root)
                .putInt("scaleIdx", s.scaleIdx)
                .putInt("chordIdx", s.chordIdx)
                .putInt("styleIdx", s.styleIdx)
                .putInt("progIdx", s.progIdx)
                .putString("pracType", s.pracType)
                .putBoolean("diatonicModeExercise", s.diatonicModeExercise)
                .putInt("diatonicReps", s.diatonicReps)
                .putInt("pos", s.pos)
                .putInt("selS", s.selS)
                .putInt("selJ", s.selJ)
                .putInt("area", s.area)
                .putInt("bpm", s.bpm)
                .putInt("sub", s.sub)
                .putBoolean("guideOn", s.guideOn)
                .putBoolean("headphones", s.headphones)
                .putBoolean("spanishNames", s.spanishNames)
                .putBoolean("showFingers", s.showFingers)
                .putBoolean("kidsMode", s.kidsMode)
                .putString("timbre", s.timbre)
                .putInt("goalMinutes", s.goalMinutes)
                .putString("theme", s.theme)
                .apply();
    }

    public int getBestBpm(String key) {
        return recPrefs.getInt(key, 0);
    }

    public boolean recordBestBpm(String key, int bpm) {
        int prev = recPrefs.getInt(key, 0);
        if (bpm > prev) {
            recPrefs.edit().putInt(key, bpm).apply();
            return true;
        }
        return false;
    }

    public static String formatMMSS(float sec) {
        int s = Math.max(0, (int) Math.floor(sec));
        return (s / 60) + ":" + String.format(Locale.US, "%02d", s % 60);
    }
}
