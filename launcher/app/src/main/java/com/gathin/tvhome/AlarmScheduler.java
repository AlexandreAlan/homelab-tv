package com.gathin.tvhome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Reads/writes the alarm's time in SharedPreferences and (re)schedules it with AlarmManager. */
final class AlarmScheduler {
    private static final String PREFS = "tv_alarm";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_HOUR = "hour";
    private static final String KEY_MINUTE = "minute";
    private static final int REQUEST_CODE = 9001;

    private AlarmScheduler() {}

    static void set(Context ctx, int hour, int minute) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, true).putInt(KEY_HOUR, hour).putInt(KEY_MINUTE, minute).apply();
        schedule(ctx);
    }

    static void cancel(Context ctx) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, false).apply();
        alarmManager(ctx).cancel(pendingIntent(ctx));
    }

    static boolean isEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_ENABLED, false);
    }

    static int hour(Context ctx) {
        return prefs(ctx).getInt(KEY_HOUR, 7);
    }

    static int minute(Context ctx) {
        return prefs(ctx).getInt(KEY_MINUTE, 0);
    }

    /** Called by AlarmReceiver right after it fires, and by AlarmBootReceiver: arms the next occurrence. */
    static void rescheduleIfEnabled(Context ctx) {
        if (isEnabled(ctx)) schedule(ctx);
    }

    /** "+5 minutos" from AlarmActivity: a one-off that replaces whatever this same PendingIntent already
     * has pending (tomorrow's regular alarm, just armed by rescheduleIfEnabled). Once it fires, the normal
     * daily schedule resumes on its own, computed fresh from the stored hour/minute. Does not touch
     * KEY_HOUR/KEY_MINUTE, so the saved alarm time shown in the UI is unaffected. */
    static void snoozeFiveMinutes(Context ctx) {
        long at = System.currentTimeMillis() + 5 * 60_000L;
        alarmManager(ctx).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent(ctx));
    }

    private static void schedule(Context ctx) {
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, hour(ctx));
        next.set(Calendar.MINUTE, minute(ctx));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (!next.after(Calendar.getInstance())) {
            next.add(Calendar.DAY_OF_YEAR, 1);
        }
        alarmManager(ctx).setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pendingIntent(ctx));
    }

    private static AlarmManager alarmManager(Context ctx) {
        return (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
    }

    private static PendingIntent pendingIntent(Context ctx) {
        Intent intent = new Intent(ctx, AlarmReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (android.os.Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getBroadcast(ctx, REQUEST_CODE, intent, flags);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
