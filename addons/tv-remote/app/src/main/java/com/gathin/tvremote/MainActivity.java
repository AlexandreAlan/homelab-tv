package com.gathin.tvremote;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Three tools, picked from a left sidebar (D-pad up/down, or remote keys 1/2/3): Temporizador
 * (countdown timer), Alarme (talks to RemoteApiService in the cleanyourtv launcher, so it keeps
 * running after this app closes) and Cronômetro (stopwatch). Timer and stopwatch only run while
 * this app is open - they are not backed by the launcher's alarm, unlike Alarme.
 */
public class MainActivity extends Activity {
    private static final String BASE = "http://127.0.0.1:8766";
    private static final int ACCENT = Color.parseColor("#E63946");
    private static final int SIDEBAR_BG = Color.parseColor("#15151d");
    private static final int PANEL_BG = Color.parseColor("#0a0a0f");
    private static final int MUTED = Color.parseColor("#9a9aa6");

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private FrameLayout content;
    private final TextView[] sidebarItems = new TextView[3];
    private int selected = -1;

    /** Whatever stepper the D-pad focus last landed on: Vol+/Vol- repeats that +/- without needing to
     * aim at the tiny on-screen buttons. Cleared when the open panel changes. */
    private Runnable activeIncrement, activeDecrement;

    // Alarm panel state
    private int alarmHour = 7, alarmMinute = 0;
    private boolean alarmEnabled;
    private TextView alarmTimeView, alarmStatusView;
    private Button alarmToggleBtn;

    // Timer panel state
    private int timerMinutes = 5;
    private long timerEndAt;
    private boolean timerRunning;
    private boolean timerRinging;
    private TextView timerTimeView, timerLabelView;
    private Button timerStartBtn;
    private final Runnable timerTick = this::onTimerTick;
    private ToneGenerator toneGenerator;
    private final Runnable soundLoop = this::loopAlertSound;

