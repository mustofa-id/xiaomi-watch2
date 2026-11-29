package id.mustofa.app.chime;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.time.ZoneId;

/**
 * Keeps exactly one chime alarm pending. No service, polling, or wakelock is
 * involved: AlarmManager wakes the receiver at the top of each hour.
 */
final class ChimeScheduler {

    private static final String TAG = "Chime";
    static final String ACTION_CHIME = "id.mustofa.app.chime.CHIME";
    private static final int REQUEST_CODE = 1001;

    private ChimeScheduler() {
    }

    private static AlarmManager alarmManager(Context context) {
        return context.getSystemService(AlarmManager.class);
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, ChimeReceiver.class).setAction(ACTION_CHIME);
        return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Schedules the next top of the hour and remembers when it will fire. */
    static long scheduleNext(Context context) {
        long at = ChimeTimes.nextHour(System.currentTimeMillis(), ZoneId.systemDefault());
        return scheduleAt(context, at);
    }

    /** Schedules after a chime has fired, tolerating early receiver wakeups. */
    static long scheduleAfterChime(Context context) {
        long at = ChimeTimes.nextChime(System.currentTimeMillis(), ZoneId.systemDefault());
        return scheduleAt(context, at);
    }

    /** Schedules a one-off alarm; used by the chime receiver and tests. */
    @SuppressLint("MissingPermission") // Guarded by canScheduleExactAlarms and USE_EXACT_ALARM.
    static long scheduleAt(Context context, long epochMillis) {
        AlarmManager manager = alarmManager(context);
        PendingIntent operation = pendingIntent(context);
        boolean exact = false;
        try {
            if (manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, epochMillis, operation);
                exact = true;
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, epochMillis, operation);
            }
        } catch (SecurityException exactAlarmDenied) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, epochMillis, operation);
        }
        Log.i(TAG, "Scheduled chime at " + epochMillis + " (exact=" + exact + ")");
        new ChimePrefs(context).setNextAt(epochMillis);
        return epochMillis;
    }

    static void cancel(Context context) {
        alarmManager(context).cancel(pendingIntent(context));
        new ChimePrefs(context).setNextAt(0L);
    }
}
