package com.bivash.maamedicine;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Calendar;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int id = intent.getIntExtra("id", 0);
        int hour = intent.getIntExtra("hour", -1);
        int minute = intent.getIntExtra("minute", -1);
        String medName = intent.getStringExtra("medName");
        String doseInfo = intent.getStringExtra("doseInfo");
        String photoPath = intent.getStringExtra("photoPath");
        boolean isSnooze = intent.getBooleanExtra("isSnooze", false);

        if (!isSnooze && id != 0 && hour >= 0 && minute >= 0) {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            Intent nextIntent = new Intent(context, AlarmReceiver.class);
            nextIntent.putExtra("id", id);
            nextIntent.putExtra("hour", hour);
            nextIntent.putExtra("minute", minute);
            nextIntent.putExtra("medName", medName);
            nextIntent.putExtra("doseInfo", doseInfo);
            nextIntent.putExtra("photoPath", photoPath);

            PendingIntent nextPending = PendingIntent.getBroadcast(
                context, id, nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            Calendar nextCal = Calendar.getInstance();
            nextCal.set(Calendar.HOUR_OF_DAY, hour);
            nextCal.set(Calendar.MINUTE, minute);
            nextCal.set(Calendar.SECOND, 0);
            nextCal.add(Calendar.DAY_OF_YEAR, 1);

            if (am != null) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextCal.getTimeInMillis(), nextPending);
            }
        }

        Intent serviceIntent = new Intent(context, AlarmService.class);
        serviceIntent.putExtra("id", id);
        serviceIntent.putExtra("hour", hour);
        serviceIntent.putExtra("minute", minute);
        serviceIntent.putExtra("medName", medName);
        serviceIntent.putExtra("doseInfo", doseInfo);
        serviceIntent.putExtra("photoPath", photoPath);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }
}