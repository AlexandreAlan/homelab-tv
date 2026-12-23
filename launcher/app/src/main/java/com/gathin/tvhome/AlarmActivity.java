package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * The alarm screen AlarmReceiver starts: wakes the TV, shows the time and loops an alarm sound
 * until "+5 minutos" (snooze) or "Desligar" is picked - both reachable with D-pad up/down and OK,
 * no need to aim.
 */
public class AlarmActivity extends Activity {
    private static final int ACCENT = Color.parseColor("#E63946");

    private ToneGenerator toneGenerator;
    private PowerManager.WakeLock wakeLock;
    private ClockScene scene;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable soundLoop = this::loopAlarmSound;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = pm.newWakeLock(
                PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                "gathin:alarm");
        wakeLock.acquire(15 * 60 * 1000L); // safety timeout, in case neither button is ever pressed

        setContentView(R.layout.dream_clock);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE);
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);

        // This TV's alarm stream defaults to near-silent (1 out of 7) - force it up so the alarm is
        // actually audible, regardless of whatever the system volume was left at.
        AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        audio.setStreamVolume(AudioManager.STREAM_ALARM,
                audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);

        addSnoozeDismissButtons();
        loopAlarmSound();
    }

    private void addSnoozeDismissButtons() {
        ViewGroup root = findViewById(android.R.id.content);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams rowParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        rowParams.bottomMargin = 120;

        Button snoozeBtn = alarmButton("+5 minutos", v -> snooze());
        row.addView(snoozeBtn);
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(40, 1));
        row.addView(gap);
        row.addView(alarmButton("Desligar", v -> dismiss()));

        root.addView(row, rowParams);
        snoozeBtn.requestFocus();
    }

    private Button alarmButton(String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(20);
        b.setPadding(50, 30, 50, 30);
        b.setOnClickListener(listener);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setOnFocusChangeListener((v, hasFocus) -> styleAlarmButton(b, hasFocus));
        styleAlarmButton(b, false);
        return b;
    }

    private void styleAlarmButton(Button b, boolean hasFocus) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(ACCENT);
        d.setCornerRadius(16);
        if (hasFocus) d.setStroke(8, Color.WHITE);
        b.setBackground(d);
    }

    @Override
    protected void onResume() {
        super.onResume();
        scene.start();
    }

    /** Synthesized beeps instead of RingtoneManager: this TV's firmware ships with no ringtone/alarm
     * media files at all (/system/media/audio/alarms doesn't even exist), so the system ringtone APIs
     * silently have nothing to play. ToneGenerator works on any device since it generates the tone
     * itself. Re-triggers every couple seconds until dismiss()/snooze(). */
    private void loopAlarmSound() {
        try {
            if (toneGenerator == null) {
                toneGenerator = new ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME);
            }
            toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500);
        } catch (Exception ignored) {
        }
        handler.postDelayed(soundLoop, 2000);
    }

    private void stopAlarmSound() {
        handler.removeCallbacks(soundLoop);
        if (toneGenerator != null) {
            toneGenerator.stopTone();
            toneGenerator.release();
            toneGenerator = null;
        }
    }

    private void snooze() {
        stopAlarmSound();
        AlarmScheduler.snoozeFiveMinutes(this);
        finish();
    }

    private void dismiss() {
        stopAlarmSound();
        finish();
    }

    @Override
    protected void onPause() {
        scene.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopAlarmSound();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }
}
