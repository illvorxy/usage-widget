package dev.nrzs.usagewidget;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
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
        final String pkg;
        final String label;
        final long millis;
        final int category;
        Entry(String pkg, String label, long millis) {
            this(pkg, label, millis, ApplicationInfo.CATEGORY_UNDEFINED);
        }
        Entry(String pkg, String label, long millis, int category) {
            this.pkg = pkg; this.label = label;
            this.millis = millis; this.category = category;
        }
    }

    /** Android app category -> Apple Screen Time category name. */
    static String categoryName(int category) {
        switch (category) {
            case ApplicationInfo.CATEGORY_GAME: return "Games";
            case ApplicationInfo.CATEGORY_AUDIO:
            case ApplicationInfo.CATEGORY_VIDEO:
            case ApplicationInfo.CATEGORY_IMAGE: return "Entertainment";
            case ApplicationInfo.CATEGORY_SOCIAL: return "Social";
            case ApplicationInfo.CATEGORY_NEWS: return "Reading & Reference";
            case ApplicationInfo.CATEGORY_MAPS: return "Navigation";
            case ApplicationInfo.CATEGORY_PRODUCTIVITY: return "Productivity & Finance";
            case ApplicationInfo.CATEGORY_ACCESSIBILITY: return "Utilities";
            default: return "Other";
        }
    }

    static int categoryColor(String name) {
        switch (name) {
            case "Entertainment": return 0xFF64D2FF;
            case "Social": return 0xFFFF6482;
            case "Games": return 0xFFFF9F0A;
            case "Productivity & Finance": return 0xFF30D158;
            case "Utilities": return 0xFF0A84FF;
            case "Reading & Reference": return 0xFFBF5AF2;
            case "Navigation": return 0xFFFFD60A;
            default: return 0xFF8E8E93;
        }
    }

    final boolean granted;
    final long totalMillis;
    final List<Entry> top; // up to 3, descending
    List<Entry> all = new ArrayList<>(); // every app today, descending
    /** Apple-style category totals, descending: name, colour, millis. */
    final List<Object[]> categories = new ArrayList<>();
    long yesterdayMillis;
    int pickups; // screen-interactive events today
    /** Foreground millis per hour, split top1/top2/top3/other. */
    final long[][] hourly = new long[24][4];
    /** Same, stacked by top-3 category instead of top-3 app. */
    final long[][] hourlyCat = new long[24][4];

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
            entries.add(new Entry(e.getKey(), label(pm, e.getKey()), e.getValue(), categoryOf(pm, e.getKey())));
        }
        entries.sort((a, b) -> Long.compare(b.millis, a.millis));
        List<Entry> top = entries.size() > 3 ? entries.subList(0, 3) : entries;
        UsageData data = new UsageData(true, total, new ArrayList<>(top));
        data.all = entries;
        Map<String, Long> byCategory = new HashMap<>();
        for (Entry e : entries) {
            byCategory.merge(categoryName(e.category), e.millis, Long::sum);
        }
        List<Map.Entry<String, Long>> cats = new ArrayList<>(byCategory.entrySet());
        cats.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Long> c : cats) {
            data.categories.add(new Object[]{c.getKey(),
                    categoryColor(c.getKey()), c.getValue()});
        }
        data.fillHourly(ctx, usm, start, now, homePkg);
        data.yesterdayMillis = yesterdayFromEvents(ctx, usm, start, homePkg);
        return data;
    }

    /** Yesterday's foreground total from resume/pause events.
     *  INTERVAL_DAILY buckets overlap into today, so buckets lie here. */
    private static long yesterdayFromEvents(Context ctx, UsageStatsManager usm,
                                            long todayStart, String homePkg) {
        long yStart = todayStart - 86_400_000L;
        UsageEvents events = usm.queryEvents(yStart, todayStart);
        if (events == null) return 0;
        Map<String, Long> resumedAt = new HashMap<>();
        long total = 0;
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            String pkg = e.getPackageName();
            if (pkg == null || pkg.equals(ctx.getPackageName())
                    || pkg.equals(homePkg) || pkg.equals("com.android.systemui")) continue;
            if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                resumedAt.put(pkg, e.getTimeStamp());
            } else if (e.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED
                    || e.getEventType() == UsageEvents.Event.ACTIVITY_STOPPED) {
                Long from = resumedAt.remove(pkg);
                if (from != null && e.getTimeStamp() > from) {
                    total += e.getTimeStamp() - Math.max(from, yStart);
                }
            }
        }
        for (long from : resumedAt.values()) {
            total += todayStart - Math.max(from, yStart);
        }
        return total;
    }

    /** Apple-style hourly chart data from foreground/resume-pause events. */
    private void fillHourly(Context ctx, UsageStatsManager usm,
                            long start, long now, String homePkg) {
        UsageEvents events = usm.queryEvents(start, now);
        if (events == null) return;
        Map<String, Long> resumedAt = new HashMap<>();
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            if (e.getEventType() == UsageEvents.Event.SCREEN_INTERACTIVE) {
                pickups++;
                continue;
            }
            String pkg = e.getPackageName();
            if (pkg == null || pkg.equals(ctx.getPackageName())
                    || pkg.equals(homePkg) || pkg.equals("com.android.systemui")) continue;
            if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                resumedAt.put(pkg, e.getTimeStamp());
            } else if (e.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED
                    || e.getEventType() == UsageEvents.Event.ACTIVITY_STOPPED) {
                Long from = resumedAt.remove(pkg);
                if (from != null) addInterval(pkg, from, e.getTimeStamp(), start);
            }
        }
        for (Map.Entry<String, Long> open : resumedAt.entrySet()) {
            addInterval(open.getKey(), open.getValue(), now, start);
        }
    }

    private void addInterval(String pkg, long from, long to, long dayStart) {
        if (to <= from) return;
        int slot = 3;
        for (int i = 0; i < top.size(); i++) {
            if (top.get(i).pkg.equals(pkg)) { slot = i; break; }
        }
        int catSlot = 3;
        String catName = null;
        for (Entry e : all) {
            if (e.pkg.equals(pkg)) { catName = categoryName(e.category); break; }
        }
        if (catName != null) {
            for (int i = 0; i < Math.min(3, categories.size()); i++) {
                if (categories.get(i)[0].equals(catName)) { catSlot = i; break; }
            }
        }
        long cursor = Math.max(from, dayStart);
        while (cursor < to) {
            int hour = (int) ((cursor - dayStart) / 3_600_000L);
            if (hour < 0 || hour > 23) break;
            long hourEnd = dayStart + (hour + 1) * 3_600_000L;
            long segmentEnd = Math.min(to, hourEnd);
            hourly[hour][slot] += segmentEnd - cursor;
            hourlyCat[hour][catSlot] += segmentEnd - cursor;
            cursor = segmentEnd;
        }
    }

    private static int categoryOf(PackageManager pm, String pkg) {
        try {
            return pm.getApplicationInfo(pkg, 0).category;
        } catch (Exception ex) {
            return ApplicationInfo.CATEGORY_UNDEFINED;
        }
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

}
