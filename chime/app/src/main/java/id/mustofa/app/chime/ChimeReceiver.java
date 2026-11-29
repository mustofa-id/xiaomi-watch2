package id.mustofa.app.chime;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.util.Log;

import java.time.ZonedDateTime;

/**
 * Fires at the top of the hour, plays the chime when appropriate, and always
 * schedules the following hour. No wakelock is needed: the receiver runs while
 * the alarm holds a wakeup for the short playback.
 */
public class ChimeReceiver extends BroadcastReceiver {

    private static final String TAG = "Chime";

    @Override
    public void onReceive(Context context, Intent intent) {
        ChimePrefs prefs = new ChimePrefs(context);
        if (!prefs.isEnabled()) {
            return;
        }

        PendingResult pending = goAsync();
        try {
            String skipReason = skipReason(context, prefs);
            if (skipReason == null) {
                Log.i(TAG, "Chime fired: sound=" + prefs.isSoundEnabled()
                        + ", vibration=" + prefs.isVibrationEnabled());
                ChimePlayer.play(
                        context,
                        prefs.isSoundEnabled(),
                        prefs.isVibrationEnabled(),
                        pending::finish);
            } else {
                Log.i(TAG, "Chime skipped: " + skipReason);
                pending.finish();
            }
        } finally {
            ChimeScheduler.scheduleAfterChime(context);
        }
    }

    private static String skipReason(Context context, ChimePrefs prefs) {
        if (isInterrupted(context)) {
            return "interrupted";
        }
        AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio != null && audio.getRingerMode() == AudioManager.RINGER_MODE_SILENT) {
            return "silent";
        }
        if (inQuietHours(prefs)) {
            return "quiet";
        }
        return null;
    }

    private static boolean inQuietHours(ChimePrefs prefs) {
        if (!prefs.isQuietEnabled()) {
            return false;
        }
        ZonedDateTime now = ZonedDateTime.now();
        int minuteOfDay = now.getHour() * 60 + now.getMinute();
        return ChimeTimes.isQuiet(minuteOfDay, prefs.getQuietStart(), prefs.getQuietEnd());
    }

    /** True while Do Not Disturb, bedtime mode, or a similar filter is active. */
    private static boolean isInterrupted(Context context) {
        NotificationManager notifications = context.getSystemService(NotificationManager.class);
        return notifications != null
                && notifications.getCurrentInterruptionFilter()
                != NotificationManager.INTERRUPTION_FILTER_ALL;
    }
}
