package id.mustofa.app.chime;

import android.content.Context;
import android.content.SharedPreferences;

/** Persistent settings for the hourly chime. */
final class ChimePrefs {

    private static final String FILE = "chime";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_SOUND = "sound";
    private static final String KEY_VIBRATION = "vibration";
    private static final String KEY_QUIET_ENABLED = "quiet_enabled";
    private static final String KEY_QUIET_START = "quiet_start";
    private static final String KEY_QUIET_END = "quiet_end";
    private static final String KEY_NEXT_AT = "next_at";

    static final int DEFAULT_QUIET_START = 22 * 60;
    static final int DEFAULT_QUIET_END = 7 * 60;

    private final SharedPreferences prefs;

    ChimePrefs(Context context) {
        prefs = context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    boolean isEnabled() {
        return prefs.getBoolean(KEY_ENABLED, false);
    }

    void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    boolean isSoundEnabled() {
        return prefs.getBoolean(KEY_SOUND, true);
    }

    void setSoundEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply();
    }

    boolean isVibrationEnabled() {
        return prefs.getBoolean(KEY_VIBRATION, true);
    }

    void setVibrationEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VIBRATION, enabled).apply();
    }

    boolean isQuietEnabled() {
        return prefs.getBoolean(KEY_QUIET_ENABLED, true);
    }

    void setQuietEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_QUIET_ENABLED, enabled).apply();
    }

    int getQuietStart() {
        return prefs.getInt(KEY_QUIET_START, DEFAULT_QUIET_START);
    }

    void setQuietStart(int minuteOfDay) {
        prefs.edit().putInt(KEY_QUIET_START, minuteOfDay).apply();
    }

    int getQuietEnd() {
        return prefs.getInt(KEY_QUIET_END, DEFAULT_QUIET_END);
    }

    void setQuietEnd(int minuteOfDay) {
        prefs.edit().putInt(KEY_QUIET_END, minuteOfDay).apply();
    }

    long getNextAt() {
        return prefs.getLong(KEY_NEXT_AT, 0L);
    }

    void setNextAt(long epochMillis) {
        prefs.edit().putLong(KEY_NEXT_AT, epochMillis).apply();
    }
}
