package dev.hkmap.companion;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Keep only tightly cropped area art at native resolution while World is open.
 * The original camera rectangle is still used for marker projection. */
final class WorldAtlas {
    private record Artwork(byte[] source, Bitmap ink, RegionMap.Bounds crop) {}
    record Tile(Artwork image, RegionMap.Bounds art, RegionMap.Bounds camera, String name) {}
    private final Map<String, Tile> tiles = new LinkedHashMap<>();
    private final Map<String, RectF> labels = new LinkedHashMap<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final List<RectF> occupied = new ArrayList<>();
    private int occupiedCount;
    private int width, height;

    int width() { return width; }
    int height() { return height; }
    int size() { return tiles.size(); }

    // One private mutable decode buffer per worker. Only immutable cropped
    // bitmaps reach the UI, so adding maps can safely reuse earlier tiles.
    private static final class Decoder implements AutoCloseable {
        private final BitmapFactory.Options options = new BitmapFactory.Options();
        private AtlasInk scratch;

        Decoder() {
            options.inMutable = true;
        }

        Artwork read(byte[] picture) {
            Bitmap source;
            try {
                source = BitmapFactory.decodeByteArray(picture, 0, picture.length, options);
            } catch (IllegalArgumentException cannotReuse) {
                // A larger frame or a different pixel format may need a new buffer.
                if (options.inBitmap == null) return null;
                close();
                source = BitmapFactory.decodeByteArray(picture, 0, picture.length, options);
            }
            if (source == null) return null;
            options.inBitmap = source;
            if (scratch == null) scratch = new AtlasInk(2_097_152);
            int w = source.getWidth(), h = source.getHeight();
            source.getPixels(scratch.pixels, 0, w, 0, 0, w, h);
            AtlasInk.Crop crop = scratch.clean(w, h);
            if (crop == null) return null;
            Bitmap ink = Bitmap.createBitmap(scratch.pixels, crop.top() * w + crop.left(), w,
                    crop.right() - crop.left(), crop.bottom() - crop.top(), Bitmap.Config.ARGB_8888);
            return new Artwork(picture, ink, new RegionMap.Bounds((double) crop.left() / w,
                    (double) crop.top() / h, (double) crop.right() / w, (double) crop.bottom() / h));
        }

        @Override public void close() {
            if (options.inBitmap != null) options.inBitmap.recycle();
            options.inBitmap = null;
        }
    }

    static WorldAtlas compose(List<RegionMap> maps, WorldAtlas previous) {
        if (maps.isEmpty()) return null;
        WorldAtlas result = new WorldAtlas();
        double left = Double.POSITIVE_INFINITY, top = left, right = -left, bottom = right;
        try (Decoder decoder = new Decoder()) {
            for (RegionMap map : maps) {
                if (Thread.currentThread().isInterrupted()) return null;
                String area = map.key().area();
                Tile prior = previous == null ? null : previous.tiles.get(area);
                // Layout updates share the original PNG. Always recompute placement
                // from its local crop and the latest camera, even when reusing ink.
                Artwork image = prior != null && prior.image.source == map.picture()
                        ? prior.image : decoder.read(map.picture());
                if (image == null) continue;
                RegionMap.Bounds camera = map.world();
                RegionMap.Bounds crop = image.crop;
                RegionMap.Point a = camera.at(new RegionMap.Point(crop.left(), crop.top()));
                RegionMap.Point b = camera.at(new RegionMap.Point(crop.right(), crop.bottom()));
                left = Math.min(left, a.x());
                top = Math.min(top, a.y());
                right = Math.max(right, b.x());
                bottom = Math.max(bottom, b.y());
                result.tiles.put(area, new Tile(image, new RegionMap.Bounds(a.x(), a.y(), b.x(), b.y()),
                        camera, switch (area) {
                    case "Kingdoms_Edge" -> "Kingdom’s Edge";
                    case "Queens_Gardens" -> "Queen’s Gardens";
                    case "City_of_Tears" -> "City of Tears";
                    default -> MapSession.areaLabel(area);
                }));
            }
        }
        if (result.tiles.isEmpty()) return null;
        double margin = Math.max(right - left, bottom - top) * .025;
        RegionMap.Bounds extent = new RegionMap.Bounds(left - margin, top - margin, right + margin, bottom + margin);
        result.width = (int) Math.ceil((extent.right() - extent.left()) * 100);
        result.height = (int) Math.ceil((extent.bottom() - extent.top()) * 100);
        for (var entry : result.tiles.entrySet()) {
            result.labels.put(entry.getKey(), new RectF());
            Tile t = entry.getValue();
            entry.setValue(new Tile(t.image, relative(t.art, extent), relative(t.camera, extent), t.name));
        }
        return result;
    }

    private static RegionMap.Bounds relative(RegionMap.Bounds r, RegionMap.Bounds e) {
        double w = e.right() - e.left(), h = e.bottom() - e.top();
        return new RegionMap.Bounds((r.left() - e.left()) / w, (r.top() - e.top()) / h,
                (r.right() - e.left()) / w, (r.bottom() - e.top()) / h);
    }

