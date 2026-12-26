package com.sqube.mocklocation;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Wakes up at scheduled times, and re-arms alarms after a reboot, update or clock change. */
public class ScheduleReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String action = i.getAction();
        if (action == null) return;
        Log.i("Schedule", action);
        switch (action) {
            case Schedule.START:
            case Schedule.END:
                Schedule.onAlarm(c, action, i.getIntExtra("id", 0));
                break;
            case Intent.ACTION_BOOT_COMPLETED:
            case Intent.ACTION_MY_PACKAGE_REPLACED:
            case Intent.ACTION_TIME_CHANGED:
            case Intent.ACTION_TIMEZONE_CHANGED:
            case AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED:
                Schedule.catchUp(c);
                break;
            default:
        }
    }
}
