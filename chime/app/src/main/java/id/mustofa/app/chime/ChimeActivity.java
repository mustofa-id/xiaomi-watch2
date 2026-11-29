package id.mustofa.app.chime;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Date;

/** Small settings screen: enable, sound, vibration, quiet hours, test. */
public class ChimeActivity extends Activity {

    private ChimePrefs prefs;
    private Switch enabledSwitch;
    private Switch soundSwitch;
    private Switch vibrationSwitch;
    private Switch quietSwitch;
    private Button quietStartButton;
    private Button quietEndButton;
    private TextView nextText;
    private boolean binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chime);
        prefs = new ChimePrefs(this);

        enabledSwitch = findViewById(R.id.switch_enabled);
        soundSwitch = findViewById(R.id.switch_sound);
        vibrationSwitch = findViewById(R.id.switch_vibration);
        quietSwitch = findViewById(R.id.switch_quiet);
        quietStartButton = findViewById(R.id.button_quiet_start);
        quietEndButton = findViewById(R.id.button_quiet_end);
        nextText = findViewById(R.id.text_next_clock);

        binding = true;
        enabledSwitch.setChecked(prefs.isEnabled());
        soundSwitch.setChecked(prefs.isSoundEnabled());
        vibrationSwitch.setChecked(prefs.isVibrationEnabled());
        quietSwitch.setChecked(prefs.isQuietEnabled());
        binding = false;

        enabledSwitch.setOnCheckedChangeListener((view, checked) -> {
            if (binding) {
                return;
            }
            prefs.setEnabled(checked);
            if (checked) {
                ChimeScheduler.scheduleNext(this);
            } else {
                ChimeScheduler.cancel(this);
            }
            refreshNext();
        });

        soundSwitch.setOnCheckedChangeListener((view, checked) -> {
            if (!binding) {
                prefs.setSoundEnabled(checked);
            }
        });

        vibrationSwitch.setOnCheckedChangeListener((view, checked) -> {
            if (!binding) {
                prefs.setVibrationEnabled(checked);
            }
        });

        quietSwitch.setOnCheckedChangeListener((view, checked) -> {
            if (!binding) {
                prefs.setQuietEnabled(checked);
                updateQuietButtons();
            }
        });

        quietStartButton.setOnClickListener(view -> pickQuietTime(true));
        quietEndButton.setOnClickListener(view -> pickQuietTime(false));

        Button testButton = findViewById(R.id.button_test);
        testButton.setOnClickListener(view -> ChimePlayer.play(
                this,
                prefs.isSoundEnabled(),
                prefs.isVibrationEnabled(),
                null));
        // Hidden end-to-end check: exercises the real alarm, receiver, and
        // rescheduling path instead of playing immediately.
        testButton.setOnLongClickListener(view -> {
            long at = System.currentTimeMillis() + 10_000L;
            ChimeScheduler.scheduleAt(this, at);
            Toast.makeText(this, R.string.test_scheduled, Toast.LENGTH_SHORT).show();
            refreshNext();
            return true;
        });

        updateQuietButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs.isEnabled() && prefs.getNextAt() <= System.currentTimeMillis()) {
            ChimeScheduler.scheduleNext(this);
        }
        refreshNext();
    }

    private void pickQuietTime(boolean start) {
        int minuteOfDay = start ? prefs.getQuietStart() : prefs.getQuietEnd();
        new TimePickerDialog(
                this,
                (view, hour, minute) -> {
                    int picked = hour * 60 + minute;
                    if (start) {
                        prefs.setQuietStart(picked);
                    } else {
                        prefs.setQuietEnd(picked);
                    }
                    updateQuietButtons();
                },
                minuteOfDay / 60,
                minuteOfDay % 60,
                DateFormat.is24HourFormat(this)).show();
    }

    private void updateQuietButtons() {
        boolean active = quietSwitch.isChecked();
        quietStartButton.setEnabled(active);
        quietEndButton.setEnabled(active);
        quietStartButton.setAlpha(active ? 1f : 0.4f);
        quietEndButton.setAlpha(active ? 1f : 0.4f);
        quietStartButton.setText(getString(
                R.string.quiet_from_value, formatMinute(prefs.getQuietStart())));
        quietEndButton.setText(getString(
                R.string.quiet_to_value, formatMinute(prefs.getQuietEnd())));
    }

    private String formatMinute(int minuteOfDay) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
        calendar.set(Calendar.MINUTE, minuteOfDay % 60);
        calendar.set(Calendar.SECOND, 0);
        return DateFormat.getTimeFormat(this).format(calendar.getTime());
    }

    private void refreshNext() {
        if (!prefs.isEnabled()) {
            nextText.setText(R.string.next_chime_off);
            return;
        }
        long nextAt = prefs.getNextAt();
        String time = nextAt > 0
                ? DateFormat.getTimeFormat(this).format(new Date(nextAt))
                : getString(R.string.next_chime_unknown);
        nextText.setText(getString(R.string.next_chime, time));
    }
}
