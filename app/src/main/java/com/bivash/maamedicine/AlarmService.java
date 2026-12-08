package com.bivash.maamedicine;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.Locale;
import java.util.Set;

public class AlarmService extends Service implements TextToSpeech.OnInitListener {
    private static final String CHANNEL_ID = "MaaMedicineFullScreenChannel";
    private TextToSpeech tts;
    private MediaPlayer mediaPlayer;
    private Handler handler;
    private Runnable repeatRunnable;
    private Vibrator vibrator;
    private String announcementText;
    private boolean isStopped = false;
    private boolean playingRecordedAudio = false;

    private WindowManager windowManager;
    private View overlayView;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        handler = new Handler(Looper.getMainLooper());
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP_ALARM".equals(intent.getAction())) {
            int stoppedId = intent.getIntExtra("id", 0);
            if (stoppedId != 0) {
                getSharedPreferences("maa_prefs", MODE_PRIVATE)
                    .edit()
                    .putInt("last_taken_med_id", stoppedId)
                    .apply();
            }
            removeOverlay();
            sendBroadcast(new Intent("CLOSE_ALARM_SCREEN"));
            stopSelf();
            return START_NOT_STICKY;
        }

        if (intent != null && "SNOOZE_ALARM".equals(intent.getAction())) {
            int id = intent.getIntExtra("id", 0);
            int hour = intent.getIntExtra("hour", -1);
            int minute = intent.getIntExtra("minute", -1);
            String medName = intent.getStringExtra("medName");
            String doseInfo = intent.getStringExtra("doseInfo");
            String photoPath = intent.getStringExtra("photoPath");

            scheduleSnooze3Min(id, hour, minute, medName, doseInfo, photoPath);
            removeOverlay();
            sendBroadcast(new Intent("CLOSE_ALARM_SCREEN"));
            stopSelf();
            return START_NOT_STICKY;
        }

        int id = intent != null ? intent.getIntExtra("id", 0) : 0;
        int hour = intent != null ? intent.getIntExtra("hour", -1) : -1;
        int minute = intent != null ? intent.getIntExtra("minute", -1) : -1;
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

        Intent fullScreenIntent = new Intent(this, AlarmActivity.class);
        fullScreenIntent.putExtra("id", id);
        fullScreenIntent.putExtra("hour", hour);
        fullScreenIntent.putExtra("minute", minute);
        fullScreenIntent.putExtra("medName", medName);
        fullScreenIntent.putExtra("doseInfo", doseInfo);
        fullScreenIntent.putExtra("photoPath", photoPath);
        fullScreenIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent fullScreenPendingIntent = PendingIntent.getActivity(
            this, id + 5000, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Notification ke STOP button mein bhi medicine ID pass karo taaki stock auto-minus ho
        Intent stopIntent = new Intent(this, AlarmService.class);
        stopIntent.setAction("STOP_ALARM");
        stopIntent.putExtra("id", id);
        PendingIntent stopPendingIntent = PendingIntent.getService(
            this, id + 7000, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Notification mein Snooze button bhi add kar diya (Android Go phones ke liye)
        Intent snoozeIntent = new Intent(this, AlarmService.class);
        snoozeIntent.setAction("SNOOZE_ALARM");
        snoozeIntent.putExtra("id", id);
        snoozeIntent.putExtra("hour", hour);
        snoozeIntent.putExtra("minute", minute);
        snoozeIntent.putExtra("medName", medName);
        snoozeIntent.putExtra("doseInfo", doseInfo);
        snoozeIntent.putExtra("photoPath", photoPath);
        PendingIntent snoozePendingIntent = PendingIntent.getService(
            this, id + 8000, snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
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
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dawai Kha Li (STOP)", stopPendingIntent)
            .addAction(android.R.drawable.ic_popup_reminder, "3 Min Snooze", snoozePendingIntent)
            .setOngoing(true)
            .build();

        startForeground(999, notification);
        showSystemOverlayPopup(id, hour, minute, medName, doseInfo, photoPath);

        try {
            startActivity(fullScreenIntent);
        } catch (Exception ignored) {}

        forceMaxVolume();
        startVibration();
        startVoiceOrRecordedAudio(id);

        return START_STICKY;
    }

    private void startVoiceOrRecordedAudio(int id) {
        stopAudioPlayers();
        File voiceFile = new File(getFilesDir(), "voice_" + id + ".m4a");
        if (voiceFile.exists() && voiceFile.length() > 100) {
            try {
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
                mediaPlayer.setDataSource(voiceFile.getAbsolutePath());
                mediaPlayer.setLooping(true);
                mediaPlayer.prepare();
                mediaPlayer.start();
                playingRecordedAudio = true;

                repeatRunnable = new Runnable() {
                    @Override
                    public void run() {
                        if (!isStopped && playingRecordedAudio) {
                            forceMaxVolume();
                            handler.postDelayed(this, 3000);
                        }
                    }
                };
                handler.post(repeatRunnable);
                return;
            } catch (Exception e) {
                playingRecordedAudio = false;
            }
        }

        tts = new TextToSpeech(this, this);
    }

    private void stopAudioPlayers() {
        playingRecordedAudio = false;
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception ignored) {}
            tts = null;
        }
    }

    private File resolvePhoto(int id, String photoPath) {
        if (photoPath != null && !photoPath.isEmpty()) {
            File f1 = new File(photoPath);
            if (f1.exists() && f1.length() > 0) return f1;
        }
        if (id != 0) {
            File f2 = new File(getFilesDir(), "med_" + id + ".jpg");
            if (f2.exists() && f2.length() > 0) return f2;
        }
        return null;
    }

    private void showSystemOverlayPopup(int id, int hour, int minute, String medName, String doseInfo, String photoPath) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            return;
        }
        removeOverlay();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B1120"));

        ImageView bgImage = new ImageView(this);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        File imgFile = resolvePhoto(id, photoPath);
        if (imgFile != null) {
            Bitmap bmp = BitmapFactory.decodeFile(imgFile.getAbsolutePath());
            if (bmp != null) {
                bgImage.setImageBitmap(bmp);
            }
        }
        root.addView(bgImage, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        View gradView = new View(this);
        GradientDrawable grad = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#B3090D16"), Color.parseColor("#4D090D16"), Color.parseColor("#E6090D16")}
        );
        gradView.setBackground(grad);
        root.addView(gradView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(56, 120, 56, 90);
        content.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView badge = new TextView(this);
        badge.setText("⏰ DAWAI REMINDER");
        badge.setTextColor(Color.parseColor("#38BDF8"));
        badge.setTextSize(16);
        badge.setTypeface(null, Typeface.BOLD);
        content.addView(badge);

        TextView titleView = new TextView(this);
        titleView.setText("💊 " + medName);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(34);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setGravity(Gravity.CENTER);
        titleView.setPadding(0, 24, 0, 16);
        content.addView(titleView);

        TextView msgView = new TextView(this);
        msgView.setText(doseInfo);
        msgView.setTextColor(Color.parseColor("#F1F5F9"));
        msgView.setTextSize(18);
        msgView.setGravity(Gravity.CENTER);
        msgView.setPadding(16, 0, 16, 30);
        content.addView(msgView);

        View spacer = new View(this);
        content.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1.0f));

        Button snoozeBtn = new Button(this);
        snoozeBtn.setText("⏰ 3 Minute Baad Yaad Dilao (Snooze)");
        snoozeBtn.setTextColor(Color.WHITE);
        snoozeBtn.setTextSize(17);
        snoozeBtn.setTypeface(null, Typeface.BOLD);
        snoozeBtn.setAllCaps(false);
        GradientDrawable snoozeBg = new GradientDrawable();
        snoozeBg.setColor(Color.parseColor("#D97706"));
        snoozeBg.setCornerRadius(36f);
        snoozeBtn.setBackground(snoozeBg);
        snoozeBtn.setPadding(24, 38, 24, 38);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        btnParams.setMargins(0, 0, 0, 28);
        content.addView(snoozeBtn, btnParams);

        Button stopBtn = new Button(this);
        stopBtn.setText("✅ Dawai Kha Li (STOP ALARM)");
        stopBtn.setTextColor(Color.WHITE);
        stopBtn.setTextSize(19);
        stopBtn.setTypeface(null, Typeface.BOLD);
        stopBtn.setAllCaps(false);
        GradientDrawable stopBg = new GradientDrawable();
        stopBg.setColor(Color.parseColor("#10B981"));
        stopBg.setCornerRadius(36f);
        stopBtn.setBackground(stopBg);
        stopBtn.setPadding(24, 44, 24, 44);
        content.addView(stopBtn, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        root.addView(content, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        snoozeBtn.setOnClickListener(v -> {
            scheduleSnooze3Min(id, hour, minute, medName, doseInfo, photoPath);
            Toast.makeText(this, "3 minute baad phir alarm bajega", Toast.LENGTH_SHORT).show();
            removeOverlay();
            sendBroadcast(new Intent("CLOSE_ALARM_SCREEN"));
            stopSelf();
        });

        stopBtn.setOnClickListener(v -> {
            getSharedPreferences("maa_prefs", MODE_PRIVATE)
                .edit()
                .putInt("last_taken_med_id", id)
                .apply();
            Toast.makeText(this, "Alarm band! Stock update ho gaya.", Toast.LENGTH_SHORT).show();
            removeOverlay();
            sendBroadcast(new Intent("CLOSE_ALARM_SCREEN"));
            stopSelf();
        });

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.CENTER;

        try {
            windowManager.addView(root, params);
            overlayView = root;
        } catch (Exception ignored) {}
    }

    private void removeOverlay() {
        if (windowManager != null && overlayView != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (Exception ignored) {}
            overlayView = null;
        }
    }

    private void scheduleSnooze3Min(int id, int hour, int minute, String medName, String doseInfo, String photoPath) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, AlarmReceiver.class);
        intent.putExtra("id", id);
        intent.putExtra("hour", hour);
        intent.putExtra("minute", minute);
        intent.putExtra("medName", medName);
        intent.putExtra("doseInfo", doseInfo);
        intent.putExtra("photoPath", photoPath);
        intent.putExtra("isSnooze", true);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
            this, id + 9000, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        long triggerAt = System.currentTimeMillis() + (3 * 60 * 1000L);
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

    private void selectBestNaturalVoice(TextToSpeech engine) {
        try {
            Locale bnLocale = new Locale("bn", "IN");
            int res = engine.setLanguage(bnLocale);
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(new Locale("en", "IN"));
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                Set<Voice> voices = engine.getVoices();
                if (voices != null) {
                    Voice best = null;
                    for (Voice v : voices) {
                        String name = v.getName().toLowerCase();
                        if ((name.contains("bn-in") || name.contains("en-in")) &&
                            (name.contains("wavenet") || name.contains("neural") || name.contains("bnf") || name.contains("local"))) {
                            best = v;
                            if (!v.isNetworkConnectionRequired()) break;
                        }
                    }
                    if (best != null) {
                        engine.setVoice(best);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && !isStopped && tts != null) {
            selectBestNaturalVoice(tts);
            tts.setSpeechRate(0.92f);
            tts.setPitch(1.02f);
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
        removeOverlay();
        if (handler != null && repeatRunnable != null) {
            handler.removeCallbacks(repeatRunnable);
        }
        if (vibrator != null) {
            vibrator.cancel();
        }
        stopAudioPlayers();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}