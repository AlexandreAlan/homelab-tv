package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // The alarm is a single shot (setExactAndAllowWhileIdle doesn't repeat); arm tomorrow's before
        // showing the screen, so a crash in AlarmActivity can't silently cancel the next day's alarm.
        AlarmScheduler.rescheduleIfEnabled(context);

        // A plain startActivity() from a receiver is normally blocked as a "background activity start"
        // unless the launcher happens to already be the foreground app at that exact moment. The
        // SYSTEM_ALERT_WINDOW permission (granted by build-and-install.sh via appops, same as the
        // sleep-timer addon's WarningActivity) is one of Android's documented exemptions from that
        // restriction, so this works even with another app in front or the TV idle on Home.
        Intent alarmScreen = new Intent(context, AlarmActivity.class);
        alarmScreen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        context.startActivity(alarmScreen);
    }
}
