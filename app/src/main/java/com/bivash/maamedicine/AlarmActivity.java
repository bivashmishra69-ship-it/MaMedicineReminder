package com.bivash.maamedicine;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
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

public class AlarmActivity extends Activity {
    private int medId;
    private int medHour;
    private int medMinute;
    private String medName;
    private String doseInfo;
    private String photoPath;

    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null) {
                km.requestDismissKeyguard(this, null);
            }
        } else {
            getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(closeReceiver, new IntentFilter("CLOSE_ALARM_SCREEN"), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(closeReceiver, new IntentFilter("CLOSE_ALARM_SCREEN"));
        }

        medId = getIntent().getIntExtra("id", 0);
        medHour = getIntent().getIntExtra("hour", -1);
        medMinute = getIntent().getIntExtra("minute", -1);
        medName = getIntent().getStringExtra("medName");
        doseInfo = getIntent().getStringExtra("doseInfo");
        photoPath = getIntent().getStringExtra("photoPath");

        if (medName == null) medName = "Dawai";
        if (doseInfo == null) doseInfo = "Dawai khawar shomoy hoye geche.";

        buildFullScreenUi();
    }

    private File resolveMedicinePhoto() {
        if (photoPath != null && !photoPath.isEmpty()) {
            File f1 = new File(photoPath);
            if (f1.exists() && f1.length() > 0) return f1;
        }
        if (medId != 0) {
            File f2 = new File(getFilesDir(), "med_" + medId + ".jpg");
            if (f2.exists() && f2.length() > 0) return f2;
        }
        return null;
    }

    private void buildFullScreenUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B1120"));

        ImageView bgImage = new ImageView(this);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        File imgFile = resolveMedicinePhoto();
        if (imgFile != null) {
            Bitmap bmp = BitmapFactory.decodeFile(imgFile.getAbsolutePath());
            if (bmp != null) {
                bgImage.setImageBitmap(bmp);
            }
        }
        root.addView(bgImage, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        View overlay = new View(this);
        GradientDrawable grad = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#99090D16"), Color.parseColor("#33090D16"), Color.parseColor("#D9090D16")}
        );
        overlay.setBackground(grad);
        root.addView(overlay, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(56, 110, 56, 80);
        content.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView badge = new TextView(this);
        badge.setText("⏰ DAWAI REMINDER");
        badge.setTextColor(Color.parseColor("#38BDF8"));
        badge.setTextSize(15);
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
        setContentView(root);

        snoozeBtn.setOnClickListener(v -> {
            Intent snoozeIntent = new Intent(this, AlarmService.class);
            snoozeIntent.setAction("SNOOZE_ALARM");
            snoozeIntent.putExtra("id", medId);
            snoozeIntent.putExtra("hour", medHour);
            snoozeIntent.putExtra("minute", medMinute);
            snoozeIntent.putExtra("medName", medName);
            snoozeIntent.putExtra("doseInfo", doseInfo);
            snoozeIntent.putExtra("photoPath", photoPath);
            startService(snoozeIntent);
            Toast.makeText(this, "3 minute baad phir alarm bajega", Toast.LENGTH_SHORT).show();
            finish();
        });

        stopBtn.setOnClickListener(v -> {
            getSharedPreferences("maa_prefs", MODE_PRIVATE)
                .edit()
                .putInt("last_taken_med_id", medId)
                .apply();

            Intent stopIntent = new Intent(this, AlarmService.class);
            stopIntent.setAction("STOP_ALARM");
            startService(stopIntent);
            Toast.makeText(this, "Alarm band! Stock update ho gaya.", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(closeReceiver);
        } catch (Exception ignored) {}
        super.onDestroy();
    }
}