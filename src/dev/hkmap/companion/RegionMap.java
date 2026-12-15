package dev.hkmap.companion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.stream.Collectors;

record RegionMap(Key key, byte[] picture, Map<String, Bounds> rooms, Map<String, List<String>> passages,
                 Bounds world) {
    RegionMap(Key key, byte[] picture, Map<String, Bounds> rooms, Map<String, List<String>> passages) {
        this(key, picture, rooms, passages, null);
    }

    record Key(String session, String area, String revision) {}

    record Point(double x, double y) {
        static Point parse(String x, String y) {
            if (x.equals("-") && y.equals("-")) {
                return null;
            }
            return new Point(fraction(x), fraction(y));
        }
    }

    record Bounds(double left, double top, double right, double bottom) {
        static final Bounds FULL = new Bounds(0, 0, 1, 1);
        static Bounds parse(String[] fields) {
            Bounds bounds = new Bounds(fraction(fields[1]), fraction(fields[2]),
                    fraction(fields[3]), fraction(fields[4]));
            if (bounds.left >= bounds.right || bounds.top >= bounds.bottom) {
                throw new IllegalArgumentException("Empty map room bounds");
            }
            return bounds;
        }

        static Bounds world(String[] fields) {
            Bounds b = new Bounds(Double.parseDouble(fields[9]), Double.parseDouble(fields[10]),
                    Double.parseDouble(fields[11]), Double.parseDouble(fields[12]));
            if (!(b.left >= -1000 && b.top >= -1000 && b.right <= 1000 && b.bottom <= 1000
                    && b.right - b.left >= 0.01 && b.bottom - b.top >= 0.01)) {
                throw new IllegalArgumentException("Invalid atlas placement");
            }
            return b;
        }

        Point at(Point point) {
            return new Point(left + point.x * (right - left), top + point.y * (bottom - top));
        }

        boolean contains(Point point) {
            return point.x >= left && point.x <= right && point.y >= top && point.y <= bottom;
        }

        Point center() {
            return new Point((left + right) * 0.5, (top + bottom) * 0.5);
        }

        Bounds padded(double padding) {
            return new Bounds(Math.max(0, left - padding), Math.max(0, top - padding),
                    Math.min(1, right + padding), Math.min(1, bottom + padding));
        }
    }

    record Viewport(double left, double top, double width, double height, Bounds crop) {
        static Viewport fit(int viewWidth, int viewHeight, int imageWidth, int imageHeight, Bounds crop) {
            double sourceWidth = imageWidth * (crop.right - crop.left);
            double sourceHeight = imageHeight * (crop.bottom - crop.top);
            double scale = Math.min(viewWidth / sourceWidth, viewHeight / sourceHeight);
            double width = sourceWidth * scale;
            double height = sourceHeight * scale;
            return new Viewport((viewWidth - width) / 2, (viewHeight - height) / 2, width, height, crop);
        }

        double x(double coordinate) {
            return left + (coordinate - crop.left) * width / (crop.right - crop.left);
        }

        double y(double coordinate) {
            return top + (coordinate - crop.top) * height / (crop.bottom - crop.top);
        }

        Viewport move(double fromX, double fromY, double toX, double toY, double scale) {
            return new Viewport(toX + (left - fromX) * scale, toY + (top - fromY) * scale,
                    width * scale, height * scale, crop);
        }

        Viewport centerOn(Point point, double screenX, double screenY, double scale) {
            return move(x(point.x()), y(point.y()), screenX, screenY, scale);
        }

        Viewport constrain(int viewWidth, int viewHeight, Bounds content) {
            double visibleWidth = Math.min(viewWidth * 0.25, (x(content.right) - x(content.left)) * 0.5);
            double visibleHeight = Math.min(viewHeight * 0.25, (y(content.bottom) - y(content.top)) * 0.5);
            double dx = Math.max(visibleWidth - x(content.right),
                    Math.min(0, viewWidth - visibleWidth - x(content.left)));
            double dy = Math.max(visibleHeight - y(content.bottom),
                    Math.min(0, viewHeight - visibleHeight - y(content.top)));
            return move(0, 0, dx, dy, 1);
        }

        Point imagePoint(double x, double y) {
            return new Point(crop.left + (x - left) * (crop.right - crop.left) / width,
                    crop.top + (y - top) * (crop.bottom - crop.top) / height);
        }

        Point point(double x, double y) {
            if (width <= 0 || height <= 0 || x < left || x > left + width || y < top || y > top + height) {
                return null;
            }
            return imagePoint(x, y);
        }
    }

    static double fraction(String value) {
        double coordinate = Double.parseDouble(value);
        if (!Double.isFinite(coordinate) || coordinate < 0 || coordinate > 1) {
            throw new IllegalArgumentException("Invalid regional map position");
        }
        return coordinate;
    }

    List<String> destinations(Point point) {
        return rooms.entrySet().stream().filter(room -> room.getValue().contains(point))
                .map(Map.Entry::getKey).sorted().collect(Collectors.toUnmodifiableList());
    }

    boolean contains(String room, Point point) {
        Bounds bounds = rooms.get(room);
        return bounds != null && bounds.contains(point);
    }

    // On a doorway frame the native compass can cross the sprite boundary
    // before the scene ID changes. Keep taps, Shade and discovery checks exact.
    boolean tracksKnight(String room, Point point) {
        if (world == null) return contains(room, point);
        Bounds b = rooms.get(room);
        if (b == null || !Bounds.FULL.contains(point)) return false;
        double dx = Math.max(0, Math.max(b.left - point.x, point.x - b.right));
        double dy = Math.max(0, Math.max(b.top - point.y, point.y - b.bottom));
        return Math.hypot(dx * 1920, dy * 1080) <= 12;
    }

    List<List<String>> routes(String origin, String target) {
        if (!rooms.containsKey(origin) || !rooms.containsKey(target)) {
            return List.of();
        }
        // Find the shortest path and alternatives with distinct room sequences.
        List<String> first = shortestPath(origin, target, List.of(), List.of());
        if (first.isEmpty()) {
            return List.of();
        }
        List<List<String>> routes = new ArrayList<>();
        routes.add(first);
        PriorityQueue<List<String>> alternatives = new PriorityQueue<>(Comparator
                .<List<String>>comparingInt(List::size).thenComparing(path -> String.join("\t", path)));
        while (routes.size() < 3) {
            List<String> last = routes.get(routes.size() - 1);
            for (int index = 0; index < last.size() - 1; index++) {
                List<String> prefix = last.subList(0, index + 1);
                List<String> excluded = new ArrayList<>();
                for (List<String> prior : routes) {
                    if (prior.size() > prefix.size() && prior.subList(0, prefix.size()).equals(prefix)) {
                        excluded.add(prior.get(prefix.size()));
                    }
                }
                String branch = prefix.get(prefix.size() - 1);
                List<String> suffix = shortestPath(branch, target, prefix.subList(0, index), excluded);
                if (!suffix.isEmpty()) {
                    List<String> path = new ArrayList<>(prefix.subList(0, index));
                    path.addAll(suffix);
                    if (!alternatives.contains(path) && !routes.contains(path)) {
                        alternatives.add(List.copyOf(path));
                    }
                }
            }
            if (alternatives.isEmpty()) {
                break;
            }
            routes.add(alternatives.remove());
        }
        return List.copyOf(routes);
    }

    private List<String> shortestPath(String origin, String target, List<String> blocked,
                                      List<String> blockedFirstSteps) {
        ArrayDeque<String> pending = new ArrayDeque<>();
        HashMap<String, String> previous = new HashMap<>();
        pending.add(origin);
        previous.put(origin, null);
        while (!pending.isEmpty()) {
            String room = pending.remove();
            if (room.equals(target)) {
                List<String> path = new ArrayList<>();
                for (String step = target; step != null; step = previous.get(step)) {
                    path.add(step);
                }
                Collections.reverse(path);
                return List.copyOf(path);
            }
            for (String next : passages.getOrDefault(room, List.of())) {
                if (rooms.containsKey(next) && !previous.containsKey(next) && !blocked.contains(next)
                        && (!room.equals(origin) || !blockedFirstSteps.contains(next))) {
                    previous.put(next, room);
                    pending.add(next);
                }
            }
        }
        return List.of();
    }
}