    RegionMap.Point project(String area, RegionMap.Point point) {
        Tile tile = tiles.get(area);
        return tile == null || point == null ? null : tile.camera.at(point);
    }

    String labelAt(float x, float y, float margin) {
        String nearest = null;
        float best = margin;
        for (var label : labels.entrySet()) {
            RectF box = label.getValue();
            if (box.isEmpty()) continue;
            float dx = Math.max(box.left-x, x-box.right);
            float dy = Math.max(box.top-y, y-box.bottom);
            float distance = Math.max(dx, dy);
            if (distance < best) {
                nearest = label.getKey();
                best = distance;
            }
        }
        return nearest;
    }

    Tile hit(RegionMap.Point point) {
        Tile closest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Tile t : tiles.values()) {
            RegionMap.Bounds b = t.art;
            if (!b.contains(point)) continue;
            int u = (int) ((point.x() - b.left()) / (b.right() - b.left()) * (t.image.ink.getWidth() - 1));
            int v = (int) ((point.y() - b.top()) / (b.bottom() - b.top()) * (t.image.ink.getHeight() - 1));
            if (t.image.ink.getPixel(u, v) != 0) return t;
            double d = Math.hypot(point.x() - b.center().x(), point.y() - b.center().y());
            if (d < best) {
                closest = t;
                best = d;
            }
        }
        return closest;
    }

    private RectF reserve() {
        if (occupiedCount == occupied.size()) occupied.add(new RectF());
        return occupied.get(occupiedCount++);
    }

    private boolean overlaps(RectF candidate) {
        for (int i = 0; i < occupiedCount; i++) {
            if (RectF.intersects(occupied.get(i), candidate)) return true;
        }
        return false;
    }

    void draw(Canvas canvas, RegionMap.Viewport v, float unit, double zoom, int viewWidth, int viewHeight, RegionMap.Point... markers) {
        paint.setColor(0xffffffff);
        for (Tile tile : tiles.values()) {
            RegionMap.Bounds b = tile.art;
            rect.set((float) v.x(b.left()), (float) v.y(b.top()), (float) v.x(b.right()), (float) v.y(b.bottom()));
            if (rect.right <= 0 || rect.left >= viewWidth || rect.bottom <= 0 || rect.top >= viewHeight) continue;
            canvas.drawBitmap(tile.image.ink, null, rect, paint);
        }
        occupiedCount = 0;
        for (RegionMap.Point p : markers) {
            if (p == null) continue;
            float x = (float) v.x(p.x()), y = (float) v.y(p.y()), r = 13 * unit;
            reserve().set(x - r, y - r, x + r, y + r);
        }
        paint.setTypeface(Typeface.SERIF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(unit * (float) Math.max(9, Math.min(13, 8 + zoom * 2)));
        float ascent = paint.ascent(), descent = paint.descent();
        float h = (descent - ascent) * .5f + 1.5f * unit;
        for (var entry : tiles.entrySet()) {
            RectF box = labels.get(entry.getKey());
            box.setEmpty();
            Tile tile = entry.getValue();
            RegionMap.Bounds b = tile.art;
            // Prefer open space near each area. Fractions stay tied to the
            // cropped art, while the type and clearance use screen units.
            double u = .5, f = 0;
            int side = -1;
            switch (entry.getKey()) {
                case "Crystal_Peak" -> u = .79;
                case "Forgotten_Crossroads" -> { f = 1; side = 1; }
                case "City_of_Tears" -> { f = .49; side = 0; }
                case "Fungal_Wastes" -> { u = .05; f = .28; side = 0; }
                case "Ancient_Basin" -> { f = 1; side = 1; }
                case "Resting_Grounds" -> u = .95;
                case "Dirtmouth" -> u = .42;
                case "Deepnest" -> u = .36;
            }
            float x = (float) v.x(b.left() + u * (b.right() - b.left()));
            float top = (float) v.y(b.top()), bottom = (float) v.y(b.bottom());
            if (x < 0 || x > viewWidth || bottom < 0 || top > viewHeight) continue;
            float half = paint.measureText(tile.name) * .5f + 4 * unit;
            if (half * 2 > viewWidth) continue;
            x = Math.max(half, Math.min(x, viewWidth - half));
            int attempts = zoom > 1.55 ? 1 : 4;
            for (int i = 0; i < attempts; i++) {
                float y = switch (i) {
                    case 0 -> (float) v.y(b.top() + f * (b.bottom() - b.top())) + side * (h + 3 * unit);
                    case 1 -> top - h - 3 * unit;
                    case 2 -> bottom + h + 3 * unit;
                    default -> (top + bottom) / 2;
                };
                rect.set(x - half, y - h, x + half, y + h);
                if (rect.top < 0 || rect.bottom > viewHeight || overlaps(rect)) continue;
                box.set(rect);
                RectF padded = reserve();
                padded.set(box);
                padded.inset(-2 * unit, -2 * unit);
                paint.setColor(0xd5090d18);
                canvas.drawRoundRect(box, h / 2, h / 2, paint);
                paint.setColor(0xffede4d4);
                canvas.drawText(tile.name, x, y - (ascent + descent) * .5f, paint);
                break;
            }
        }
    }
}
