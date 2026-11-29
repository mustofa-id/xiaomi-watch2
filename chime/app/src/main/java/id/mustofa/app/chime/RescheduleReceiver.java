package id.mustofa.app.chime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Re-arms the hourly alarm after a reboot, a clock or timezone change, or an
 * app update. AlarmManager alarms do not survive any of those events.
 */
public class RescheduleReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_TIME_CHANGED.equals(action)
                && !Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }

        ChimePrefs prefs = new ChimePrefs(context);
        if (prefs.isEnabled()) {
            ChimeScheduler.scheduleNext(context);
        } else {
            ChimeScheduler.cancel(context);
        }
    }
}
