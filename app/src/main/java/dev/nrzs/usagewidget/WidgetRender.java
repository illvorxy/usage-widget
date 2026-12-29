package dev.nrzs.usagewidget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.List;
import java.util.Locale;

/**
 * 1:1 Apple Screen Time widget, drawn as one square bitmap (fitCenter in
 * the host, so it never stretches). Design by Alex Ward's Muse from
 * Michał's reference screenshot: dark warm-gray card (#3A3A3C -> #2C2C2E,
 * iOS tertiarySystemBackground/systemGray4), gradient edge highlight
 * strongest at the top, regular-weight SF-like type, quiet gridlines with
 * 60m/30m/0 right-side labels, dashed verticals, fixed 60m y-scale.
 */
public final class WidgetRender {
    private WidgetRender() {}

    private static final int[] RANK = {
            0xFF0A84FF, 0xFF64D2FF, 0xFFFF9F0A, 0xFF8E8E93
    };
    private static final int LABEL = 0xFFFFFFFF;
    private static final int SECONDARY = 0x99EBEBF5;
    private static final int EMPTY_TEXT = 0xFFAEAEB2;
    private static final int AXIS = 0xFF8E8E93;
    private static final int GRID = 0x66545458;

    private static final Typeface REGULAR =
            Typeface.create("sans-serif", Typeface.NORMAL);
    private static final Typeface MEDIUM =
            Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface LIGHT =
            Typeface.create("sans-serif-light", Typeface.NORMAL);

    public static Bitmap render(UsageData data, int S) {
        return render(data, S, false);
    }

    public static Bitmap render(UsageData data, int S, boolean categoriesMode) {
        Bitmap bmp = Bitmap.createBitmap(
                S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        drawCard(c, S);
        if (data == null || !data.granted) {
            drawEmpty(c, S);
        } else {
            drawHeader(c, S, data);
            if (categoriesMode) {
                int[] colors = new int[4];
                for (int i = 0; i < 4; i++) {
                    colors[i] = i < data.categories.size()
                            ? (Integer) data.categories.get(i)[1] : RANK[3];
                }
                drawChart(c, S, data.hourlyCat, 0.330f, 0.610f, colors);
                drawCategoryLegend(c, S, data);
            } else {
                drawChart(c, S, data.hourly, 0.330f, 0.610f);
                drawLegend(c, S, data);
            }
        }
        drawEdge(c, S);
        return bmp;
    }

    private static Paint paint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        return p;
    }

    private static RectF cardRect(int S) {
        float inset = Math.max(1f, S * 0.0015f);
        return new RectF(inset, inset, S - inset, S - inset);
    }

