package dev.hkmap.companion;

import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

public final class MapTest {
    private static final String PREFIX = "HKMAP/1\t" + MapSession.PROGRAM_ID + "\t" + MapSession.BUILD_ID;

    public static void main(String[] args) throws Exception {
        MapSession session = new MapSession();
        session.receive(frame("Crossroads", "Room1", "0.25", "0.75", false, false), 0);
        require(session.visibleMap(0) == null, "Start hidden");
        session.receive(frame("Crossroads", "Room1", "0.25", "0.75", true, false), 1);
        require(!session.visibleMap(1).pinned(), "L1 opens a preview");
        session.receive(frame("Crossroads", "Room1", "0.25", "0.75", true, true), 2);
        session.receive(frame("Crossroads", "Room1", "0.5", "0.5", true, true), 3);
        require(session.visibleMap(3).pinned(), "Holding L3 does not toggle twice");
        session.receive(frame("Crossroads", "Room2", "0.7", "0.6", false, false), 4);
        require(session.visibleMap(4).pinned() && session.visibleMap(4).frame().room().equals("Room2"),
                "Pin tracks the next room after L1 release");
        session.receive(frame("Crossroads", "Room2", "0.7", "0.6", false, true), 5);
        require(session.visibleMap(5) == null, "L3 alone unpins");
        session.receive(frame("Crossroads", "Room2", "0.7", "0.6", false, false), 6);
        session.receive(frame("Crossroads", "Room2", "0.7", "0.6", false, true), 7);
        require(session.visibleMap(7) == null, "L3 alone does not open the map");
        session.receive(frame("Crossroads", "Room2", "-", "-", true, false), 8);
        require(Double.isNaN(session.visibleMap(8).frame().x()), "The map can omit the marker");
        session.receive(frame("Crossroads", "Room2", "0.7", "0.6", true, true), 9);
        session.receive(frame("Crossroads", "Room2", "0.7", "0.6", true, false), 10);
        session.receive(frame("Crossroads", "Room2", "0.7", "0.6", true, true), 11);
        require(session.visibleMap(11) == null, "Unpin while holding L1 waits for release");
        session.receive(frame("Crossroads", "Room2", "-", "-", false, false), 12);
        session.receive(frame("Crossroads", "Room2", "-", "-", true, false), 13);
        require(session.visibleMap(13) != null, "L1 previews the map again after release");
        require(session.visibleMap(13 + TimeUnit.MILLISECONDS.toNanos(MapSession.TIMEOUT_MS)) == null,
                "A stale feed clears a visible map");

        String valid = line("Crossroads", "Room1", "0.25", "0.75", true, false);
        expectRejected(valid.replace(MapSession.PROGRAM_ID, "0100000000000000"));
        expectRejected(valid.replace(MapSession.BUILD_ID, "0000000000000000"));
        expectRejected(valid.replace("0.25", "NaN"));
        expectRejected(valid.replace("0.75", "1.25"));
        String live = valid.replace("HKMAP/1", "HKMAP/2").replace("0.25", "22.92390").replace("0.75", "9.40812");
        MapSession.Frame position = MapSession.Frame.parse(live);
        require(position.roomCoordinates() && position.x() == 22.92390 && position.y() == 9.40812,
                "The live feed preserves Unity coordinates");

        try (TelemetryServer server = new TelemetryServer(session, 0)) {
            try (Socket socket = new Socket("127.0.0.1", server.port())) {
                OutputStream output = socket.getOutputStream();
                output.write((valid.substring(0, 10)).getBytes(StandardCharsets.US_ASCII));
                output.write((valid.substring(10) + "\n").getBytes(StandardCharsets.US_ASCII));
                waitFor(() -> session.visibleMap(System.nanoTime()) != null, "TCP frame reaches the map");
                output.write((line("Crossroads", "Room1", "0.25", "0.75", true, true) + "\n")
                        .getBytes(StandardCharsets.US_ASCII));
                waitFor(() -> {
                    MapSession.VisibleMap view = session.visibleMap(System.nanoTime());
                    return view != null && view.pinned();
                }, "TCP chord pins the map");
                session.unpin();
                require(session.visibleMap(System.nanoTime()) == null, "Unpin control hides the map");
            }
            try (Socket socket = new Socket("127.0.0.1", server.port())) {
                socket.getOutputStream().write((valid + "\n").getBytes(StandardCharsets.US_ASCII));
                waitFor(() -> session.visibleMap(System.nanoTime()) != null, "A new feed reconnects");
                socket.getOutputStream().write((valid.replace(MapSession.PROGRAM_ID, "wrong") + "\n")
                        .getBytes(StandardCharsets.US_ASCII));
                waitFor(() -> session.visibleMap(System.nanoTime()) == null, "An unsupported title closes the map");
            }
        }
        testRegionalMap();
        testViewportGestures();
        testMapPresets();
        testImageTransport();
        System.out.println("Pin, area labels, viewport presets, image transport, routes, and life history passed.");
    }

