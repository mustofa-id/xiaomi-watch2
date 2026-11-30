package id.mustofa.app.chime;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;

/**
 * Plays the generated two-beep chime through the alarm stream and an optional
 * vibration pattern. The caller receives {@code onDone} once the sound and
 * vibration have finished so a receiver can keep its process alive.
 */
final class ChimePlayer {

    private static final String TAG = "Chime";
    private static final short[] TONE = ChimeTone.generate();
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    private ChimePlayer() {
    }

    static void play(Context context, boolean sound, boolean vibration, Runnable onDone) {
        Runnable finished = onDone == null ? () -> { } : onDone;

        if (vibration) {
            vibrate(context);
        }

        if (sound && !playTone(TONE)) {
            playFallbackTone();
        }

        if (sound || vibration) {
            HANDLER.postDelayed(finished, ChimeTone.TOTAL_MILLIS);
        } else {
            finished.run();
        }
    }

    private static boolean playTone(short[] pcm) {
        AudioTrack track = null;
        try {
            int minBuffer = AudioTrack.getMinBufferSize(
                    ChimeTone.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(ChimeTone.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(Math.max(minBuffer, ChimeTone.SAMPLE_RATE / 10))
                    .build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                track.release();
                return false;
            }

            AudioTrack playing = track;
            Thread writer = new Thread(() -> {
                int offset = 0;
                while (offset < pcm.length) {
                    int written = playing.write(
                            pcm, offset, pcm.length - offset, AudioTrack.WRITE_BLOCKING);
                    if (written <= 0) {
                        return;
                    }
                    offset += written;
                }
            }, "chime-tone");
            writer.start();
            track.play();
            HANDLER.postDelayed(track::release, ChimeTone.TOTAL_MILLIS);
            Log.i(TAG, "Playing generated tone");
            return true;
        } catch (RuntimeException unavailable) {
            Log.w(TAG, "Generated tone unavailable", unavailable);
            if (track != null) {
                track.release();
            }
            return false;
        }
    }

    /** System acknowledgement beep in case AudioTrack cannot start. */
    private static void playFallbackTone() {
        ToneGenerator generator;
        try {
            generator = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
        } catch (RuntimeException unavailable) {
            Log.w(TAG, "Fallback tone unavailable", unavailable);
            return;
        }
        Log.i(TAG, "Playing fallback tone");
        generator.startTone(ToneGenerator.TONE_PROP_ACK, ChimeTone.BEEP_MILLIS);
        HANDLER.postDelayed(
                () -> generator.startTone(ToneGenerator.TONE_PROP_ACK, ChimeTone.BEEP_MILLIS),
                ChimeTone.BEEP_MILLIS + ChimeTone.GAP_MILLIS);
        HANDLER.postDelayed(generator::release, ChimeTone.TOTAL_MILLIS);
    }

    private static void vibrate(Context context) {
        VibratorManager manager = context.getSystemService(VibratorManager.class);
        Vibrator vibrator = manager != null
                ? manager.getDefaultVibrator()
                : context.getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        VibrationEffect effect = VibrationEffect.createWaveform(
                new long[]{0L, 120L, 100L, 120L}, -1);
        vibrator.vibrate(effect);
    }
}
