package dev.nrzs.usagewidget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Baked frosted-glass background after the HyperOS calendar widget:
 * deep indigo panel, diagonal light band (the "light bend" of wallpaper
 * glow through back-blur), warm bleed lower-right, top sheen, hairline rim.
 * RemoteViews cannot blur the wallpaper, so the light is painted here.
 */
final class GlassBg {
    static Bitmap render(int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float radius = Math.min(w, h) * 0.16f;
        RectF rect = new RectF(1, 1, w - 1, h - 1);
        Path clip = new Path();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(clip);

        // Base indigo gradient, lighter top-left like the calendar widget.
        p.setShader(new LinearGradient(0, 0, w * 0.7f, h,
                new int[]{0xF23D3D8C, 0xF2282866, 0xF217173C},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Diagonal light band: soft-edged parallelogram sweeping down-right.
        float bandY = h * 0.52f;
        float bandH = h * 0.34f;
        float slope = w * 0.18f;
        Path band = new Path();
        band.moveTo(-w * 0.1f, bandY);
        band.lineTo(w * 1.1f, bandY - slope);
        band.lineTo(w * 1.1f, bandY - slope + bandH);
        band.lineTo(-w * 0.1f, bandY + bandH);
        band.close();
        p.setShader(new LinearGradient(0, bandY - slope, 0, bandY + bandH,
                new int[]{0x008F8FE8, 0x4D8F8FE8, 0x008F8FE8},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(band, p);
        p.setShader(null);

        // Warm wallpaper bleed, lower right.
        p.setShader(new RadialGradient(w * 0.92f, h * 0.95f, w * 0.75f,
                new int[]{0x33E8B4D8, 0x00E8B4D8},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Top sheen.
        p.setShader(new LinearGradient(0, 0, 0, h * 0.45f,
                new int[]{0x2EFFFFFF, 0x00FFFFFF},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h * 0.45f, p);
        p.setShader(null);

        c.restore();

        // Hairline rim.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setColor(0x40FFFFFF);
        c.drawRoundRect(rect, radius, radius, p);
        return bmp;
    }
}
