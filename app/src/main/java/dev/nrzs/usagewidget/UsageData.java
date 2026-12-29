package dev.nrzs.usagewidget;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Process;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Today's foreground usage, read straight from UsageStatsManager. No deps. */
final class UsageData {
    static final int[] RANK_COLORS = {0xFF0A84FF, 0xFF64D2FF, 0xFFFF9F0A, 0xFF8E8EA8};

    static final class Entry {
        final String label;
        final long millis;
        Entry(String label, long millis) { this.label = label; this.millis = millis; }
    }

    final boolean granted;
    final long totalMillis;
    final List<Entry> top; // up to 3, descending

    private UsageData(boolean granted, long totalMillis, List<Entry> top) {
        this.granted = granted;
        this.totalMillis = totalMillis;
        this.top = top;
    }

    static boolean hasAccess(Context ctx) {
        AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
        int mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), ctx.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    static UsageData load(Context ctx) {
        if (!hasAccess(ctx)) return new UsageData(false, 0, new ArrayList<>());
        UsageStatsManager usm =
                (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long start = cal.getTimeInMillis();
        long now = System.currentTimeMillis();

        // Home screen isn't screen time (Apple excludes it too).
        String homePkg = null;
        android.content.Intent home = new android.content.Intent(
                android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_HOME);
        android.content.pm.ResolveInfo resolved = ctx.getPackageManager()
                .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolved != null && resolved.activityInfo != null) {
            homePkg = resolved.activityInfo.packageName;
        }

        Map<String, Long> byPkg = new HashMap<>();
        List<UsageStats> stats =
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now);
        if (stats != null) {
            for (UsageStats s : stats) {
                long fg = s.getTotalTimeInForeground();
                if (fg < 30_000) continue; // ignore <30s noise
                String pkg = s.getPackageName();
                if (pkg.equals(ctx.getPackageName())) continue;
                if (pkg.equals(homePkg)) continue;
                if (pkg.equals("com.android.systemui")) continue;
                byPkg.merge(pkg, fg, Long::sum);
            }
        }

        PackageManager pm = ctx.getPackageManager();
        List<Entry> entries = new ArrayList<>();
        long total = 0;
        for (Map.Entry<String, Long> e : byPkg.entrySet()) {
            total += e.getValue();
            entries.add(new Entry(label(pm, e.getKey()), e.getValue()));
        }
        entries.sort((a, b) -> Long.compare(b.millis, a.millis));
        List<Entry> top = entries.size() > 3 ? entries.subList(0, 3) : entries;
        return new UsageData(true, total, new ArrayList<>(top));
    }

    private static String label(PackageManager pm, String pkg) {
        try {
            ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(info);
            if (label != null && label.length() > 0) return label.toString();
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        int dot = pkg.lastIndexOf('.');
        String tail = dot >= 0 ? pkg.substring(dot + 1) : pkg;
        return tail.isEmpty() ? pkg
                : Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
    }

    static String fmt(long millis) {
        long mins = millis / 60_000;
        if (mins == 0 && millis > 0) return "<1m";
        if (mins < 60) return mins + "m";
        long h = mins / 60;
        long m = mins % 60;
        return m == 0 ? h + "h" : h + "h " + m + "m";
    }

    /** Apple-style stacked bar: rank colours, remainder grey, rounded ends. */
    Bitmap stackedBar(int widthPx, int heightPx) {
        Bitmap bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = heightPx / 2f;
        RectF track = new RectF(0, 0, widthPx, heightPx);
        paint.setColor(0x33FFFFFF);
        canvas.drawRoundRect(track, r, r, paint);
        if (totalMillis <= 0) return bmp;

        canvas.save();
        canvas.clipRect(0, 0, widthPx, heightPx);
        float x = 0;
        long accounted = 0;
        for (int i = 0; i < top.size(); i++) {
            float w = widthPx * (top.get(i).millis / (float) totalMillis);
            paint.setColor(RANK_COLORS[i]);
            canvas.drawRect(x, 0, x + w, heightPx, paint);
            x += w;
            accounted += top.get(i).millis;
        }
        if (accounted < totalMillis) {
            paint.setColor(RANK_COLORS[3]);
            canvas.drawRect(x, 0, widthPx, heightPx, paint);
        }
        canvas.restore();
        // Re-round the ends by clearing corners is overkill at 7dp; the track
        // shows through only where segments are absent.
        return bmp;
    }
}
