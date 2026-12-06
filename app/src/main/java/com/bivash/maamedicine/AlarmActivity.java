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
        medName = getIntent().getStringExtra("medName");
        doseInfo = getIntent().getStringExtra("doseInfo");
        photoPath = getIntent().getStringExtra("photoPath");

        if (medName == null) medName = "Dawai";
        if (doseInfo == null) doseInfo = "Dawai khawar shomoy hoye geche.";

        buildFullScreenUi();
    }

    private void buildFullScreenUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B1120"));

        // 1. Background Wallpaper: Dawai ki Photo
        ImageView bgImage = new ImageView(this);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (photoPath != null && !photoPath.isEmpty()) {
            File imgFile = new File(photoPath);
            if (imgFile.exists()) {
                Bitmap bmp = BitmapFactory.decodeFile(imgFile.getAbsolutePath());
                if (bmp != null) {
                    bgImage.setImageBitmap(bmp);
                }
            }
        }
        root.addView(bgImage, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // 2. Dark Gradient Overlay taaki text aur buttons crystal clear dikhein
        View overlay = new View(this);
        GradientDrawable grad = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.parseColor("#B3090D16"), Color.parseColor("#66090D16"), Color.parseColor("#E6090D16")}
        );
        overlay.setBackground(grad);
        root.addView(overlay, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        // 3. Content Layout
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
        msgView.setTextColor(Color.parseColor("#E2E8F0"));
        msgView.setTextSize(18);
        msgView.setGravity(Gravity.CENTER);
        msgView.setPadding(16, 0, 16, 30);
        content.addView(msgView);

        // Spacer niche buttons dhakelne ke liye
        View spacer = new View(this);
        LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(1, 0, 1.0f);
        content.addView(spacer, spacerParams);

        // Button 1: Snooze 3 Minutes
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

        // Button 2: Dismiss / Taken (Stop)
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

        // Snooze Click (3 mins)
        snoozeBtn.setOnClickListener(v -> {
            Intent snoozeIntent = new Intent(this, AlarmService.class);
            snoozeIntent.setAction("SNOOZE_ALARM");
            snoozeIntent.putExtra("id", medId);
            snoozeIntent.putExtra("medName", medName);
            snoozeIntent.putExtra("doseInfo", doseInfo);
            snoozeIntent.putExtra("photoPath", photoPath);
            startService(snoozeIntent);
            Toast.makeText(this, "3 minute baad phir alarm bajega", Toast.LENGTH_SHORT).show();
            finish();
        });

        // Stop / Taken Click
        stopBtn.setOnClickListener(v -> {
            // Taken ID save karo taaki MainActivity stock minus + history add kar sake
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