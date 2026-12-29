package dev.nrzs.usagewidget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * The whole widget is one square bitmap, drawn 1:1 after Apple's Screen
 * Time widget: simple black transparency, avatar + total, hourly stacked
 * bar chart, top-3 legend. Rendering as a bitmap means the launcher can
 * give us any cell shape it wants (Xiaomi stretches 2x2 wider than tall)
 * and the card stays perfectly square, centred, never stretched.
 */
final class WidgetRender {
    private static final int S = 880;

    static Bitmap render(UsageData data) {
        Bitmap bmp = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Simple black transparency, iOS widget corner radius.
        p.setColor(0xB3000000);
        c.drawRoundRect(new RectF(0, 0, S, S), S * 0.205f, S * 0.205f, p);

        float pad = 64f;

        // Avatar circle + total, like Apple.
        p.setColor(0xFF48484A);
        c.drawCircle(pad + 44, pad + 44, 44, p);
        p.setColor(0xFFFFFFFF);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(44f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("M", pad + 44, pad + 44 + 16, p);

        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.setTextSize(76f);
        c.drawText(UsageData.fmt(data.totalMillis), pad + 112, pad + 70, p);

        if (!data.granted) {
            p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            p.setTextSize(40f);
            p.setColor(0xFFAEAEB2);
            c.drawText("Tap to grant", pad, S * 0.52f, p);
            c.drawText("usage access", pad, S * 0.52f + 52, p);
            return bmp;
        }

        // Hourly stacked chart, 00-24, Apple rank colours.
        float chartLeft = pad;
        float chartRight = S - pad;
        float chartTop = S * 0.30f;
        float chartBottom = S * 0.62f;
        long maxHour = 1;
        for (int h = 0; h < 24; h++) {
            long sum = 0;
            for (int k = 0; k < 4; k++) sum += data.hourly[h][k];
            if (sum > maxHour) maxHour = sum;
        }
        float slot = (chartRight - chartLeft) / 24f;
        float barW = slot * 0.62f;
        for (int h = 0; h < 24; h++) {
            float x = chartLeft + h * slot + (slot - barW) / 2f;
            float y = chartBottom;
            for (int k = 0; k < 4; k++) {
                long v = data.hourly[h][k];
                if (v <= 0) continue;
                float bh = (chartBottom - chartTop) * (v / (float) maxHour);
                if (bh < 4f) bh = 4f;
                p.setColor(UsageData.RANK_COLORS[k]);
                c.drawRoundRect(new RectF(x, y - bh, x + barW, y),
                        barW / 2f, barW / 2f, p);
                y -= bh;
            }
        }
        // Baseline + hour labels.
        p.setColor(0x33FFFFFF);
        c.drawRect(chartLeft, chartBottom + 2, chartRight, chartBottom + 4, p);
        p.setColor(0xFF8E8E93);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setTextSize(30f);
        String[] labels = {"00", "06", "12", "18"};
        for (int i = 0; i < labels.length; i++) {
            float x = chartLeft + (chartRight - chartLeft) * (i * 6) / 24f;
            c.drawText(labels[i], x, chartBottom + 44, p);
        }

        // Top-3 legend: colour dot, name, time right-aligned.
        float rowY = S * 0.76f;
        for (int i = 0; i < data.top.size(); i++) {
            UsageData.Entry e = data.top.get(i);
            p.setColor(UsageData.RANK_COLORS[i]);
            c.drawCircle(pad + 10, rowY - 14, 10, p);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(40f);
            p.setTextAlign(Paint.Align.LEFT);
            String name = ellipsize(p, e.label, S - pad * 2 - 220);
            c.drawText(name, pad + 40, rowY, p);
            p.setColor(0xFFAEAEB2);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(UsageData.fmt(e.millis), S - pad, rowY, p);
            p.setTextAlign(Paint.Align.LEFT);
            rowY += 62f;
        }
        return bmp;
    }

    private static String ellipsize(Paint p, String s, float maxWidth) {
        if (p.measureText(s) <= maxWidth) return s;
        while (s.length() > 1 && p.measureText(s + "…") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
