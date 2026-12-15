package dev.hkmap.companion;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

import dev.hkmap.companion.RegionMap.Bounds;
import dev.hkmap.companion.RegionMap.Point;

/** Draw a schematic guide for a supplied room sequence. Sprite rectangles can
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

    private static double tolerance(int height) {
        return 12.0 * height / 1080;
    }

    private int penalty(double x, double y) {
        if (x < 0 || y < 0 || x > 1 || y > 1) return 9;
        int p = pixel.applyAsInt(Math.min(width - 1, (int) (x * width)),
                Math.min(height - 1, (int) (y * height)));
        if ((p >>> 24) < 100) return 9;
        return (p & 0x00808080) == 0 ? 0 : 2;
    }

    private record Crossing(Point point, Point direction) {}

    private Crossing crossing(Bounds from, Bounds to) {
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
        Point direction = vertical ? new Point(Math.signum(to.center().x() - from.center().x()), 0)
                : new Point(0, Math.signum(to.center().y() - from.center().y()));
        return new Crossing(best, direction);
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

    // The next index is a view into an intact plan. It can move backwards too.
    record Progress(int next, double dx, double dy) {
        String arrow() {
            if (dx == 0 && dy == 0) return "◇";
            return Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? "→" : "←") : (dy > 0 ? "↓" : "↑");
        }

        String direction() {
            if (dx == 0 && dy == 0) return "At exit";
            return Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? "Head right →" : "Head left ←")
                    : (dy > 0 ? "Head down ↓" : "Head up ↑");
        }
    }

    record Plan(String room, List<Point> points, int exit, Point through, int width, int height) {
        Point target() { return points.get(points.size() - 1); }

        Progress locate(String currentRoom, Point knight) {
            if (!room.equals(currentRoom) || !Bounds.FULL.contains(knight)) return null;
            // Use capture pixels, independent of the zoom or the device display.
            double radius = tolerance(height);
            double best = Double.POSITIVE_INFINITY;
            int next = 1;
            // Only the current room's legs qualify. Neighbouring corridors may
            // overlap in the artwork. Only the game's scene change advances rooms.
            for (int i = 1; i <= exit; ++i) {
                Point a = points.get(i - 1), b = points.get(i);
                double x = (knight.x() - a.x()) * width, y = (knight.y() - a.y()) * height;
                double dx = (b.x() - a.x()) * width, dy = (b.y() - a.y()) * height;
                double length2 = dx * dx + dy * dy;
                double t = length2 == 0 ? 0 : Math.max(0, Math.min(1, (x * dx + y * dy) / length2));
                double distance = Math.hypot(x - t * dx, y - t * dy);
                // At a bend both legs can be close. Prefer the outgoing leg,
                // even when the player cut the corner or jumped over the turn.
                if (distance <= radius || distance < best) {
                    best = distance;
                    next = i;
                }
            }
            Point goal = points.get(next);
            double dx = (goal.x() - knight.x()) * width, dy = (goal.y() - knight.y()) * height;
            if (next == exit && through != null && Math.hypot(dx, dy) <= radius) {
                // A route may start at the doorway. Aim through the common
                // edge even when the compass has already crossed the estimate.
                dx = through.x();
                dy = through.y();
            }
            return new Progress(next, dx, dy);
        }
    }

    Plan plan(RegionMap region, List<String> rooms, Point start, Point target) {
        if (rooms.isEmpty()) return null;
        int exit = 0;
        Point through = null;
        List<Point> points = new ArrayList<>();
        points.add(start);
        for (int i = 1; i <= rooms.size(); ++i) {
            Point a = points.get(points.size() - 1);
            Point b = target;
            if (i < rooms.size()) {
                Crossing door = crossing(region.rooms().get(rooms.get(i - 1)), region.rooms().get(rooms.get(i)));
                b = door.point();
                if (i == 1) through = door.direction();
            }
            Point elbow = null, second = null;
            double best = cost(a, b);
            for (Point corner : List.of(new Point(a.x(), b.y()), new Point(b.x(), a.y()))) {
                double score = cost(a, corner) + cost(corner, b) + 3;
                if (score < best) {
                    best = score;
                    elbow = corner;
                }
            }
            // A shaft can have its entrance and exit on opposite sides.
            // If even the best single bend cuts through a wall, try moving
            // the middle leg across the shaft. Bound work per room on tap.
            double dx = Math.abs(a.x()-b.x())*width, dy = Math.abs(a.y()-b.y())*height;
            double radius = tolerance(height);
            if (Math.min(dx,dy) > radius) {
                if (best > (dx+dy)*.5 + 25) {
                    for (int axis = 0; axis < 2; axis++) {
                        double span = axis==0 ? dx : dy;
                        int steps = Math.min(28, (int)Math.ceil(span/4));
                        for (int j=1; j<steps; j++) {
                            double t = j/(double)steps;
                            if (Math.min(t,1-t)*span <= radius) continue;
                            double x = a.x()+t*(b.x()-a.x()), y = a.y()+t*(b.y()-a.y());
                            Point first = axis==0 ? new Point(x,a.y()) : new Point(a.x(),y);
                            Point last = axis==0 ? new Point(x,b.y()) : new Point(b.x(),y);
                            double score = cost(a,first)+cost(first,last)+cost(last,b)+12;
                            if (score < best) {
                                best = score;
                                elbow = first;
                                second = last;
                            }
                        }
                    }
                }
                if (elbow != null) points.add(elbow);
                if (second != null) points.add(second);
            }
            points.add(b);
            if (i == 1) exit = points.size() - 1;
        }
        return new Plan(rooms.get(0), List.copyOf(points), exit, through, width, height);
    }
}
