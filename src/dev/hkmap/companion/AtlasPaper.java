package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import java.util.Random;

/** A quiet border of hand-drawn moths and motes, underneath the map. */
final class AtlasPaper extends Drawable {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wing = new Path();
    private final Path rim = new Path();
    private final float unit;
    private final float[] dust = new float[180];
    private Shader glow;

    AtlasPaper(float density) {
        unit = density;
        wing.moveTo(1, -1);
        wing.cubicTo(6, -8, 15, -8, 18, -7);
        wing.cubicTo(14, -6, 16, 0, 6, 1);
        wing.cubicTo(11, 2, 10, 6, 9, 8);
        wing.quadTo(3, 6, 1, -1);
        wing.moveTo(1, -2);
        wing.quadTo(1, -7, 6, -10);
        rim.moveTo(21, -1);
        rim.cubicTo(36, -12, 48, 9, 76, -1);
        rim.moveTo(27, 1);
        rim.quadTo(36, -1, 44, 4);
        rim.moveTo(81, -1);
        rim.lineTo(86, -3);
        rim.lineTo(91, -1);
        rim.lineTo(86, 1);
        rim.close();
        rim.moveTo(97, -1);
        rim.lineTo(168, -1);
        Random random = new Random(71);
        for (int i = 0; i < dust.length; i++) dust[i] = random.nextFloat();
    }

    @Override protected void onBoundsChange(Rect b) {
        glow = new RadialGradient(b.width() * .5f, b.height() * .42f, Math.max(1, b.width() * .75f),
                0xff1b2030, 0xff080a12, Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        ink.setStyle(Paint.Style.FILL);
        ink.setShader(glow);
        canvas.drawRect(b, ink);
        ink.setShader(null);
        ink.setColor(0x366d87a9);
        for (int i = 0; i < dust.length; i += 3) {
            canvas.drawCircle(b.width() * dust[i], b.height() * dust[i + 1], unit * dust[i + 2], ink);
        }
        canvas.save();
        canvas.scale(unit, unit);
        float width = b.width() / unit, height = b.height() / unit;
        moth(canvas, width / 2, 59, .9f, 0, true);
        moth(canvas, 26, height - 27, .68f, -25, false);
        moth(canvas, width - 26, height - 27, .68f, 25, false);
        canvas.restore();
    }

    private void moth(Canvas canvas, float x, float y, float scale, float angle, boolean crest) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(angle);
        canvas.scale(scale, scale);
        ink.setStrokeWidth(.8f);
        for (int side = 0; side < 2; side++) {
            canvas.scale(-1, 1);
            ink.setStyle(Paint.Style.STROKE);
            ink.setColor(0xff767e99);
            if (crest) canvas.drawPath(rim, ink);
            ink.setColor(0xffa3abc1);
            canvas.drawPath(wing, ink);
            ink.setStyle(Paint.Style.FILL);
            canvas.drawCircle(9, -3, 1.3f, ink);
        }
        ink.setColor(0xffe6ddc7);
        canvas.drawOval(-1.3f, -4, 1.3f, 5, ink);
        canvas.restore();
    }

    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    @Override public void setAlpha(int alpha) { ink.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { ink.setColorFilter(filter); }
}
