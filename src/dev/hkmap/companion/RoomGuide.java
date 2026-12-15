package dev.hkmap.companion;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

import dev.hkmap.companion.RegionMap.Bounds;
import dev.hkmap.companion.RegionMap.Point;

/** Draw a schematic guide only for confirmed room sequences. Sprite rectangles can
 * include empty space, especially when a tall shaft opens onto a high walkway.
 * Estimate the shared edge from the artwork, never infer connectivity from ink. */
final class RoomGuide {
    private final int width, height;
    private final IntBinaryOperator pixel;

    RoomGuide(int width, int height, IntBinaryOperator pixel) {
        this.width = width;
        this.height = height;
        this.pixel = pixel;
    }

    private int penalty(double x, double y) {
        if (x < 0 || y < 0 || x > 1 || y > 1) return 9;
        int p = pixel.applyAsInt(Math.min(width - 1, (int) (x * width)),
                Math.min(height - 1, (int) (y * height)));
        if ((p >>> 24) < 100) return 9;
        return (p & 0x00808080) == 0 ? 0 : 2;
    }

    Point crossing(Bounds from, Bounds to) {
        double l = Math.max(from.left(), to.left()), r = Math.min(from.right(), to.right());
        double t = Math.max(from.top(), to.top()), b = Math.min(from.bottom(), to.bottom());
        boolean vertical = (b - t) * height > (r - l) * width;
        double midX = (l + r) / 2, midY = (t + b) / 2;
        int span = (int) (vertical ? (b - t) * height : (r - l) * width);
        Point best = new Point(midX, midY);
        double bestScore = Double.POSITIVE_INFINITY;
        for (int offset = -span / 2; offset <= span / 2; offset += 2) {
            double x = vertical ? midX : midX + (double) offset / width;
            double y = vertical ? midY + (double) offset / height : midY;
            double score = Math.abs(offset) * .04;
            for (int side = -4; side <= 4; side += 4) {
                for (int d = -10; d <= 10; d += 2) {
                    score += penalty(x + (vertical ? d : side) / (double) width,
                            y + (vertical ? side : d) / (double) height);
                }
            }
            if (score < bestScore) {
                best = new Point(x, y);
                bestScore = score;
            }
        }
        return best;
    }

    private double cost(Point a, Point b) {
        double dx = b.x() - a.x(), dy = b.y() - a.y();
        int steps = (int) Math.ceil(Math.hypot(dx * width, dy * height) / 2);
        double cost = steps;
        for (int i = 0; i < steps; i++) {
            double x = a.x() + dx * i / steps, y = a.y() + dy * i / steps;
            // Give the stroke clearance from walls on either side.
            cost += 3 * penalty(x, y) + penalty(x - 3.0 / width, y) + penalty(x + 3.0 / width, y)
                    + penalty(x, y - 3.0 / height) + penalty(x, y + 3.0 / height);
        }
        return cost;
    }

    List<Point> line(RegionMap region, List<String> rooms, Point start, Point target) {
        if (rooms.isEmpty()) return List.of();
        List<Point> points = new ArrayList<>();
        points.add(start);
        for (int i = 1; i <= rooms.size(); ++i) {
            Point a = points.get(points.size() - 1);
            Point b = i == rooms.size() ? target
                    : crossing(region.rooms().get(rooms.get(i - 1)), region.rooms().get(rooms.get(i)));
            Point elbow = null;
            double best = cost(a, b);
            for (Point corner : List.of(new Point(a.x(), b.y()), new Point(b.x(), a.y()))) {
                double score = cost(a, corner) + cost(corner, b) + 3;
                if (score < best) {
                    best = score;
                    elbow = corner;
                }
            }
            if (elbow != null) points.add(elbow);
            points.add(b);
        }
        return List.copyOf(points);
    }
}