    // Stopwatch panel state
    private long stopwatchStartedAt;
    private long stopwatchElapsedBeforeStart;
    private boolean stopwatchRunning;
    private TextView stopwatchTimeView;
    private Button stopwatchStartBtn;
    private final Runnable stopwatchTick = this::onStopwatchTick;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildRoot());
        selectPanel(1); // Alarme first: it is the one backed by the launcher, most likely why the card was opened
    }

    private View buildRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(PANEL_BG);

        LinearLayout sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setBackgroundColor(SIDEBAR_BG);
        sidebar.setPadding(32, 60, 32, 60);
        sidebar.setLayoutParams(new LinearLayout.LayoutParams(420, ViewGroup.LayoutParams.MATCH_PARENT));

        String[] labels = {"Temporizador", "Alarme", "Cronômetro"};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView item = sidebarItem(labels[i]);
            item.setOnClickListener(v -> selectPanel(index));
            item.setOnFocusChangeListener((v, hasFocus) -> styleSidebarItem(item, index, hasFocus));
            sidebarItems[i] = item;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.bottomMargin = 18;
            sidebar.addView(item, p);
        }
        root.addView(sidebar);

        content = new FrameLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        root.addView(content);

        return root;
    }

    private TextView sidebarItem(String label) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextSize(20);
        v.setTextColor(Color.WHITE);
        v.setPadding(28, 26, 28, 26);
        v.setFocusable(true);
        v.setFocusableInTouchMode(true);
        v.setBackground(pillDrawable(Color.parseColor("#1f1f29"), 0));
        return v;
    }

    private GradientDrawable pillDrawable(int bg, int borderColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(14);
        if (borderColor != 0) d.setStroke(FOCUS_BORDER, borderColor);
        return d;
    }

    /** Thick white border while this item has D-pad focus (matches the buttons); filled red when it is the
     * open panel; plain dark otherwise. Focus and selection are independent, so a focused-but-not-open item
     * still gets the white border even though its fill stays dark. */
    private void styleSidebarItem(TextView item, int index, boolean hasFocus) {
        boolean isSelected = selected == index;
        int fill = isSelected ? ACCENT : Color.parseColor("#1f1f29");
        item.setBackground(pillDrawable(fill, hasFocus ? Color.WHITE : 0));
        item.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void refreshSidebarStyles() {
        for (int i = 0; i < sidebarItems.length; i++) {
            styleSidebarItem(sidebarItems[i], i, sidebarItems[i].isFocused());
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN
                && (event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP || event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            Runnable action = event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP ? activeIncrement : activeDecrement;
            if (action != null) {
                action.run();
                return true; // consumed: do not also change the TV's system volume
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void selectPanel(int index) {
        if (selected == index) return;
        selected = index;
        activeIncrement = null;
        activeDecrement = null;
        refreshSidebarStyles();
        content.removeAllViews();
        switch (index) {
            case 0: content.addView(buildTimerPanel()); break;
            case 1: content.addView(buildAlarmPanel()); loadAlarmStatus(); break;
            case 2: content.addView(buildStopwatchPanel()); break;
        }
    }

    // ---------------- Alarme (talks to RemoteApiService, survives this app closing) ----------------

    private View buildAlarmPanel() {
        LinearLayout panel = panelRoot();
        panel.addView(panelTitle("Alarme"));

        alarmTimeView = bigTime("07:00");
        panel.addView(alarmTimeView, bigTimeParams());

        panel.addView(stepperRow(
                stepperColumn("Hora", () -> { alarmHour = ((alarmHour - 1) % 24 + 24) % 24; refreshAlarmTime(); },
                        () -> { alarmHour = (alarmHour + 1) % 24; refreshAlarmTime(); }),
                stepperColumn("Minuto", () -> { alarmMinute = ((alarmMinute - 5) % 60 + 60) % 60; refreshAlarmTime(); },
                        () -> { alarmMinute = (alarmMinute + 5) % 60; refreshAlarmTime(); })));

        alarmToggleBtn = actionButton("Ligar alarme", v -> onAlarmToggle());
        panel.addView(alarmToggleBtn, topMargin(50));

        alarmStatusView = mutedText("");
        panel.addView(alarmStatusView, topMargin(20));
        return panel;
    }

    private void refreshAlarmTime() {
        alarmTimeView.setText(String.format("%02d:%02d", alarmHour, alarmMinute));
    }

    private void onAlarmToggle() {
        if (alarmEnabled) {
            io.execute(() -> { String r = post("/alarm/cancel", null); main.post(() -> applyAlarmStatus(r)); });
        } else {
            io.execute(() -> {
                String body = "{\"hour\":" + alarmHour + ",\"minute\":" + alarmMinute + "}";
                String r = post("/alarm", body);
                main.post(() -> applyAlarmStatus(r));
            });
        }
    }

    private void loadAlarmStatus() {
        io.execute(() -> { String r = get("/alarm"); main.post(() -> applyAlarmStatus(r)); });
    }

    private void applyAlarmStatus(String json) {
        if (alarmStatusView == null) return; // panel switched away before the reply arrived
        if (json == null) { alarmStatusView.setText("Não consegui falar com o launcher."); return; }
        try {
            JSONObject obj = new JSONObject(json);
            alarmEnabled = obj.optBoolean("enabled", false);
            alarmHour = obj.optInt("hour", alarmHour);
            alarmMinute = obj.optInt("minute", alarmMinute);
            refreshAlarmTime();
            alarmToggleBtn.setText(alarmEnabled ? "Desligar alarme" : "Ligar alarme");
            alarmStatusView.setText(alarmEnabled
                    ? String.format("Tocando às %02d:%02d, todo dia", alarmHour, alarmMinute) : "Desligado");
        } catch (Exception e) {
            alarmStatusView.setText("Resposta inválida do launcher.");
        }
    }

    // ---------------- Temporizador (countdown, local to this app) ----------------

    private View buildTimerPanel() {
        LinearLayout panel = panelRoot();
        panel.addView(panelTitle("Temporizador"));

        timerTimeView = bigTime(timerRinging ? "00:00" : String.format("%02d:00", timerMinutes));
        panel.addView(timerTimeView, bigTimeParams());

        if (timerRinging) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            row.addView(actionButton("+5 minutos", v -> onTimerSnooze()));
            View gap = new View(this);
            gap.setLayoutParams(new LinearLayout.LayoutParams(30, 1));
            row.addView(gap);
            row.addView(actionButton("Desligar", v -> onTimerDismiss()));
            panel.addView(row, topMargin(50));
            timerLabelView = mutedText("Tempo esgotado!");
            panel.addView(timerLabelView, topMargin(20));
            return panel;
        }

        if (!timerRunning) {
            panel.addView(stepperRow(stepperColumn("Minutos",
                    () -> { timerMinutes = Math.max(1, timerMinutes - 1); timerTimeView.setText(String.format("%02d:00", timerMinutes)); },
                    () -> { timerMinutes = Math.min(180, timerMinutes + 1); timerTimeView.setText(String.format("%02d:00", timerMinutes)); })));
        }

        timerStartBtn = actionButton(timerRunning ? "Cancelar" : "Iniciar", v -> onTimerStartStop());
        panel.addView(timerStartBtn, topMargin(50));

        timerLabelView = mutedText(timerRunning ? "Contando..." : "Parado");
        panel.addView(timerLabelView, topMargin(20));
        return panel;
    }

    private void onTimerSnooze() {
        stopAlertSound();
        timerRinging = false;
        timerRunning = true;
        timerEndAt = System.currentTimeMillis() + 5 * 60_000L;
        selectedRebuild();
        main.post(timerTick);
    }

    private void onTimerDismiss() {
        stopAlertSound();
        timerRinging = false;
        selectedRebuild();
    }

    private void onTimerStartStop() {
        if (timerRunning) {
            timerRunning = false;
            main.removeCallbacks(timerTick);
            selectedRebuild();
        } else {
            timerRunning = true;
            timerEndAt = System.currentTimeMillis() + timerMinutes * 60_000L;
            selectedRebuild();
            main.post(timerTick);
        }
    }

    private void onTimerTick() {
        if (!timerRunning) return;
        long remaining = timerEndAt - System.currentTimeMillis();
        if (remaining <= 0) {
            timerRunning = false;
            timerRinging = true;
            loopAlertSound();
            selectedRebuild();
            return;
        }
        if (selected == 0 && timerTimeView != null) {
            int mins = (int) (remaining / 60_000);
            int secs = (int) ((remaining / 1000) % 60);
            timerTimeView.setText(String.format("%02d:%02d", mins, secs));
        }
        main.postDelayed(timerTick, 500);
    }

    // ---------------- Cronômetro (stopwatch, local to this app) ----------------

    private View buildStopwatchPanel() {
        LinearLayout panel = panelRoot();
        panel.addView(panelTitle("Cronômetro"));

        stopwatchTimeView = bigTime(formatStopwatch(stopwatchElapsedBeforeStart));
        panel.addView(stopwatchTimeView, bigTimeParams());

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        stopwatchStartBtn = actionButton(stopwatchRunning ? "Parar" : "Iniciar", v -> onStopwatchStartStop());
        row.addView(stopwatchStartBtn);
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(30, 1));
        row.addView(gap);
        row.addView(actionButton("Zerar", v -> onStopwatchReset()));
        panel.addView(row, topMargin(50));
        return panel;
    }

    private void onStopwatchStartStop() {
        if (stopwatchRunning) {
            stopwatchElapsedBeforeStart += System.currentTimeMillis() - stopwatchStartedAt;
            stopwatchRunning = false;
            main.removeCallbacks(stopwatchTick);
        } else {
            stopwatchStartedAt = System.currentTimeMillis();
            stopwatchRunning = true;
            main.post(stopwatchTick);
        }
        if (selected == 2) stopwatchStartBtn.setText(stopwatchRunning ? "Parar" : "Iniciar");
    }

    private void onStopwatchReset() {
        stopwatchRunning = false;
        main.removeCallbacks(stopwatchTick);
        stopwatchElapsedBeforeStart = 0;
        if (selected == 2) {
            stopwatchTimeView.setText(formatStopwatch(0));
            stopwatchStartBtn.setText("Iniciar");
        }
    }

    private void onStopwatchTick() {
        if (!stopwatchRunning) return;
        long elapsed = stopwatchElapsedBeforeStart + (System.currentTimeMillis() - stopwatchStartedAt);
        stopwatchTimeView.setText(formatStopwatch(elapsed));
        main.postDelayed(stopwatchTick, 100);
    }

    private static String formatStopwatch(long millis) {
        int mins = (int) (millis / 60_000);
        int secs = (int) ((millis / 1000) % 60);
        int cents = (int) ((millis % 1000) / 10);
        return String.format("%02d:%02d.%02d", mins, secs, cents);
    }

    private void selectedRebuild() {
        if (selected == 0) { content.removeAllViews(); content.addView(buildTimerPanel()); }
    }

    /** Synthesized beeps instead of RingtoneManager: this TV's firmware ships with no ringtone/alarm
     * media files at all, so the system ringtone APIs silently have nothing to play. ToneGenerator
     * works on any device since it generates the tone itself. Re-triggers until stopAlertSound(). */
    private void loopAlertSound() {
        if (!timerRinging) return;
        try {
            if (toneGenerator == null) {
                toneGenerator = new ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME);
                // This TV's alarm stream defaults to near-silent; force it up so it's actually audible.
                AudioManager audio = (AudioManager) getSystemService(AUDIO_SERVICE);
                audio.setStreamVolume(AudioManager.STREAM_ALARM,
                        audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
            }
            toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500);
        } catch (Exception ignored) {
        }
        main.postDelayed(soundLoop, 2000);
    }

    private void stopAlertSound() {
        main.removeCallbacks(soundLoop);
        if (toneGenerator != null) {
            toneGenerator.stopTone();
            toneGenerator.release();
            toneGenerator = null;
        }
    }

    // ---------------- shared UI helpers ----------------

    private LinearLayout panelRoot() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        panel.setPadding(40, 40, 40, 40);
        return panel;
    }

    private TextView panelTitle(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(26);
        v.setTextColor(Color.WHITE);
        v.setTypeface(null, Typeface.BOLD);
        return v;
    }

    private TextView bigTime(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(80);
        v.setTextColor(Color.WHITE);
        v.setTypeface(null, Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private LinearLayout.LayoutParams bigTimeParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = 30; p.bottomMargin = 30;
        return p;
    }

    private TextView mutedText(String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(17);
        v.setTextColor(MUTED);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private LinearLayout.LayoutParams topMargin(int dp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp;
        return p;
    }

    private LinearLayout stepperRow(LinearLayout... columns) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < columns.length; i++) {
            row.addView(columns[i]);
            if (i < columns.length - 1) {
                View gap = new View(this);
                gap.setLayoutParams(new LinearLayout.LayoutParams(60, 1));
                row.addView(gap);
            }
        }
        return row;
    }

    private LinearLayout stepperColumn(String label, Runnable onMinus, Runnable onPlus) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.addView(mutedText(label));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        View.OnFocusChangeListener makeActive = (v, hasFocus) -> {
            if (hasFocus) { activeIncrement = onPlus; activeDecrement = onMinus; }
        };
        Button minusBtn = smallButton("−", v -> onMinus.run());
        minusBtn.setOnFocusChangeListener((v, hasFocus) -> {
            styleSmallButton(minusBtn, hasFocus);
            makeActive.onFocusChange(v, hasFocus);
        });
        row.addView(minusBtn);
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(24, 1));
        row.addView(gap);
        Button plusBtn = smallButton("+", v -> onPlus.run());
        plusBtn.setOnFocusChangeListener((v, hasFocus) -> {
            styleSmallButton(plusBtn, hasFocus);
            makeActive.onFocusChange(v, hasFocus);
        });
        row.addView(plusBtn);
        col.addView(row);
        return col;
    }

    private void styleSmallButton(Button b, boolean hasFocus) {
        b.setBackground(pillDrawable(Color.parseColor("#5a5a66"), hasFocus ? Color.WHITE : 0));
    }

    /** Thick white border while the D-pad focus is on this button - the only way to tell where you are. */
    private static final int FOCUS_BORDER = 8;

    private Button smallButton(String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(pillDrawable(Color.parseColor("#5a5a66"), 0));
        b.setOnClickListener(listener);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setOnFocusChangeListener((v, hasFocus) ->
                b.setBackground(pillDrawable(Color.parseColor("#5a5a66"), hasFocus ? Color.WHITE : 0)));
        return b;
    }

    private Button actionButton(String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(pillDrawable(ACCENT, 0));
        b.setOnClickListener(listener);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setOnFocusChangeListener((v, hasFocus) ->
                b.setBackground(pillDrawable(ACCENT, hasFocus ? Color.WHITE : 0)));
        return b;
    }

    // ---------------- tiny local HTTP client for RemoteApiService ----------------

    private String get(String path) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(BASE + path).openConnection();
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(3000);
            return readAll(conn);
        } catch (IOException e) {
            return null;
        }
    }

    private String post(String path, String body) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(BASE + path).openConnection();
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(3000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            byte[] data = (body == null ? "" : body).getBytes(StandardCharsets.UTF_8);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setFixedLengthStreamingMode(data.length);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(data);
            }
            return readAll(conn);
        } catch (IOException e) {
            return null;
        }
    }

    private static String readAll(HttpURLConnection conn) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        stopAlertSound();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
