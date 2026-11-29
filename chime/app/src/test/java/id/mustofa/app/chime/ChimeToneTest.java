package id.mustofa.app.chime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChimeToneTest {

    @Test
    public void frameCountCoversTwoBeepsAndOneGap() {
        int beepFrames = ChimeTone.SAMPLE_RATE * ChimeTone.BEEP_MILLIS / 1000;
        int gapFrames = ChimeTone.SAMPLE_RATE * ChimeTone.GAP_MILLIS / 1000;
        assertEquals(
                ChimeTone.BEEP_COUNT * beepFrames + (ChimeTone.BEEP_COUNT - 1) * gapFrames,
                ChimeTone.frameCount());
    }

    @Test
    public void waveformStartsAndEndsAtSilence() {
        short[] pcm = ChimeTone.generate();
        assertEquals(0, pcm[0]);
        assertEquals(0, pcm[pcm.length - 1]);
    }

    @Test
    public void gapBetweenBeepsIsSilent() {
        short[] pcm = ChimeTone.generate();
        int beepFrames = ChimeTone.SAMPLE_RATE * ChimeTone.BEEP_MILLIS / 1000;
        for (int frame = 0; frame < ChimeTone.SAMPLE_RATE * ChimeTone.GAP_MILLIS / 1000; frame++) {
            assertEquals(0, pcm[beepFrames + frame]);
        }
    }

    @Test
    public void secondBeepIsPresent() {
        short[] pcm = ChimeTone.generate();
        int beepFrames = ChimeTone.SAMPLE_RATE * ChimeTone.BEEP_MILLIS / 1000;
        int gapFrames = ChimeTone.SAMPLE_RATE * ChimeTone.GAP_MILLIS / 1000;
        int start = beepFrames + gapFrames;
        boolean hasSound = false;
        for (int frame = 0; frame < beepFrames && !hasSound; frame++) {
            hasSound = pcm[start + frame] != 0;
        }
        assertTrue(hasSound);
    }

    @Test
    public void amplitudeStaysWithinTheEnvelope() {
        short[] pcm = ChimeTone.generate();
        int limit = (int) Math.ceil(Short.MAX_VALUE * ChimeTone.AMPLITUDE) + 1;
        for (short sample : pcm) {
            assertTrue(Math.abs((int) sample) <= limit);
        }
    }
}