    private static void testMapPresets() {
        require(MapSession.areaLabel("ancient_basin").equals("Ancient Basin")
                        && MapSession.areaLabel("  ROYAL__waterways ").equals("Royal Waterways")
                        && MapSession.areaLabel("Room_Tram").equals("Tram"),
                "Display labels normalize area names");

        RegionMap.Bounds artwork = new RegionMap.Bounds(0.12, 0.11, 0.72, 0.49);
        RegionMap.Viewport fitted = RegionMap.Viewport.fit(1144, 808, 1920, 1080, artwork);
        RegionMap.Viewport overview = fitted.centerOn(artwork.center(), 620, 540, 1);
        require(Math.abs(overview.x(artwork.left()) - 48) < 0.00001
                        && Math.abs(overview.x(artwork.right()) - 1192) < 0.00001,
                "Overview places equal side margins around the visible artwork");
        for (RegionMap.Point point : List.of(new RegionMap.Point(0.2, 0.34), new RegionMap.Point(0.98, 0.97))) {
            RegionMap.Viewport following = fitted.centerOn(point, 620, 540, 2);
            require(Math.abs(following.x(point.x()) - 620) < 0.00001
                            && Math.abs(following.y(point.y()) - 540) < 0.00001
                            && following.width() == overview.width() * 2,
                    "Follow doubles the scale and centers the current position even at the map edge");
        }
    }

    private static void testViewportGestures() {
        RegionMap.Bounds source = new RegionMap.Bounds(0.08, 0.02, 0.88, 0.65);
        RegionMap.Viewport fitted = RegionMap.Viewport.fit(700, 560, 640, 360, source);
        RegionMap.Point anchor = new RegionMap.Point(0.37, 0.22);
        double oldX = fitted.x(anchor.x());
        double oldY = fitted.y(anchor.y());
        RegionMap.Viewport moved = fitted.move(oldX, oldY, oldX + 35, oldY + 45, 1.5)
                .constrain(700, 560, RegionMap.Bounds.FULL);
        require(Math.abs(moved.x(anchor.x()) - oldX - 35) < 0.00001
                        && Math.abs(moved.y(anchor.y()) - oldY - 45) < 0.00001,
                "Pinching and panning keep the same image point under the moving fingers");
        RegionMap.Point selected = moved.point(moved.x(anchor.x()), moved.y(anchor.y()));
        require(Math.abs(selected.x() - anchor.x()) < 0.00001 && Math.abs(selected.y() - anchor.y()) < 0.00001,
                "A route tap uses the same transform as the zoomed map");
        RegionMap.Viewport clamped = moved.move(0, 0, 10000, -10000, 1)
                .constrain(700, 560, RegionMap.Bounds.FULL);
        require(Math.abs(clamped.x(0) - 525) < 0.00001 && Math.abs(clamped.y(1) - 140) < 0.00001,
                "Dragging past the edges leaves part of the map on screen");
    }