    private static void drawCard(Canvas c, int S) {
        RectF r = cardRect(S);
        float radius = S * 0.13f;
        Paint p = paint(0xF23A3A3C);
        p.setShader(new LinearGradient(0, 0, S, S,
                new int[]{0xF23A3A3C, 0xF2323234, 0xF22C2C2E},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, p);

        Path clip = new Path();
        clip.addRoundRect(r, radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        Paint sheen = paint(0x14FFFFFF);
        sheen.setShader(new LinearGradient(0, 0, 0, S * 0.22f,
                0x14FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, S, S * 0.22f, sheen);
        c.restore();
    }

    private static void drawEdge(Canvas c, int S) {
        float w = Math.max(1.5f, S * 0.0028f);
        RectF r = cardRect(S);
        r.inset(w / 2f, w / 2f);
        Paint p = paint(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setShader(new LinearGradient(0, 0, 0, S,
                new int[]{0x73FFFFFF, 0x1AFFFFFF,
                        0x0DFFFFFF, 0x26FFFFFF},
                new float[]{0f, 0.35f, 0.75f, 1f},
                Shader.TileMode.CLAMP));
        float radius = S * 0.13f;
        c.drawRoundRect(r, radius, radius, p);
    }

    private static void drawHeader(
            Canvas c, int S, UsageData data) {
        float tx = S * 0.09f;
        Paint total = paint(LABEL);
        total.setTypeface(MEDIUM);
        total.setTextSize(S * 0.150f);
        total.setLetterSpacing(-0.01f);
        c.drawText(UsageData.fmt(data.totalMillis),
                tx, S * 0.175f, total);

        Paint sub = paint(SECONDARY);
        sub.setTypeface(MEDIUM);
        sub.setTextSize(S * 0.076f);
        c.drawText("Screen Time", tx, S * 0.252f, sub);
    }

    private static void drawChart(Canvas c, int S,
            long[][] hourly, float topFrac, float bottomFrac) {
        drawChart(c, S, hourly, topFrac, bottomFrac, RANK);
    }

    private static void drawChart(Canvas c, int S,
            long[][] hourly, float topFrac, float bottomFrac, int[] colors) {
        float left = S * 0.09f;
        float right = S * 0.795f;
        float top = S * topFrac;
        float bottom = S * bottomFrac;

        Paint grid = paint(GRID);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Math.max(1f, S * 0.0016f));

        Paint axis = paint(AXIS);
        axis.setTypeface(REGULAR);
        axis.setTypeface(MEDIUM);
        axis.setTextSize(S * 0.064f);

        String[] yLabels = {"60m", "30m", "0"};
        for (int i = 0; i < 3; i++) {
            float y = top + (bottom - top) * i / 2f;
            c.drawLine(left, y, right, y, grid);
            axis.setTextAlign(Paint.Align.LEFT);
            c.drawText(yLabels[i], right + S * 0.018f,
                    y + S * 0.012f, axis);
        }

        Paint dashed = paint(GRID);
        dashed.setStyle(Paint.Style.STROKE);
        dashed.setStrokeWidth(Math.max(1f, S * 0.0016f));
        dashed.setPathEffect(new DashPathEffect(
                new float[]{S * 0.006f, S * 0.007f}, 0f));

        axis.setTextAlign(Paint.Align.CENTER);
        for (int h = 0; h <= 24; h += 6) {
            float x = left + (right - left) * h / 24f;
            c.drawLine(x, top, x, bottom, dashed);
            if (h < 24) {
                c.drawText(String.format(Locale.US, "%02d", h),
                        x, bottom + S * 0.055f, axis);
            }
        }

        if (hourly != null) {
            drawBars(c, S, hourly, left, right, top, bottom, colors);
        }
    }

    private static void drawBars(Canvas c, int S,
            long[][] hourly, float left, float right,
            float top, float bottom, int[] colors) {
        float slot = (right - left) / 24f;
        float barW = slot * 0.80f;
        float chartH = bottom - top;

        for (int h = 0; h < 24 && h < hourly.length; h++) {
            if (hourly[h] == null) continue;
            float totalMin = 0f;
            for (int r = 0; r < 4 && r < hourly[h].length; r++) {
                totalMin += hourly[h][r] / 60000f;
            }
            if (totalMin <= 0f) continue;

            float scale = totalMin > 60f ? 60f / totalMin : 1f;
            float barH = Math.min(totalMin, 60f) / 60f * chartH;
            float x = left + slot * h + (slot - barW) / 2f;

            Path silhouette = new Path();
            float corner = barW * 0.35f;
            silhouette.addRoundRect(
                    new RectF(x, bottom - barH, x + barW, bottom),
                    new float[]{corner, corner, corner, corner,
                            0f, 0f, 0f, 0f},
                    Path.Direction.CW);
            c.save();
            c.clipPath(silhouette);

            float yCursor = bottom;
            for (int r = 0; r < 4 && r < hourly[h].length; r++) {
                float mins = hourly[h][r] / 60000f;
                if (mins <= 0f) continue;
                float segH = mins * scale / 60f * chartH;
                c.drawRect(x, yCursor - segH,
                        x + barW, yCursor, paint(colors[r]));
                yCursor -= segH;
            }
            c.restore();
        }
    }

    private static void drawLegend(
            Canvas c, int S, UsageData data) {
        List<UsageData.Entry> top = data.top;
        if (top == null || top.isEmpty()) return;
        float pad = S * 0.09f;
        float right = S * 0.91f;
        float baseline = S * 0.745f;
        float step = S * 0.092f;

        Paint label = paint(LABEL);
        label.setTypeface(MEDIUM);
        label.setTextSize(S * 0.086f);

        Paint duration = paint(SECONDARY);
        duration.setTypeface(MEDIUM);
        duration.setTextSize(S * 0.086f);
        duration.setTextAlign(Paint.Align.RIGHT);

        int rows = Math.min(3, top.size());
        for (int i = 0; i < rows; i++) {
            UsageData.Entry e = top.get(i);
            float y = baseline + step * i;

            c.drawCircle(pad + S * 0.012f, y - S * 0.014f,
                    S * 0.014f, paint(RANK[i]));

            String dur = UsageData.fmt(e.millis);
            float labelX = pad + S * 0.042f;
            float avail = right - labelX
                    - duration.measureText(dur) - S * 0.03f;
            String text = e.label == null ? e.pkg : e.label;
            c.drawText(ellipsize(text, label, avail),
                    labelX, y, label);
            c.drawText(dur, right, y, duration);
        }
    }

    private static void drawCategoryLegend(Canvas c, int S, UsageData data) {
        float pad = S * 0.09f;
        float right = S * 0.91f;
        Paint label = paint(LABEL);
        label.setTypeface(MEDIUM);
        label.setTextSize(S * 0.086f);
        Paint duration = paint(SECONDARY);
        duration.setTypeface(MEDIUM);
        duration.setTextSize(S * 0.086f);
        duration.setTextAlign(Paint.Align.RIGHT);
        float baseline = S * 0.745f;
        float step = S * 0.092f;
        int rows = Math.min(3, data.categories.size());
        for (int i = 0; i < rows; i++) {
            Object[] cat = data.categories.get(i);
            float y = baseline + step * i;
            c.drawCircle(pad + S * 0.012f, y - S * 0.014f,
                    S * 0.014f, paint((Integer) cat[1]));
            String name = ellipsize((String) cat[0], label, S * 0.52f);
            c.drawText(name, pad + S * 0.042f, y, label);
            c.drawText(UsageData.fmt((Long) cat[2]), right, y, duration);
        }
    }

    private static String ellipsize(
            String text, Paint p, float avail) {
        if (text == null) return "";
        if (p.measureText(text) <= avail) return text;
        String out = text;
        while (out.length() > 1
                && p.measureText(out + "…") > avail) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "…";
    }

    private static void drawEmpty(Canvas c, int S) {
        Paint p = paint(EMPTY_TEXT);
        p.setTypeface(REGULAR);
        p.setTextSize(S * 0.090f);
        p.setLetterSpacing(-0.005f);

        float x = S * 0.09f;
        float baseline = S * 0.160f;
        float step = S * 0.092f;
        c.drawText("Turn on usage", x, baseline, p);
        c.drawText("access in", x, baseline + step, p);
        c.drawText("Settings.", x, baseline + step * 2f, p);

        drawChart(c, S, null, 0.400f, 0.700f);
    }
}
