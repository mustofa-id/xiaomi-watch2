package id.mustofa.app.chime;

/**
 * Builds the two-beep chime waveform. Kept free of Android types so the shape
 * can be checked on the JVM.
 */
final class ChimeTone {

    static final int SAMPLE_RATE = 44_100;
    static final int BEEP_MILLIS = 180;
    static final int GAP_MILLIS = 140;
    static final int BEEP_COUNT = 2;
    static final double FREQUENCY_HZ = 1_850.0;
    static final double AMPLITUDE = 0.35;

    /** Extra time for AudioTrack release after the last sample. */
    static final long TOTAL_MILLIS = 700L;

    private static final int FADE_MILLIS = 5;

    private ChimeTone() {
    }

    static int frameCount() {
        int beepFrames = SAMPLE_RATE * BEEP_MILLIS / 1000;
        int gapFrames = SAMPLE_RATE * GAP_MILLIS / 1000;
        return BEEP_COUNT * beepFrames + (BEEP_COUNT - 1) * gapFrames;
    }

    static short[] generate() {
        int beepFrames = SAMPLE_RATE * BEEP_MILLIS / 1000;
        int gapFrames = SAMPLE_RATE * GAP_MILLIS / 1000;
        int fadeFrames = Math.max(1, SAMPLE_RATE * FADE_MILLIS / 1000);
        short[] pcm = new short[frameCount()];

        for (int beep = 0; beep < BEEP_COUNT; beep++) {
            int offset = beep * (beepFrames + gapFrames);
            for (int frame = 0; frame < beepFrames; frame++) {
                double envelope = 1.0;
                if (frame < fadeFrames) {
                    envelope = (double) frame / fadeFrames;
                } else if (frame >= beepFrames - fadeFrames) {
                    envelope = (double) (beepFrames - 1 - frame) / fadeFrames;
                }
                double sample = Math.sin(2.0 * Math.PI * FREQUENCY_HZ * frame / SAMPLE_RATE)
                        * AMPLITUDE
                        * envelope;
                pcm[offset + frame] = (short) Math.round(sample * Short.MAX_VALUE);
            }
        }
        return pcm;
    }
}
