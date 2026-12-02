package com.example.smsnotificationfilter;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.provider.Telephony;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends Activity {
    private static final int PERMISSION_REQUEST = 302;
    private TextView permissionStatus;
    private TextView testResult;
    private EditText testMessage;
    private EditText newKeywordInput;
    private LinearLayout keywordsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SmsNotifications.ensureChannel(this);

        permissionStatus = findViewById(R.id.permissionStatus);
        testResult = findViewById(R.id.testResult);
        testMessage = findViewById(R.id.testMessage);
        newKeywordInput = findViewById(R.id.newKeywordInput);
        keywordsContainer = findViewById(R.id.keywordsContainer);

        Button permissions = findViewById(R.id.permissionsButton);
        Button originalSettings = findViewById(R.id.originalSmsSettingsButton);
        Button appSettings = findViewById(R.id.appSettingsButton);
        Button addKeywordButton = findViewById(R.id.addKeywordButton);
        Button testButton = findViewById(R.id.testButton);

        permissions.setOnClickListener(view -> requestNeededPermissions());
        originalSettings.setOnClickListener(view -> openDefaultSmsNotificationSettings());
        appSettings.setOnClickListener(view -> openNotificationSettings(getPackageName()));
        addKeywordButton.setOnClickListener(view -> addNewKeyword());
        testButton.setOnClickListener(view -> runLocalTest());

        updatePermissionStatus();
        renderKeywords();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (permissionStatus != null) updatePermissionStatus();
        if (keywordsContainer != null) renderKeywords();
    }

    private void requestNeededPermissions() {
        List<String> needed = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.RECEIVE_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECEIVE_SMS);
        }
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.READ_CONTACTS);
        }
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (needed.isEmpty()) {
            Toast.makeText(this, "مجوزهای لازم داده شده‌اند", Toast.LENGTH_SHORT).show();
            return;
        }
        requestPermissions(needed.toArray(new String[0]), PERMISSION_REQUEST);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                            int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST) updatePermissionStatus();
    }

    private void updatePermissionStatus() {
        boolean sms = checkSelfPermission(Manifest.permission.RECEIVE_SMS)
                == PackageManager.PERMISSION_GRANTED;
        boolean notifications = Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        == PackageManager.PERMISSION_GRANTED;
        boolean contacts = checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
        permissionStatus.setText("دسترسی دریافت SMS: " + (sms ? "فعال" : "غیرفعال")
                + "\nاجازه نمایش اعلان: " + (notifications ? "فعال" : "غیرفعال")
                + "\nدسترسی مخاطبین (نمایش نام فرستنده): " + (contacts ? "فعال" : "غیرفعال"));
    }

    private void addNewKeyword() {
        String raw = newKeywordInput.getText().toString();
        if (raw.trim().isEmpty()) {
            Toast.makeText(this, "لطفاً یک عبارت وارد کنید", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean added = SmsFilter.addKeyword(this, raw);
        if (added) {
            newKeywordInput.setText("");
            renderKeywords();
            Toast.makeText(this, "عبارت به لیست فیلتر اضافه شد", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "این عبارت از قبل در لیست وجود دارد", Toast.LENGTH_SHORT).show();
        }
    }

    private void renderKeywords() {
        keywordsContainer.removeAllViews();
        List<String> keywords = SmsFilter.getKeywords(this);
        if (keywords.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("هیچ عبارتی برای فیلتر ثبت نشده است.");
            empty.setTextColor(0xFF677387);
            empty.setTextSize(14f);
            keywordsContainer.addView(empty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (String keyword : keywords) {
            View row = inflater.inflate(R.layout.item_filter_keyword, keywordsContainer, false);
            TextView keywordText = row.findViewById(R.id.keywordText);
            Button deleteButton = row.findViewById(R.id.deleteKeywordButton);
            keywordText.setText(keyword);
            deleteButton.setOnClickListener(view -> {
                SmsFilter.removeKeyword(this, keyword);
                renderKeywords();
                Toast.makeText(this, "عبارت «" + keyword + "» حذف شد", Toast.LENGTH_SHORT).show();
            });
            keywordsContainer.addView(row);
        }
    }

    private void openDefaultSmsNotificationSettings() {
        String smsPackage = Telephony.Sms.getDefaultSmsPackage(this);
        if (smsPackage == null || smsPackage.isEmpty()) {
            Toast.makeText(this, "برنامه پیش‌فرض SMS پیدا نشد", Toast.LENGTH_LONG).show();
            return;
        }
        openNotificationSettings(smsPackage);
    }

    private void openNotificationSettings(String packageName) {
        Intent settings = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        settings.putExtra(Settings.EXTRA_APP_PACKAGE, packageName);
        try {
            startActivity(settings);
        } catch (Exception ex) {
            Toast.makeText(this, "تنظیمات اعلان در دسترس نیست", Toast.LENGTH_LONG).show();
        }
    }

    private void runLocalTest() {
        String body = testMessage.getText().toString();
        if (body.trim().isEmpty()) {
            testResult.setText("ابتدا یک متن نمونه وارد کنید.");
            return;
        }
        if (SmsFilter.shouldSuppress(this, body)) {
            testResult.setText("مسدود شد: هیچ اعلانی برای این متن ساخته نشد.");
            return;
        }
        boolean sent = SmsNotifications.show(this, "آزمایش", body);
        testResult.setText(sent ? "مجاز: اعلان آزمایشی نمایش داده شد."
                : "مجاز، ولی اعلان ساخته نشد. مجوز/تنظیمات اعلان را بررسی کنید.");
    }
}
