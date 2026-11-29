package id.mustofa.app.chime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;

public class ChimeTimesTest {

    private static final ZoneId UTC = ZoneId.of("UTC");

    private static long millis(String isoLocal, ZoneId zone) {
        return ZonedDateTime.parse(isoLocal).withZoneSameInstant(zone)
                .toInstant().toEpochMilli();
    }

    @Test
    public void nextHourMovesToTheTopOfTheNextHour() {
        long now = millis("2026-11-29T10:25:30Z", UTC);
        assertEquals(
                millis("2026-11-29T11:00:00Z", UTC),
                ChimeTimes.nextHour(now, UTC));
    }

    @Test
    public void nextHourFromExactBoundarySkipsOneHour() {
        long now = millis("2026-11-29T10:00:00Z", UTC);
        assertEquals(
                millis("2026-11-29T11:00:00Z", UTC),
                ChimeTimes.nextHour(now, UTC));
    }

    @Test
    public void nextHourJustBeforeBoundaryUsesThatBoundary() {
        long now = millis("2026-11-29T10:59:58.900Z", UTC);
        assertEquals(
                millis("2026-11-29T11:00:00Z", UTC),
                ChimeTimes.nextHour(now, UTC));
    }

    @Test
    public void nextChimeAfterFiringSchedulesTheFollowingHour() {
        long fired = millis("2026-11-29T10:00:00.200Z", UTC);
        assertEquals(
                millis("2026-11-29T11:00:00Z", UTC),
                ChimeTimes.nextChime(fired, UTC));
    }

    @Test
    public void nextChimeGraceAvoidsDuplicatingAnLateWakeup() {
        long late = millis("2026-11-29T10:59:58Z", UTC);
        assertEquals(
                millis("2026-11-29T12:00:00Z", UTC),
                ChimeTimes.nextChime(late, UTC));
    }

    @Test
    public void nextHourHandlesSpringForwardGap() {
        ZoneId newYork = ZoneId.of("America/New_York");
        long beforeGap = millis("2026-03-08T01:30:00-05:00", newYork);
        assertEquals(
                millis("2026-03-08T03:00:00-04:00", newYork),
                ChimeTimes.nextHour(beforeGap, newYork));
    }

    @Test
    public void quietWindowWrapsPastMidnight() {
        int start = 22 * 60;
        int end = 7 * 60;
        assertTrue(ChimeTimes.isQuiet(22 * 60, start, end));
        assertTrue(ChimeTimes.isQuiet(23 * 60 + 59, start, end));
        assertTrue(ChimeTimes.isQuiet(0, start, end));
        assertTrue(ChimeTimes.isQuiet(6 * 60 + 59, start, end));
        assertFalse(ChimeTimes.isQuiet(7 * 60, start, end));
        assertFalse(ChimeTimes.isQuiet(21 * 60 + 59, start, end));
    }

    @Test
    public void quietWindowCanStayWithinOneDay() {
        assertTrue(ChimeTimes.isQuiet(12 * 60, 12 * 60, 14 * 60));
        assertTrue(ChimeTimes.isQuiet(13 * 60 + 59, 12 * 60, 14 * 60));
        assertFalse(ChimeTimes.isQuiet(14 * 60, 12 * 60, 14 * 60));
        assertFalse(ChimeTimes.isQuiet(11 * 60 + 59, 12 * 60, 14 * 60));
    }

    @Test
    public void equalBoundsDisableQuietWindow() {
        assertFalse(ChimeTimes.isQuiet(22 * 60, 0, 0));
    }
}
