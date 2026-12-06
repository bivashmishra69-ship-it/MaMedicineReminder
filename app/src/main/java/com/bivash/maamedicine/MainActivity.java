package com.bivash.maamedicine;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private WebView webView;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private ValueCallback<Uri[]> filePathCallback;
    private Uri cameraImageUri;
    private static final int FILE_CHOOSER_REQ = 202;

    private static final String OTA_HTML_URL =
        "https://raw.githubusercontent.com/bivashmishra69-ship-it/MaMedicineReminder/main/app/src/main/assets/index.html";

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        requestAllPermissions();
        tts = new TextToSpeech(this, this);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                checkPendingTakenMed();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;

                Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
                    try {
                        File photoFile = File.createTempFile("med_", ".jpg", getExternalFilesDir(Environment.DIRECTORY_PICTURES));
                        cameraImageUri = Uri.fromFile(photoFile);
                        takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
                    } catch (Exception e) {
                        takePictureIntent = null;
                    }
                }

                Intent contentSelectionIntent = new Intent(Intent.ACTION_GET_CONTENT);
                contentSelectionIntent.addCategory(Intent.CATEGORY_OPENABLE);
                contentSelectionIntent.setType("image/*");

                Intent chooserIntent = new Intent(Intent.ACTION_CHOOSER);
                chooserIntent.putExtra(Intent.EXTRA_INTENT, contentSelectionIntent);
                chooserIntent.putExtra(Intent.EXTRA_TITLE, "Dawai ki Photo Chunein");
                if (takePictureIntent != null) {
                    chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{takePictureIntent});
                }

                startActivityForResult(chooserIntent, FILE_CHOOSER_REQ);
                return true;
            }
        });

        webView.addJavascriptInterface(new MedicineBridge(this), "AndroidBridge");
        setContentView(webView);

        loadAppWithOtaSync();
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkPendingTakenMed();
    }

    private void checkPendingTakenMed() {
        SharedPreferences prefs = getSharedPreferences("maa_prefs", MODE_PRIVATE);
        int takenId = prefs.getInt("last_taken_med_id", 0);
        if (takenId != 0 && webView != null) {
            prefs.edit().remove("last_taken_med_id").apply();
            webView.evaluateJavascript("if(typeof markTaken === 'function') markTaken(" + takenId + ");", null);
        }
    }

    private void loadAppWithOtaSync() {
        File cachedHtml = new File(getFilesDir(), "ota_index.html");
        if (cachedHtml.exists()) {
            webView.loadUrl("file://" + cachedHtml.getAbsolutePath());
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }

        new Thread(() -> {
            try {
                URL url = new URL(OTA_HTML_URL + "?t=" + System.currentTimeMillis());
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                if (conn.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    reader.close();
                    String remoteHtml = sb.toString();
                    if (remoteHtml.contains("<html") && remoteHtml.length() > 200) {
                        String oldHtml = "";
                        if (cachedHtml.exists()) {
                            oldHtml = new String(java.nio.file.Files.readAllBytes(cachedHtml.toPath()), StandardCharsets.UTF_8);
                        }
                        if (!remoteHtml.equals(oldHtml)) {
                            try (FileOutputStream fos = new FileOutputStream(cachedHtml)) {
                                fos.write(remoteHtml.getBytes(StandardCharsets.UTF_8));
                            }
                            runOnUiThread(() -> webView.loadUrl("file://" + cachedHtml.getAbsolutePath()));
                        }
                    }
                }
            } catch (Exception ignored) {}
        }).start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQ && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == Activity.RESULT_OK) {
                if (data != null && data.getData() != null) {
                    results = new Uri[]{data.getData()};
                } else if (cameraImageUri != null) {
                    results = new Uri[]{cameraImageUri};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void requestAllPermissions() {
        List<String> perms = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS);
            }
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.READ_MEDIA_IMAGES);
            }
        } else {
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.CAMERA);
        }
        if (!perms.isEmpty()) {
            requestPermissions(perms.toArray(new String[0]), 101);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.canUseFullScreenIntent()) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) {
                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int res = tts.setLanguage(new Locale("bn", "IN"));
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(new Locale("en", "IN"));
            }
            tts.setSpeechRate(0.88f);
            ttsReady = true;
        }
    }

    public void speakNow(String text) {
        if (!ttsReady || tts == null || text == null || text.trim().isEmpty()) return;
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            int maxMusic = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, maxMusic, 0);
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "TEST_VOICE");
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }

    public class MedicineBridge {
        private final Context context;

        public MedicineBridge(Context ctx) {
            this.context = ctx;
        }

        @JavascriptInterface
        public void testVoice(String text) {
            runOnUiThread(() -> speakNow(text));
        }

        @JavascriptInterface
        public String saveMedPhoto(int id, String base64Data) {
            if (base64Data == null || !base64Data.contains(",")) return "";
            try {
                String pureBase64 = base64Data.substring(base64Data.indexOf(",") + 1);
                byte[] bytes = Base64.decode(pureBase64, Base64.DEFAULT);
                File photoFile = new File(context.getFilesDir(), "med_" + id + ".jpg");
                try (FileOutputStream fos = new FileOutputStream(photoFile)) {
                    fos.write(bytes);
                }
                return photoFile.getAbsolutePath();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void scheduleAlarmWithPhoto(int id, int hour, int minute, String medName, String doseInfo, String photoPath) {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            Intent intent = new Intent(context, AlarmReceiver.class);
            intent.putExtra("id", id);
            intent.putExtra("medName", medName);
            intent.putExtra("doseInfo", doseInfo);
            intent.putExtra("photoPath", photoPath);

            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            Calendar calendar = Calendar.getInstance();
            calendar.set(Calendar.HOUR_OF_DAY, hour);
            calendar.set(Calendar.MINUTE, minute);
            calendar.set(Calendar.SECOND, 0);
            if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_YEAR, 1);
            }

            if (alarmManager != null) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.getTimeInMillis(),
                    pendingIntent
                );
            }
        }

        @JavascriptInterface
        public void scheduleAlarm(int id, int hour, int minute, String medName, String doseInfo) {
            File photoFile = new File(context.getFilesDir(), "med_" + id + ".jpg");
            String path = photoFile.exists() ? photoFile.getAbsolutePath() : "";
            scheduleAlarmWithPhoto(id, hour, minute, medName, doseInfo, path);
        }

        @JavascriptInterface
        public void cancelAlarm(int id) {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            Intent intent = new Intent(context, AlarmReceiver.class);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            if (alarmManager != null) {
                alarmManager.cancel(pendingIntent);
            }
        }

        @JavascriptInterface
        public void stopActiveAlarm() {
            Intent stopIntent = new Intent(context, AlarmService.class);
            stopIntent.setAction("STOP_ALARM");
            context.startService(stopIntent);
        }
    }
}