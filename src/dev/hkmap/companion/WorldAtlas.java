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
    record Tile(Bitmap ink, RegionMap.Bounds art, RegionMap.Bounds camera, String name) {}
    private final Map<String, Tile> tiles = new LinkedHashMap<>();
    private final Map<String, RectF> labels = new LinkedHashMap<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private int width, height;

    int width() { return width; }
    int height() { return height; }
    int size() { return tiles.size(); }

    static WorldAtlas compose(List<RegionMap> maps) {
        if (maps.isEmpty()) return null;
        AtlasInk scratch = new AtlasInk(2_097_152);
        WorldAtlas result = new WorldAtlas();
        Map<String, Tile> raw = new LinkedHashMap<>();
        double left = Double.POSITIVE_INFINITY, top = left, right = -left, bottom = right;
        for (RegionMap map : maps) {
            if (Thread.currentThread().isInterrupted()) return null;
            Bitmap source = BitmapFactory.decodeByteArray(map.picture(), 0, map.picture().length);
            if (source == null) continue;
            int w = source.getWidth(), h = source.getHeight();
            source.getPixels(scratch.pixels, 0, w, 0, 0, w, h);
            source.recycle();
            AtlasInk.Crop crop = scratch.clean(w, h);
            if (crop == null) continue;
            Bitmap ink = Bitmap.createBitmap(scratch.pixels, crop.top() * w + crop.left(), w,
                    crop.right() - crop.left(), crop.bottom() - crop.top(), Bitmap.Config.ARGB_8888);
            RegionMap.Bounds camera = map.world();
            RegionMap.Point a = camera.at(new RegionMap.Point((double) crop.left() / w, (double) crop.top() / h));
            RegionMap.Point b = camera.at(new RegionMap.Point((double) crop.right() / w, (double) crop.bottom() / h));
            left = Math.min(left, a.x());
            top = Math.min(top, a.y());
            right = Math.max(right, b.x());
            bottom = Math.max(bottom, b.y());
            String area = map.key().area();
            raw.put(area, new Tile(ink, new RegionMap.Bounds(a.x(), a.y(), b.x(), b.y()),
                    camera, switch (area) {
                case "Kingdoms_Edge" -> "Kingdom’s Edge";
                case "Queens_Gardens" -> "Queen’s Gardens";
                case "City_of_Tears" -> "City of Tears";
                default -> MapSession.areaLabel(area);
            }));
        }
        if (raw.isEmpty()) return null;
        double margin = Math.max(right - left, bottom - top) * .025;
        RegionMap.Bounds extent = new RegionMap.Bounds(left - margin, top - margin, right + margin, bottom + margin);
        result.width = (int) Math.ceil((extent.right() - extent.left()) * 100);
        result.height = (int) Math.ceil((extent.bottom() - extent.top()) * 100);
        for (var entry : raw.entrySet()) {
            Tile t = entry.getValue();
            result.tiles.put(entry.getKey(), new Tile(t.ink, relative(t.art, extent), relative(t.camera, extent), t.name));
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
            int u = (int) ((point.x() - b.left()) / (b.right() - b.left()) * (t.ink.getWidth() - 1));
            int v = (int) ((point.y() - b.top()) / (b.bottom() - b.top()) * (t.ink.getHeight() - 1));
            if (t.ink.getPixel(u, v) != 0) return t;
            double d = Math.hypot(point.x() - b.center().x(), point.y() - b.center().y());
            if (d < best) {
                closest = t;
                best = d;
            }
        }
        return closest;
    }

    void draw(Canvas canvas, RegionMap.Viewport v, float unit, double zoom, int viewWidth, int viewHeight, RegionMap.Point... markers) {
        paint.setColor(0xffffffff);
        for (Tile tile : tiles.values()) {
            RegionMap.Bounds b = tile.art;
            RectF rect = new RectF((float) v.x(b.left()), (float) v.y(b.top()), (float) v.x(b.right()), (float) v.y(b.bottom()));
            canvas.drawBitmap(tile.ink, null, rect, paint);
        }
        labels.clear();
        List<RectF> occupied = new ArrayList<>();
        for (RegionMap.Point p : markers) {
            if (p == null) continue;
            float x = (float) v.x(p.x()), y = (float) v.y(p.y()), r = 13 * unit;
            occupied.add(new RectF(x - r, y - r, x + r, y + r));
        }
        paint.setTypeface(Typeface.SERIF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(unit * (float) Math.max(9, Math.min(13, 8 + zoom * 2)));
        float h = (paint.descent() - paint.ascent()) * .5f + 1.5f * unit;
        for (var entry : tiles.entrySet()) {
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
            RegionMap.Point anchor = b.at(new RegionMap.Point(u, f));
            float x = (float) v.x(anchor.x());
            float half = paint.measureText(tile.name) * .5f + 4 * unit;
            float top = (float) v.y(b.top()), bottom = (float) v.y(b.bottom());
            float primary = (float) v.y(anchor.y()) + side * (h + 3 * unit);
            if (x < 0 || x > viewWidth || bottom < 0 || top > viewHeight || half * 2 > viewWidth) continue;
            x = Math.max(half, Math.min(x, viewWidth - half));
            float[] candidates = zoom > 1.55 ? new float[]{primary}
                    : new float[]{primary, top - h - 3 * unit, bottom + h + 3 * unit, (top + bottom) / 2};
            for (float y : candidates) {
                RectF box = new RectF(x - half, y - h, x + half, y + h);
                if (box.top < 0 || box.bottom > viewHeight
                        || occupied.stream().anyMatch(other -> RectF.intersects(other, box))) continue;
                labels.put(entry.getKey(), box);
                RectF padded = new RectF(box);
                padded.inset(-2 * unit, -2 * unit);
                occupied.add(padded);
                paint.setColor(0xd5090d18);
                canvas.drawRoundRect(box, h / 2, h / 2, paint);
                paint.setColor(0xffede4d4);
                canvas.drawText(tile.name, x, y - (paint.ascent() + paint.descent()) * .5f, paint);
                break;
            }
        }
    }
}