    private static void testRegionalMap() {
        MapSession session = new MapSession();
        MapSession.Frame start = regional("Save1", "A", "0.2", "0.3", 1, true, 4, "-\t-\t-");
        RegionMap.Key key = start.nativeState().key();
        RegionMap.Bounds room = new RegionMap.Bounds(0.1, 0.2, 0.6, 0.5);
        RegionMap region = new RegionMap(key, new byte[0], Map.of("A", room,
                "B", new RegionMap.Bounds(0.5, 0.2, 0.75, 0.5), "C", room, "D", room, "E", room),
                Map.of("A", List.of("B", "C", "D"), "B", List.of("A", "E"),
                        "C", List.of("E"), "D", List.of("B", "E")));
        session.cache(region);
        require(session.region(key) == null, "Images require an active owned map");
        session.receive(start, 1);
        session.cache(region);
        require(region.routes("A", "E").equals(List.of(List.of("A", "B", "E"),
                List.of("A", "C", "E"), List.of("A", "D", "E"))), "Three distinct routes in step order");
        require(region.routes("E", "A").isEmpty() && region.routes("A", "Dark").isEmpty(),
                "One-way passages and dark rooms are respected");
        require(region.destinations(new RegionMap.Point(0.55, 0.3)).equals(List.of("A", "B", "C", "D", "E")),
                "An overlapping tap returns every visible candidate");
        RegionMap.Viewport viewport = RegionMap.Viewport.fit(500, 250, 1200, 600, room);
        RegionMap.Point click = viewport.point(viewport.x(0.3), viewport.y(0.4));
        require(Math.abs(click.x() - 0.3) < 0.00001 && Math.abs(click.y() - 0.4) < 0.00001
                && viewport.point(0, 0) == null, "Cropped image hit tests invert the display coordinates");

        session.receive(start, 2);
        session.receive(start, 3);
        session.receive(regional("Save1", "B", "0.55", "0.30", 1, true, 4, "-\t-\t-"), 4);
        require(session.trail(key, false).size() == 2, "A trail crosses rooms without duplicate standing samples");
        session.receive(regional("Save1", "Dark", "0.56", "0.30", 1, true, 4, "-\t-\t-"), 5);
        session.receive(regional("Save1", "B", "0.56", "0.52", 1, true, 4, "-\t-\t-"), 5);
        require(session.trail(key, false).size() == 2, "An unrevealed room adds no points");
        session.receive(regional("Save1", "A", "0.2", "0.3", 1, true, 5, "B\t0.55\t0.30"), 6);
        require(session.hasPreviousTrail(key) && session.trail(key, true).size() == 2
                && session.trail(key, false).size() == 1, "A death rotates current and prior life");
        session.receive(regional("Save1", "A", "-", "-", 1, true, 5, "B\t0.55\t0.30"), 7);
        require(session.trail(key, false).size() == 1, "Unavailable Compass samples add no points");
        session.receive(regional("Save1", "A", "0.2", "0.3", 1, true, 8, "-\t-\t-"), 8);
        require(!session.hasPreviousTrail(key), "A missed life discards uncertain history");

        session.receive(MapSession.Frame.parse(regionalLine("Save1", "A", "0.2", "0.3", 1, true, 8, "-\t-\t-")
                .replace("\t0\t0\tSave1\t", "\t1\t1\tSave1\t")), 9);
        require(session.visibleMap(9).pinned(), "Regional chord pins");
        session.disconnect();
        require(session.visibleMap(10) == null, "Regional disconnect hides the map");
        session.receive(regional("Save1", "A", "0.25", "0.3", 1, true, 8, "-\t-\t-"), 11);
        require(session.visibleMap(11).pinned() && session.region(key) == region,
                "The same session restores the pin and cached art");
        MapSession.Frame revision = regional("Save1", "A", "0.25", "0.3", 2, true, 8, "-\t-\t-");
        session.receive(revision, 12);
        require(session.region(revision.nativeState().key()) == null, "Old art cannot appear during a revision change");
        session.cache(new RegionMap(revision.nativeState().key(), region.picture(), region.rooms(), region.passages()));
        require(session.region(key) == null, "New art evicts the old revision");
        session.receive(regional("Save1", "Unknown", "-", "-", 2, false, 8, "-\t-\t-"), 13);
        require(!session.visibleMap(13).frame().nativeState().owned(), "The pinned view receives the unowned status");
        session.receive(regional("Save2", "A", "0.2", "0.3", 1, true, 0, "-\t-\t-"), 14);
        require(session.visibleMap(14) == null && session.region(revision.nativeState().key()) == null,
                "A new save session starts with an empty cache and pin");
        expectRejected(regionalLine("Save1", "A", "0.2", "0.3", 1, false, 4, "-\t-\t-"));
        expectRejected(regionalLine("Save1", "A", "-", "-", 1, true, 4, "B\t-\t-"));
    }

