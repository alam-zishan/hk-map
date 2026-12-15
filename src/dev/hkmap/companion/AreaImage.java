package dev.hkmap.companion;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Keep the capture's original coordinate system for fitting, routing and taps.
 * Only the backing pixels and the rectangle submitted to Canvas are cropped. */
final class AreaImage {
    private final Bitmap pixels;
    private final int width, height, left, top;
    private final RegionMap.Bounds artwork;

    private AreaImage(Bitmap pixels, int width, int height, int left, int top, RegionMap.Bounds artwork) {
        this.pixels = pixels;
        this.width = width;
        this.height = height;
        this.left = left;
        this.top = top;
        this.artwork = artwork;
    }

    static AreaImage full(Bitmap source) {
        return new AreaImage(source, source.getWidth(), source.getHeight(), 0, 0, null);
    }

    // Only call with a freshly decoded bitmap that has not been drawn or cached.
    static AreaImage fromMap(Bitmap source, boolean fit) {
        if (!fit || !source.hasAlpha()) return full(source);
        int width = source.getWidth(), height = source.getHeight();
        int left = width, right = 0, top = height, bottom = 0;
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            source.getPixels(row, 0, width, 0, y, width, 1);
            int start = 0, end = width;
            while (start < width && row[start] >>> 24 == 0) ++start;
            if (start == width) continue;
            while (row[end - 1] >>> 24 == 0) --end;
            left = Math.min(left, start);
            right = Math.max(right, end);
            top = Math.min(top, y);
            bottom = y + 1;
        }
        if (right <= left) return full(source);
        RegionMap.Bounds artwork = new RegionMap.Bounds((double) left / width, (double) top / height,
                (double) right / width, (double) bottom / height);

        // Preserve a transparent texel on each side for bilinear filtering.
        left = Math.max(0, left - 1);
        top = Math.max(0, top - 1);
        right = Math.min(width, right + 1);
        bottom = Math.min(height, bottom + 1);
        Bitmap pixels = Bitmap.createBitmap(source, left, top, right - left, bottom - top);
        if (pixels != source) source.recycle();
        return new AreaImage(pixels, width, height, left, top, artwork);
    }

    int getWidth() { return width; }
    int getHeight() { return height; }
    RegionMap.Bounds artwork() { return artwork; }

    int getPixel(int x, int y) {
        int u = x - left, v = y - top;
        return u < 0 || v < 0 || u >= pixels.getWidth() || v >= pixels.getHeight() ? 0 : pixels.getPixel(u, v);
    }

    void draw(Canvas canvas, RegionMap.Viewport viewport, RectF bounds, Paint paint) {
        bounds.set((float) viewport.x((double) left / width), (float) viewport.y((double) top / height),
                (float) viewport.x((double) (left + pixels.getWidth()) / width),
                (float) viewport.y((double) (top + pixels.getHeight()) / height));
        canvas.drawBitmap(pixels, null, bounds, paint);
    }
}
