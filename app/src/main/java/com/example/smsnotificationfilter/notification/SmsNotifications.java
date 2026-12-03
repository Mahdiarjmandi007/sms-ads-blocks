package com.example.smsnotificationfilter.notification;

import com.example.smsnotificationfilter.R;
import com.example.smsnotificationfilter.filter.SmsFilter;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.ContactsContract;

import java.util.concurrent.ThreadLocalRandom;

public final class SmsNotifications {
    private static final String CHANNEL_ID = "allowed_sms_v1";

    private SmsNotifications() {}

    public static void ensureChannel(Context context) {
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "پیامک‌های مجاز", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("اعلان پیامک‌هایی که شامل عبارات فعال فیلتر نیستند");
        manager.createNotificationChannel(channel);
    }

    public static String resolveContactName(Context context, String phoneNumber) {
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) {
            return null;
        }
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            return null;
        }

        Uri lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber.trim()));
        String[] projection = new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME};

        try (Cursor cursor = context.getContentResolver().query(
                lookupUri, projection, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String displayName = cursor.getString(0);
                if (displayName != null && !displayName.trim().isEmpty()) {
                    return displayName.trim();
                }
            }
        } catch (Exception ignored) {
            // Fall back to raw sender address if contact lookup fails
        }
        return null;
    }

    public static boolean show(Context context, String sender, String body) {
        if (SmsFilter.shouldSuppress(context, body)) return false;
        if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return false;
        }

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        ensureChannel(context);

        String safeSender = (sender == null || sender.trim().isEmpty())
                ? "شماره ناشناس"
                : sender.trim();
        String contactName = resolveContactName(context, safeSender);
        String title = (contactName != null) ? contactName : safeSender;

        int notificationId = ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
        Intent openSms = new Intent(Intent.ACTION_SENDTO,
                Uri.fromParts("smsto", safeSender, null));
        openSms.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, notificationId, openSms,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder builder = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_sms)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);

        if (contactName != null && !contactName.equals(safeSender)) {
            builder.setSubText(safeSender);
        }

        manager.notify(notificationId, builder.build());
        return true;
    }
}