    private static void testImageTransport() throws Exception {
        MapSession session = new MapSession();
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a2d8AAAAASUVORK5CYII=");
        String valid = regionalLine("Save1", "A", "0.2", "0.3", 1, true, 0, "-\t-\t-");
        RegionMap.Key key = MapSession.Frame.parse(valid).nativeState().key();
        String header = "HKMAP/IMAGE\t" + MapSession.PROGRAM_ID + "\t" + MapSession.BUILD_ID
                + "\tSave1\tCrossroads\t1\t" + png.length + "\t2\t1\n";
        String rooms = "A\t0.1\t0.2\t0.4\t0.5\nB\t0.5\t0.2\t0.8\t0.5\n";
        try (TelemetryServer server = new TelemetryServer(session, 0);
             Socket socket = new Socket("127.0.0.1", server.port())) {
            OutputStream output = socket.getOutputStream();
            output.write((valid + "\n" + header + rooms + "A\tB\n").getBytes(StandardCharsets.US_ASCII));
            output.write(png);
            output.write((valid + "\n").getBytes(StandardCharsets.US_ASCII));
            waitFor(() -> session.region(key) != null, "A PNG and visible graph follow the regional frame");
            require(session.region(key).routes("A", "B").equals(List.of(List.of("A", "B"))),
                    "An image message preserves directed passages");
            waitFor(() -> !session.trail(key, false).isEmpty(), "An image message preserves the next frame boundary");
            output.write((header + rooms + "A\tDark\n").getBytes(StandardCharsets.US_ASCII));
            waitFor(() -> session.latestFrame(System.nanoTime()) == null, "A passage into a dark room is rejected");
        }
    }

    private static MapSession.Frame regional(String session, String room, String x, String y, int revision,
                                             boolean owned, int life, String shade) {
        return MapSession.Frame.parse(regionalLine(session, room, x, y, revision, owned, life, shade));
    }

    private static String regionalLine(String session, String room, String x, String y, int revision,
                                       boolean owned, int life, String shade) {
        return PREFIX.replace("HKMAP/1", "HKMAP/3") + "\tCrossroads\t" + room + "\t" + x + "\t" + y
                + "\t0\t0\t" + session + "\t" + revision + "\t" + (owned ? 1 : 0) + "\t" + life + "\t" + shade;
    }

    private static MapSession.Frame frame(String area, String room, String x, String y, boolean l1, boolean l3) {
        return MapSession.Frame.parse(line(area, room, x, y, l1, l3));
    }

    private static String line(String area, String room, String x, String y, boolean l1, boolean l3) {
        return PREFIX + "\t" + area + "\t" + room + "\t" + x + "\t" + y + "\t" + (l1 ? 1 : 0) + "\t" + (l3 ? 1 : 0);
    }

    private static void expectRejected(String line) {
        try {
            MapSession.Frame.parse(line);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Invalid frame accepted");
    }

    private static void waitFor(BooleanSupplier condition, String description) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(5);
        }
        require(condition.getAsBoolean(), description);
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
