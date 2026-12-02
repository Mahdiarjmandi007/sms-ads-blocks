package com.example.smsnotificationfilter;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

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
        channel.setDescription("اعلان پیامک‌هایی که عبارت لغو11 یا لغو 11 ندارند");
        manager.createNotificationChannel(channel);
    }

    public static boolean show(Context context, String sender, String body) {
        if (SmsFilter.shouldSuppress(body)) return false;
        if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            return false;
        }

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        ensureChannel(context);

        int notificationId = ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
        Intent openSms = new Intent(Intent.ACTION_SENDTO,
                Uri.fromParts("smsto", sender, null));
        openSms.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, notificationId, openSms,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("پیامک از " + sender)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build();

        manager.notify(notificationId, notification);
        return true;
    }
}
