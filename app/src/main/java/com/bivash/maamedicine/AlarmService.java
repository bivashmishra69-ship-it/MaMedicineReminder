package com.bivash.maamedicine;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import java.util.Locale;

public class AlarmService extends Service implements TextToSpeech.OnInitListener {
    private static final String CHANNEL_ID = "MaaMedicineFullScreenChannel";
    private TextToSpeech tts;
    private Handler handler;
    private Runnable repeatRunnable;
    private Vibrator vibrator;
    private String announcementText;
    private boolean isStopped = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        handler = new Handler(Looper.getMainLooper());
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        tts = new TextToSpeech(this, this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP_ALARM".equals(intent.getAction())) {
            sendBroadcast(new Intent("CLOSE_ALARM_SCREEN"));
            stopSelf();
            return START_NOT_STICKY;
        }

        if (intent != null && "SNOOZE_ALARM".equals(intent.getAction())) {
            int id = intent.getIntExtra("id", 0);
            String medName = intent.getStringExtra("medName");
            String doseInfo = intent.getStringExtra("doseInfo");
            String photoPath = intent.getStringExtra("photoPath");

            scheduleSnooze3Min(id, medName, doseInfo, photoPath);
            sendBroadcast(new Intent("CLOSE_ALARM_SCREEN"));
            stopSelf();
            return START_NOT_STICKY;
        }

        int id = intent != null ? intent.getIntExtra("id", 0) : 0;
        String medName = intent != null ? intent.getStringExtra("medName") : "Medicine";
        String doseInfo = intent != null ? intent.getStringExtra("doseInfo") : "";
        String photoPath = intent != null ? intent.getStringExtra("photoPath") : "";

        if (medName == null) medName = "Medicine";
        if (doseInfo == null) doseInfo = "";

        if (!doseInfo.trim().isEmpty()) {
            announcementText = doseInfo + " ... Dawai er naam " + medName;
        } else {
            announcementText = "Maa, oshudh khawar shomoy hoye geche. Ekhon " + medName + " kheye nin.";
        }

        // Full-Screen Alarm Activity Intent
        Intent fullScreenIntent = new Intent(this, AlarmActivity.class);
        fullScreenIntent.putExtra("id", id);
        fullScreenIntent.putExtra("medName", medName);
        fullScreenIntent.putExtra("doseInfo", doseInfo);
        fullScreenIntent.putExtra("photoPath", photoPath);
        fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent fullScreenPendingIntent = PendingIntent.getActivity(
            this, id + 5000, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, AlarmService.class);
        stopIntent.setAction("STOP_ALARM");
        PendingIntent stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);

        Notification notification = builder
            .setContentTitle("💊 " + medName)
            .setContentText(announcementText)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setCategory(Notification.CATEGORY_ALARM)
            .setPriority(Notification.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "STOP / TAKEN", stopPendingIntent)
            .setOngoing(true)
            .build();

        startForeground(999, notification);
        try {
            startActivity(fullScreenIntent);
        } catch (Exception ignored) {}

        forceMaxVolume();
        startVibration();

        return START_STICKY;
    }

    private void scheduleSnooze3Min(int id, String medName, String doseInfo, String photoPath) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, AlarmReceiver.class);
        intent.putExtra("id", id);
        intent.putExtra("medName", medName);
        intent.putExtra("doseInfo", doseInfo);
        intent.putExtra("photoPath", photoPath);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
            this, id + 9000, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        long triggerAt = System.currentTimeMillis() + (3 * 60 * 1000L); // 3 minutes
        if (alarmManager != null) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        }
    }

    private void forceMaxVolume() {
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            try {
                audioManager.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
            } catch (Exception ignored) {}
            int maxAlarm = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
            int maxMusic = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0);
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxMusic, 0);
        }
    }

    private void startVibration() {
        if (vibrator != null) {
            long[] pattern = {0, 800, 500};
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
            } else {
                vibrator.vibrate(pattern, 0);
            }
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && !isStopped) {
            int res = tts.setLanguage(new Locale("bn", "IN"));
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(new Locale("en", "IN"));
            }
            tts.setSpeechRate(0.88f);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                tts.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            }

            repeatRunnable = new Runnable() {
                @Override
                public void run() {
                    if (!isStopped && tts != null) {
                        forceMaxVolume();
                        tts.speak(announcementText, TextToSpeech.QUEUE_FLUSH, null, "MED_ALARM");
                        handler.postDelayed(this, 6500);
                    }
                }
            };
            handler.post(repeatRunnable);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Medicine Full-Screen Alarms", NotificationManager.IMPORTANCE_HIGH
            );
            channel.setBypassDnd(true);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public void onDestroy() {
        isStopped = true;
        if (handler != null && repeatRunnable != null) {
            handler.removeCallbacks(repeatRunnable);
        }
        if (vibrator != null) {
            vibrator.cancel();
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}