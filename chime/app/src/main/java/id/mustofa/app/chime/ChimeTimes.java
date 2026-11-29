package id.mustofa.app.chime;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Pure time helpers shared by the scheduler and the unit tests.
 */
final class ChimeTimes {

    /**
     * A small cushion used when rescheduling after a chime has fired. Without
     * it, a receiver running a few milliseconds before the top of the hour
     * would schedule the next chime for the same hour again.
     */
    static final long RESCHEDULE_GRACE_MILLIS = 5_000L;

    private ChimeTimes() {
    }

    /** The next top of the hour strictly after {@code nowMillis}. */
    static long nextHour(long nowMillis, ZoneId zone) {
        return Instant.ofEpochMilli(nowMillis)
                .atZone(zone)
                .truncatedTo(ChronoUnit.HOURS)
                .plusHours(1)
                .toInstant()
                .toEpochMilli();
    }

    /** The next top of the hour after a chime has just fired. */
    static long nextChime(long nowMillis, ZoneId zone) {
        return nextHour(nowMillis + RESCHEDULE_GRACE_MILLIS, zone);
    }

    /**
     * Whether {@code minuteOfDay} falls inside a quiet window that may wrap
     * past midnight. Equal start and end minutes disable the window.
     */
    static boolean isQuiet(int minuteOfDay, int startMinute, int endMinute) {
        if (startMinute == endMinute) {
            return false;
        }
        if (startMinute < endMinute) {
            return minuteOfDay >= startMinute && minuteOfDay < endMinute;
        }
        return minuteOfDay >= startMinute || minuteOfDay < endMinute;
    }
}
