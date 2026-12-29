package dev.nrzs.usagewidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.util.Calendar;

/**
 * Widget refresh cadence: every 15 minutes while Michał is awake,
 * silent overnight. AppWidgetProvider's own updatePeriodMillis can't go
 * below 30 minutes, so an inexact alarm drives refreshes instead.
 * Sleep window 23:30-06:30 (he wakes ~06:20); the alarm still fires
 * then but skips the render and just reschedules.
 */
public class RefreshReceiver extends BroadcastReceiver {

    private static final long INTERVAL_MS = 15 * 60_000L;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (!isSleepWindow()) {
            UsageWidgetProvider.refreshAll(ctx);
        }
        schedule(ctx);
    }

    static boolean isSleepWindow() {
        Calendar now = Calendar.getInstance();
        int mins = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        return mins >= 23 * 60 + 30 || mins < 6 * 60 + 30;
    }

    static void schedule(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        Intent intent = new Intent(ctx, RefreshReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // Inexact + allow-while-idle: no exact-alarm permission needed,
        // Android batches it, battery cost is one bitmap render.
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + INTERVAL_MS, pi);
    }
}
