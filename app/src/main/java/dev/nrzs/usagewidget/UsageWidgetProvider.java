package dev.nrzs.usagewidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;

import java.util.HashMap;
import java.util.Map;

public class UsageWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        UsageData data = UsageData.load(ctx);
        for (int id : ids) mgr.updateAppWidget(id, build(ctx, data));
    }

    static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, UsageWidgetProvider.class));
        if (ids.length == 0) return;
        UsageData data = UsageData.load(ctx);
        for (int id : ids) mgr.updateAppWidget(id, build(ctx, data));
    }

    /**
     * Xiaomi's launcher stretches a 2x2 widget wider than tall, so ship two
     * layouts and let the host pick by size: wide (total left, apps right)
     * and square (stacked). Nothing assumes a square cell.
     */
    private static RemoteViews build(Context ctx, UsageData data) {
        Map<SizeF, RemoteViews> views = new HashMap<>();
        views.put(new SizeF(110, 110), fill(ctx, data, R.layout.widget_square, 440, 440));
        views.put(new SizeF(190, 110), fill(ctx, data, R.layout.widget_wide, 760, 440));
        return new RemoteViews(views);
    }

    private static RemoteViews fill(Context ctx, UsageData data, int layout, int bgW, int bgH) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), layout);
        rv.setImageViewBitmap(R.id.bg, GlassBg.render(bgW, bgH));
        rv.setTextViewText(R.id.total, UsageData.fmt(data.totalMillis));
        rv.setImageViewBitmap(R.id.bar, data.stackedBar(600, 21));
        rv.setViewVisibility(R.id.empty, data.granted ? View.GONE : View.VISIBLE);

        int[] rows = {R.id.row1, R.id.row2, R.id.row3};
        int[] dots = {R.id.dot1, R.id.dot2, R.id.dot3};
        int[] names = {R.id.name1, R.id.name2, R.id.name3};
        int[] times = {R.id.time1, R.id.time2, R.id.time3};
        for (int i = 0; i < 3; i++) {
            if (i < data.top.size()) {
                rv.setViewVisibility(rows[i], View.VISIBLE);
                rv.setInt(dots[i], "setColorFilter", UsageData.RANK_COLORS[i]);
                rv.setTextViewText(names[i], data.top.get(i).label);
                rv.setTextViewText(times[i], UsageData.fmt(data.top.get(i).millis));
            } else {
                rv.setViewVisibility(rows[i], View.GONE);
            }
        }

        Intent open = new Intent(ctx, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.root, pi);
        return rv;
    }
}
