package dev.nrzs.usagewidget;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/** Widget preview plus the full breakdown: where the hours actually went. */
public class MainActivity extends Activity {

    private static final int BG = 0xFF14142E;
    private static final int CARD = 0xFF23233F;
    private static final int MUTED = 0xFF9A9AC2;

    private LinearLayout content;
    private boolean showAllApps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(48), dp(22), dp(40));
        scroll.addView(content);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        UsageData data = UsageData.load(this);
        content.removeAllViews();

        content.addView(text("Screen Time", 32, true, Color.WHITE, Gravity.LEFT));
        content.addView(text("Today's usage, in full", 15, false, MUTED, Gravity.LEFT));

        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int size = Math.min(getResources().getDisplayMetrics().widthPixels - dp(44), dp(360));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.topMargin = dp(22);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        preview.setLayoutParams(lp);
        preview.setImageBitmap(WidgetRender.render(data, 880, Settings.categoriesMode(this)));
        content.addView(preview);

        if (!data.granted) {
            TextView note = text("Usage access is off, so the widget can't read "
                    + "today's screen time yet.", 15, false, MUTED, Gravity.CENTER);
            note.setPadding(0, dp(24), 0, dp(14));
            content.addView(note);
            Button grant = new Button(this);
            grant.setText("Grant usage access");
            grant.setAllCaps(false);
            grant.setOnClickListener(v ->
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
            content.addView(grant);
            UsageWidgetProvider.refreshAll(this);
            return;
        }

        // Widget mode toggle: top apps vs categories.
        LinearLayout toggleRow = new LinearLayout(this);
        toggleRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        trlp.topMargin = dp(18);
        toggleRow.setLayoutParams(trlp);
        boolean catMode = Settings.categoriesMode(this);
        Button appsBtn = new Button(this);
        appsBtn.setAllCaps(false);
        appsBtn.setText(catMode ? "Widget: Apps" : "Widget: Apps ✓");
        appsBtn.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        appsBtn.setOnClickListener(v -> {
            Settings.setCategoriesMode(this, false);
            UsageWidgetProvider.refreshAll(this);
            onResume();
        });
        Button catsBtn = new Button(this);
        catsBtn.setAllCaps(false);
        catsBtn.setText(catMode ? "Widget: Categories ✓" : "Widget: Categories");
        catsBtn.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        catsBtn.setOnClickListener(v -> {
            Settings.setCategoriesMode(this, true);
            UsageWidgetProvider.refreshAll(this);
            onResume();
        });
        toggleRow.addView(appsBtn);
        toggleRow.addView(catsBtn);
        content.addView(toggleRow);

        long ent = Settings.entertainmentMillis(data);
        if (ent > Settings.ENTERTAINMENT_LIMIT_MS) {
            TextView warn = text("⚠ Entertainment is at " + UsageData.fmt(ent)
                    + " today — over your 3h limit.", 16, true,
                    0xFFFF9F0A, Gravity.CENTER);
            warn.setPadding(dp(8), dp(18), dp(8), 0);
            content.addView(warn);
        }
        Settings.checkEntertainmentWarning(this, data);
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    android.Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        // Headline stats card.
        LinearLayout stats = card();
        long accounted = 0;
        for (UsageData.Entry e : data.top) accounted += e.millis;
        long other = Math.max(0, data.totalMillis - accounted);
        stats.addView(statRow("Total today", UsageData.fmt(data.totalMillis)));
        stats.addView(statRow("Top 3 apps", UsageData.fmt(accounted)));
        stats.addView(statRow("Everything else", UsageData.fmt(other)
                + "  (" + Math.max(0, data.all.size() - 3) + " apps)"));
        stats.addView(statRow("Yesterday", UsageData.fmt(data.yesterdayMillis)
                + delta(data)));
        stats.addView(statRow("Pickups", String.valueOf(data.pickups)));
        stats.addView(statRow("Apps used", String.valueOf(data.all.size())));
        content.addView(stats);

        content.addView(sectionTitle("Hourly activity"));
        LinearLayout graphCard = card();
        graphCard.addView(new HourlyGraphView(this, data));
        content.addView(graphCard);

        if (!data.categories.isEmpty()) {
            content.addView(sectionTitle("Categories"));
            LinearLayout cats = card();
            for (Object[] c : data.categories) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, dp(7), 0, dp(7));
                TextView name = text((String) c[0], 17, true, (Integer) c[1], Gravity.LEFT);
                name.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(name);
                row.addView(text(UsageData.fmt((Long) c[2]), 16, false,
                        Color.WHITE, Gravity.RIGHT));
                cats.addView(row);
            }
            content.addView(cats);
        }

        // Full app list with proportional bars.
        content.addView(sectionTitle("Most used"));
        LinearLayout apps = card();
        long max = data.all.isEmpty() ? 1 : data.all.get(0).millis;
        int shown = showAllApps ? data.all.size() : Math.min(12, data.all.size());
        for (int i = 0; i < shown; i++) {
            UsageData.Entry e = data.all.get(i);
            apps.addView(appRow(e, i, max, data.totalMillis));
        }
        if (data.all.size() > 12) {
            long rest = 0;
            for (int i = 12; i < data.all.size(); i++) rest += data.all.get(i).millis;
            Button toggle = new Button(this);
            toggle.setAllCaps(false);
            toggle.setText(showAllApps
                    ? "Show less"
                    : "Show all " + data.all.size() + " apps  (+"
                            + (data.all.size() - 12) + " more · "
                            + UsageData.fmt(rest) + ")");
            toggle.setOnClickListener(v -> {
                showAllApps = !showAllApps;
                onResume();
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(12);
            toggle.setLayoutParams(blp);
            apps.addView(toggle);
        }
        content.addView(apps);

        TextView hint = text("Add the Screen Time widget from your launcher's "
                + "widget picker. It refreshes every 15 minutes while you're "
                + "awake, and stays silent 23:30-06:30.",
                13, false, MUTED, Gravity.CENTER);
        hint.setPadding(dp(8), dp(22), dp(8), 0);
        content.addView(hint);

        UsageWidgetProvider.refreshAll(this);
    }

    private String delta(UsageData data) {
        if (data.yesterdayMillis <= 0) return "";
        long diff = data.totalMillis - data.yesterdayMillis;
        int pct = (int) Math.round(diff * 100.0 / data.yesterdayMillis);
        return String.format(Locale.US, "  (%s%d%%)", pct >= 0 ? "+" : "", pct);
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(22));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        card.setLayoutParams(lp);
        return card;
    }

    private View statRow(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(7), 0, dp(7));
        TextView l = text(label, 16, false, MUTED, Gravity.LEFT);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(l);
        row.addView(text(value, 16, true, Color.WHITE, Gravity.RIGHT));
        return row;
    }

    private View appRow(UsageData.Entry e, int rank, long max, long total) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(8), 0, dp(8));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        try {
            icon.setImageDrawable(getPackageManager().getApplicationIcon(e.pkg));
        } catch (Exception ignored) {
        }
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(34), dp(34));
        icon.setLayoutParams(ilp);
        row.addView(icon);

        TextView name = text(e.label, 17, false, Color.WHITE, Gravity.LEFT);
        name.setPadding(dp(12), 0, 0, 0);
        name.setSingleLine(true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(name);

        int pct = total > 0 ? (int) Math.round(e.millis * 100.0 / total) : 0;
        row.addView(text(UsageData.fmt(e.millis) + " · " + pct + "%",
                15, false, MUTED, Gravity.RIGHT));
        wrap.addView(row);

        // Proportional bar under the row.
        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(5));
        tp.topMargin = dp(7);
        tp.leftMargin = dp(46);
        track.setLayoutParams(tp);
        View fill = new View(this);
        GradientDrawable fd = new GradientDrawable();
        fd.setColor(UsageData.RANK_COLORS[Math.min(rank, 3)]);
        fd.setCornerRadius(dp(3));
        fill.setBackground(fd);
        float frac = max > 0 ? e.millis / (float) max : 0f;
        fill.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(frac, 0.01f)));
        View rest = new View(this);
        rest.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1f - frac, 0.01f)));
        track.addView(fill);
        track.addView(rest);
        wrap.addView(track);
        return wrap;
    }

    private TextView sectionTitle(String s) {
        TextView tv = text(s, 20, true, Color.WHITE, Gravity.LEFT);
        tv.setPadding(dp(2), dp(26), 0, 0);
        return tv;
    }

    private TextView text(String s, int sp, boolean bold, int color, int gravity) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(gravity);
        return tv;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
