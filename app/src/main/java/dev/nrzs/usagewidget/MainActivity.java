package dev.nrzs.usagewidget;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Single-purpose: grant usage access, preview today's total. Nothing else. */
public class MainActivity extends Activity {

    private TextView status;
    private TextView total;
    private TextView topApps;
    private Button grant;
    private ImageView preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(28), dp(64), dp(28), dp(28));

        TextView title = text("Screen Time", 30, true, Color.WHITE);
        TextView sub = text("Apple-style usage widget", 15, false, 0xFF9A9AC2);
        total = text("0m", 56, true, Color.WHITE);
        total.setPadding(0, dp(36), 0, 0);
        TextView today = text("Today", 15, false, 0xFF9A9AC2);
        topApps = text("", 16, false, 0xFFF2F2FA);
        topApps.setPadding(0, dp(28), 0, 0);
        topApps.setLineSpacing(dp(6), 1f);
        status = text("", 14, false, 0xFF9A9AC2);
        status.setPadding(0, dp(28), 0, dp(16));
        status.setGravity(Gravity.CENTER);

        grant = new Button(this);
        grant.setText("Grant usage access");
        grant.setAllCaps(false);
        grant.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));

        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int size = Math.min(getResources().getDisplayMetrics().widthPixels - dp(56), dp(340));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.topMargin = dp(28);
        preview.setLayoutParams(lp);

        root.addView(title);
        root.addView(sub);
        root.addView(preview);
        root.addView(total);
        root.addView(today);
        root.addView(topApps);
        root.addView(status);
        root.addView(grant);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        UsageData data = UsageData.load(this);
        preview.setImageBitmap(WidgetRender.render(data, 880));
        total.setText(UsageData.fmt(data.totalMillis));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < data.top.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(data.top.get(i).label)
              .append("  ·  ")
              .append(UsageData.fmt(data.top.get(i).millis));
        }
        topApps.setText(sb.toString());
        if (data.granted) {
            status.setText("Usage access granted. Add the Screen Time widget "
                    + "from your launcher's widget picker.");
            grant.setVisibility(View.GONE);
        } else {
            status.setText("Usage access is off, so the widget can't read "
                    + "today's screen time yet.");
            grant.setVisibility(View.VISIBLE);
        }
        UsageWidgetProvider.refreshAll(this);
    }

    private TextView text(String s, int sp, boolean bold, int color) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
