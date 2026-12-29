package dev.nrzs.usagewidget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.Locale;

/** Custom in-app hourly chart: stacked rank-colour bars on Apple's grid. */
final class HourlyGraphView extends View {
    private final UsageData data;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    HourlyGraphView(Context ctx, UsageData data) {
        super(ctx);
        this.data = data;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(w * 0.62f));
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth();
        float h = getHeight();
        float density = getResources().getDisplayMetrics().density;
        float left = 6 * density;
        float right = w - 44 * density;
        float top = 10 * density;
        float bottom = h - 30 * density;

        // Gridlines + y labels, fixed 60m scale like Apple.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density * 0.7f));
        paint.setColor(0x66545458);
        paint.setPathEffect(null);
        Paint axis = new Paint(Paint.ANTI_ALIAS_FLAG);
        axis.setColor(0xFF8E8E93);
        axis.setTextSize(13 * density);
        String[] yLabels = {"60m", "30m", "0"};
        for (int i = 0; i < 3; i++) {
            float y = top + (bottom - top) * i / 2f;
            c.drawLine(left, y, right, y, paint);
            c.drawText(yLabels[i], right + 8 * density, y + 4 * density, axis);
        }
        paint.setPathEffect(new DashPathEffect(
                new float[]{4 * density, 5 * density}, 0f));
        axis.setTextAlign(Paint.Align.CENTER);
        for (int hour = 0; hour <= 24; hour += 6) {
            float x = left + (right - left) * hour / 24f;
            c.drawLine(x, top, x, bottom, paint);
            if (hour < 24) {
                c.drawText(String.format(Locale.US, "%02d", hour),
                        x, bottom + 20 * density, axis);
            }
        }
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);

        // Stacked bars, thicker than the widget's.
        float slot = (right - left) / 24f;
        float barW = slot * 0.72f;
        float chartH = bottom - top;
        for (int hour = 0; hour < 24; hour++) {
            float totalMin = 0f;
            for (int r = 0; r < 4; r++) totalMin += data.hourly[hour][r] / 60000f;
            if (totalMin <= 0f) continue;
            float scale = totalMin > 60f ? 60f / totalMin : 1f;
            float barH = Math.min(totalMin, 60f) / 60f * chartH;
            float x = left + slot * hour + (slot - barW) / 2f;
            Path silhouette = new Path();
            float corner = barW * 0.35f;
            silhouette.addRoundRect(
                    new RectF(x, bottom - barH, x + barW, bottom),
                    new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f},
                    Path.Direction.CW);
            c.save();
            c.clipPath(silhouette);
            float yCursor = bottom;
            for (int r = 0; r < 4; r++) {
                float mins = data.hourly[hour][r] / 60000f;
                if (mins <= 0f) continue;
                float segH = mins * scale / 60f * chartH;
                paint.setColor(UsageData.RANK_COLORS[r]);
                c.drawRect(x, yCursor - segH, x + barW, yCursor, paint);
                yCursor -= segH;
            }
            c.restore();
        }
    }
}
