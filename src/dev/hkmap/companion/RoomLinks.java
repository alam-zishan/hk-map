package dev.hkmap.companion;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;

import dev.hkmap.companion.RegionMap.Bounds;
import dev.hkmap.companion.RegionMap.Point;

/** Recorded crossings take priority. Only consult the vanilla graph inside this live layout. */
final class RoomLinks {
    private final Map<String, List<String>> exits = new HashMap<>();

    void load(InputStream input) throws IOException {
        try (var in = new BufferedReader(new InputStreamReader(input, StandardCharsets.US_ASCII))) {
            String row;
            while ((row = in.readLine()) != null) {
                if (row.isBlank() || row.startsWith("#")) continue;
                String[] rooms = row.split(" ");
                exits.put(rooms[0], List.copyOf(Arrays.asList(rooms).subList(1, rooms.length)));
            }
        }
    }

    List<List<String>> routes(RegionMap map, String from, String to) {
        List<List<String>> walked = map.routes(from, to);
        if (map.world() == null || walked.size() == 3 || from.equals(to)) return walked;
        Map<String, List<String>> links = new HashMap<>();
        for (String room : map.rooms().keySet()) {
            List<String> next = new ArrayList<>(map.passages().getOrDefault(room, List.of()));
            for (String other : exits.getOrDefault(room, List.of())) {
                if (map.rooms().containsKey(other) && !next.contains(other)) next.add(other);
            }
            links.put(room, next);
        }
        List<List<String>> result = new ArrayList<>(walked);
        RegionMap joined = new RegionMap(map.key(), map.picture(), map.rooms(), links, map.world());
        for (var route : joined.routes(from, to)) {
            if (result.size() == 3) break;
            if (!result.contains(route)) result.add(route);
        }
        return List.copyOf(result);
    }

    static boolean estimated(RegionMap map, List<String> route) {
        for (int i = 1; i < route.size(); i++) {
            if (!map.passages().getOrDefault(route.get(i-1), List.of()).contains(route.get(i))) return true;
        }
        return false;
    }

    record Selection(Point point, List<String> rooms) {}

    // Ignore transparent corners of a sprite rectangle. Snap a near miss to
    // actual ink, limiting search in screen space and original image pixels.
    Selection select(RegionMap map, Point tap, int width, int height, double tolerance, IntBinaryOperator pixel) {
        double x = tap.x()*width, y = tap.y()*height;
        int radius = (int) Math.ceil(Math.min(tolerance, 24));
        double best = radius + .75;
        Point chosen = null;
        for (int j = Math.max(0, (int)y-radius); j <= Math.min(height-1, (int)y+radius); j++) {
            if (Math.abs(j+.5-y) > best) continue;
            for (int i = Math.max(0, (int)x-radius); i <= Math.min(width-1, (int)x+radius); i++) {
                double d = Math.hypot(i+.5-x, j+.5-y);
                if (d >= best || (pixel.applyAsInt(i,j) >>> 24) < 80) continue;
                Point p = new Point((i+.5)/width, (j+.5)/height);
                for (Bounds bounds : map.rooms().values()) {
                    if (!bounds.contains(p)) continue;
                    best = d;
                    chosen = p;
                    break;
                }
            }
        }
        if (chosen == null) return null;
        List<String> rooms = new ArrayList<>();
        for (String id : map.destinations(chosen)) {
            // Mines_20_b and Mines_28_b are additional sprites, not doors.
            int n = id.length();
            String base = id.endsWith("_b") ? id.substring(0, n-2) : id;
            if (!exits.containsKey(id) && map.rooms().containsKey(base) && exits.containsKey(base)) id = base;
            if (!rooms.contains(id)) rooms.add(id);
        }
        rooms.sort(Comparator.comparingDouble(id -> {
            Bounds b = map.rooms().get(id);
            return (b.right()-b.left()) * (b.bottom()-b.top());
        }));
        // A small room may be wholly inside the bounding box of a larger one.
        if (rooms.size() > 1) {
            Bounds first = map.rooms().get(rooms.get(0));
            rooms.removeIf(id -> {
                Bounds b = map.rooms().get(id);
                return b != first && !b.equals(first) && b.contains(first.center()) &&
                        b.right()-b.left() >= first.right()-first.left() &&
                        b.bottom()-b.top() >= first.bottom()-first.top();
            });
        }
        return new Selection(chosen, List.copyOf(rooms));
    }
}
