package dev.nrzs.usagewidget;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Widget display mode + the entertainment-over-3h warning. */
final class Settings {
    private static final String PREFS = "usage_widget";
    private static final String KEY_CATEGORIES = "widget_categories";
    private static final String KEY_WARNED_DAY = "entertainment_warned_day";
    static final long ENTERTAINMENT_LIMIT_MS = 3 * 3_600_000L;

    private Settings() {
    }

    static boolean categoriesMode(Context ctx) {
        return prefs(ctx).getBoolean(KEY_CATEGORIES, false);
    }

    static void setCategoriesMode(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean(KEY_CATEGORIES, on).apply();
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static long entertainmentMillis(UsageData data) {
        for (Object[] c : data.categories) {
            if ("Entertainment".equals(c[0])) return (Long) c[2];
        }
        return 0;
    }

    /** Notify once per day when entertainment passes 3 hours. */
    static void checkEntertainmentWarning(Context ctx, UsageData data) {
        long ent = entertainmentMillis(data);
        if (ent <= ENTERTAINMENT_LIMIT_MS) return;
        Calendar now = Calendar.getInstance();
        int day = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
        if (prefs(ctx).getInt(KEY_WARNED_DAY, 0) == day) return;
        prefs(ctx).edit().putInt(KEY_WARNED_DAY, day).apply();

        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(
                "screen_time", "Screen Time", NotificationManager.IMPORTANCE_DEFAULT));
        Notification n = new Notification.Builder(ctx, "screen_time")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("Entertainment over 3 hours")
                .setContentText("You've spent " + UsageData.fmt(ent)
                        + " on entertainment today.")
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(1, n);
        } catch (SecurityException ignored) {
            // Notification permission not granted; in-app banner still shows.
        }
    }
}
