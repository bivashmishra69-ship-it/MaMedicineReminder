package com.bivash.maamedicine;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Intent serviceIntent = new Intent(context, AlarmService.class);
        serviceIntent.putExtra("id", intent.getIntExtra("id", 0));
        serviceIntent.putExtra("medName", intent.getStringExtra("medName"));
        serviceIntent.putExtra("doseInfo", intent.getStringExtra("doseInfo"));
        serviceIntent.putExtra("photoPath", intent.getStringExtra("photoPath"));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }
}