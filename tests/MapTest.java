package dev.hkmap.companion;

import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
        testAtlas();
        testWorldInk();
        testRoomGuide();
        testRouteProgress();
        testViewportGestures();
        testMapPresets();
        testDoorways();
        testImageTransport();
        testFrameReuse();
        testRefreshTiming();
        System.out.println("Pin, gestures, transport, atlas, fading dots, directed routes and life history passed.");
    }

    private static void testMapPresets() {
        require(MapSession.areaLabel("ancient_basin").equals("Ancient Basin")
                        && MapSession.areaLabel("  ROYAL__waterways ").equals("Royal Waterways")
                        && MapSession.areaLabel("Room_Tram").equals("Tram"),
                "Display labels normalize area names");
        MapSession.Frame stagFrame = regional("Save1", MapSession.STAG_TRAVEL_SCENE, "-", "-", 2, false, 1, "-\t-\t-");
        MapSession.Frame normalFrame = regional("Save1", "Room_Town_Stag_Station", "0.3", "0.4", 2, true, 1, "-\t-\t-");
        require(MapSession.isStagTravel(stagFrame)
                        && MapSession.frameTitle(stagFrame).equals("Stagways")
                        && !MapSession.isStagTravel(normalFrame)
                        && MapSession.frameTitle(normalFrame).equals("Crossroads")
                        && !MapSession.isStagTravel(null),
                "Stag travel scene switches the header to Stagways");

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

    private static void testAtlas() {
        MapSession session = new MapSession();
        MapSession.Frame live = regional("Save1", "A", "0.2", "0.3", 1, true, 0, "-\t-\t-");
        RegionMap.Key key = live.nativeState().key();
        session.requestOpen();
        require(session.waitingToOpen(), "An explicit open survives a paused game");
        session.receive(live, 0);
        require(session.visibleMap(0).pinned() && !session.waitingToOpen(), "Open pins without a controller chord");
        session.unpin();
        session.receive(live, 1);
        require(session.visibleMap(1) == null, "Unpin stays unpinned");
        session.requestOpen();
        session.receive(live, 2);
        require(session.visibleMap(2).pinned(), "Reopen on an existing connection");
        RegionMap.Bounds world = new RegionMap.Bounds(-4, -2, 4, 2);
        RegionMap map = new RegionMap(key, new byte[0], Map.of("A", RegionMap.Bounds.FULL), Map.of(), world);
        session.cache(map);
        for (int i = 1; i < 14; i++) {
            session.cacheTile(new RegionMap(new RegionMap.Key("Save1", "Map" + i, "1"),
                    new byte[0], Map.of(), Map.of(), world));
        }
        session.cacheTile(new RegionMap(new RegionMap.Key("Save2", "Wrong", "1"),
                new byte[0], Map.of(), Map.of(), world));
        session.cacheTile(new RegionMap(new RegionMap.Key("Save1", "Wrong", "2"),
                new byte[0], Map.of(), Map.of(), world));
        require(session.atlas().size() == 14 && session.region(key) == map, "Keep all owned maps without mixing saves");
        require(world.at(new RegionMap.Point(.5, .5)).equals(new RegionMap.Point(0, 0)), "Atlas placement");
        session.receive(live, 10);
        session.receive(live, 20);
        session.receive(regional("Save1", "A", "0.2001", "0.3", 1, true, 0, "-\t-\t-"), 30);
        require(session.recent(key, 30).size() == 1, "Standing still never stacks dots");
        require(session.recent(key, 30).get(0).strength(10 + MapSession.TRAIL_AGE / 2) == .5, "Dots fade by time");
        require(session.recent(key, 10 + MapSession.TRAIL_AGE).isEmpty(), "Dots disappear even while still");
        session.receive(regional("Save1", "A", "-", "-", 2, true, 0, "-\t-\t-"), 40);
        require(session.atlas().isEmpty(), "A bench revision hides older tiles");
    }

    private static void testWorldInk() {
        AtlasInk ink = new AtlasInk(320 * 128);
        // A room, a detached pin, white letters on a shadow and an arrow.
        for (int y = 24; y < 90; y++) {
            java.util.Arrays.fill(ink.pixels, y * 320 + 100, y * 320 + 240, 0xd9372f38);
            ink.pixels[y * 320 + 50] = 0xffffffff;
            ink.pixels[y * 320 + 51] = 0x10000000;
        }
        for (int y = 30; y < 46; y++) {
            java.util.Arrays.fill(ink.pixels, y * 320 + 260, y * 320 + 276, 0xff262d31);
        }
        java.util.Arrays.fill(ink.pixels, 45 * 320 + 6, 45 * 320 + 48, 0xffffffff);
        require(ink.clean(320, 128).equals(new AtlasInk.Crop(100, 24, 276, 90)), "Keep only art and pins");
        require(ink.pixels[45 * 320 + 50] == 0 && ink.pixels[45 * 320 + 51] == 0
                && ink.pixels[45 * 320 + 9] == 0, "World removes detached labels and arrows");
        java.util.Arrays.fill(ink.pixels, 0);
        require(ink.clean(320, 128) == null, "Do not fabricate a tile from empty artwork");
    }

    private static void testRoomGuide() {
        RegionMap.Bounds a = new RegionMap.Bounds(.1, .1, .5, .9);
        RegionMap.Bounds b = new RegionMap.Bounds(.5, .1, .9, .9);
        RegionMap region = new RegionMap(new RegionMap.Key("Test", "Peak", "1"), new byte[0],
                Map.of("a", a, "b", b), Map.of("a", List.of("b")));
        RoomGuide g = new RoomGuide(320, 200, (x, y) -> y < 50 || x < 110 ? 0xff333344 : 0);
        RegionMap.Point from = new RegionMap.Point(.2, .7), to = new RegionMap.Point(.83, .17);
        List<RegionMap.Point> line = g.plan(region, List.of("a", "b"), from, to).points();
        require(line.get(0).equals(from) && line.get(line.size() - 1).equals(to),
                "A route connects the Knight to the actual target");
        require(line.stream().anyMatch(point -> point.x() == .5 && point.y() < .25),
                "A tall shaft joins the upper passage instead of cutting across the empty middle");
        // A two-pixel vertical adjustment at the exit is inside the buffer.
        RoomGuide flat = new RoomGuide(1920, 1080, (x, y) -> y == 538 || x == 960 ? 0xff333344 : 0);
        RoomGuide.Plan straight = flat.plan(region, List.of("a", "b"), pixel(906, 538), pixel(1020, 540));
        require(straight.exit() == 1 && straight.locate("a", pixel(958, 538)).direction().equals("Head right →"),
                "Sub-buffer offsets at doors do not create a spurious turn");
        require(g.plan(region, List.of(), from, to) == null, "Unknown crossings never get a guide");
        require(g.plan(region, List.of("b"), to, to).target().equals(to), "The target can be in this room");
    }

    private static RegionMap.Point pixel(double x, double y) {
        return new RegionMap.Point(x / 1920, y / 1080);
    }

    private static void testRouteProgress() {
        // Crystal Peak, an upward entry followed by a right turn. The last
        // segment doubles back nearby in another room and must never match.
        String room = "Mines_13";
        List<RegionMap.Point> path = List.of(pixel(910, 464), pixel(910, 440),
                pixel(1015, 440), pixel(960, 439));
        RoomGuide.Plan guide = new RoomGuide.Plan(room, path, 2, new RegionMap.Point(1, 0), 1920, 1080);
        require(guide.locate(room, pixel(910, 462)).direction().equals("Head up ↑"), "Approach the bend");
        require(guide.locate(room, pixel(912, 449)).next() == 2, "Accept a near miss at the bend");
        RoomGuide.Progress ahead = guide.locate(room, pixel(962, 439));
        require(ahead.next() == 2 && ahead.direction().equals("Head right →"), "Skip a passed bend");
        require(guide.locate(room, pixel(982, 448)).next() == 2, "Allow movement alongside the route");
        require(guide.locate(room, pixel(1016, 439)).direction().equals("Head right →"),
                "Do not turn around at an estimated exit");
        require(guide.locate(room, pixel(932, 439)).dx() > ahead.dx(), "Backing up lengthens the line");
        require(guide.locate(room, pixel(911, 460)).next() == 1, "Restore the corner on backtracking");
        require(guide.locate(room, pixel(962, 439)).equals(ahead), "Rejoin after reversing");
        require(guide.locate("Mines_20", pixel(962, 439)) == null, "Reject stale room geometry");
        require(guide.locate(room, pixel(Double.NaN, 0)) == null, "No progress from a missing marker");
        RoomGuide.Plan local = new RoomGuide.Plan(room, path.subList(0, 3), 2, null, 1920, 1080);
        require(local.locate(room, pixel(1015, 440)).dx() == 0, "Stop at the actual tap inside the room");
        RoomGuide.Plan same = new RoomGuide.Plan(room, List.of(path.get(0), path.get(0)), 1, null, 1920, 1080);
        require(same.locate(room, path.get(0)).dy() == 0, "Zero-length guide is stable");
    }

    private static void testDoorways() {
        MapSession session = new MapSession();
        session.requestOpen();
        String shade = "B\t0.7\t0.42";
        MapSession.Frame start = regional("Save1", "A", ".49", ".42", 1, true, 3, shade);
        RegionMap.Key key = start.nativeState().key();
        RegionMap map = new RegionMap(key, new byte[]{1},
                Map.of("A", new RegionMap.Bounds(.4, .3, .5, .55),
                       "B", new RegionMap.Bounds(.5, .3, .8, .55)),
                Map.of("A", List.of("B"), "B", List.of("A")), RegionMap.Bounds.FULL);
        session.receive(start, 0);
        session.cache(map);
        require(session.visibleMap(0).pinned(), "A live map is pinned");
        RoomGuide geometry = new RoomGuide(1920, 1080, (x, y) -> 0xff333344);
        for (int i = 1; i <= 4; i++) {
            String room = i % 2 == 1 ? "A" : "B";
            String other = room.equals("A") ? "B" : "A";
            String x = room.equals("A") ? ".504" : ".496";
            MapSession.Frame over = regional("Save1", room, x, ".42", 1, true, 3, shade);
            session.receive(over, i);
            RegionMap.Point point = new RegionMap.Point(over.x(), over.y());
            require(!map.contains(room, point) && map.tracksKnight(room, point),
                    "The Knight can overshoot a door without widening taps or Shade bounds");
            require(session.visibleMap(i).frame() == over, "Show each room handoff without losing the pin");
            RoomGuide.Plan plan = geometry.plan(map, List.of(room, other), point, map.rooms().get(other).center());
            require(plan.locate(room, point).direction().equals(room.equals("A") ? "Head right →" : "Head left ←"),
                    "A route started at a door points into the next room");
        }
        require(!map.tracksKnight("A", pixel(973, 454)) && !map.tracksKnight("Unknown", pixel(960, 454)),
                "Limit the doorway buffer to known room edges");
        session.receive(start, 10);
        session.visibleMap(10);
        int dots = session.trail(key, false).size();
        MapSession.Frame missing = regional("Save1", "B", "-", "-", 1, true, 3, shade);
        session.receive(missing, 11);
        require(session.visibleMap(12).frame() == start && session.latestFrame(12) == missing
                && session.trail(key, false).size() == dots, "A gap holds only the display");
        require(session.visibleMap(10 + MapSession.DOOR_GRACE).frame() == missing,
                "A sustained loss of the Compass cannot show an old position");
        long now = TimeUnit.SECONDS.toNanos(1);
        session.receive(start, now);
        session.visibleMap(now);
        now += TimeUnit.SECONDS.toNanos(3);
        require(session.latestFrame(now) == null && session.visibleMap(now).paused(),
                "A first load can exceed the live timeout without revealing the app below");
        session.disconnect();
        require(session.visibleMap(now).paused(), "Socket loss keeps the last native view paused");
        session.receive(start, ++now);
        session.cache(new RegionMap(key, new byte[]{1}, Map.of(), Map.of()));
        require(!session.visibleMap(now).paused() && session.region(key) == map,
                "A repeated image on reconnect cannot wipe a complete layout");
        session.receive(regional("Save1", "B", "-", "-", 1, true, 3, "-\t-\t-"), ++now);
        require(session.visibleMap(now).frame().nativeState().shade() == null,
                "A cleared Shade overrides the hold immediately");
        session.receive(start, ++now);
        session.visibleMap(now);
        session.receive(regional("Save1", "B", "-", "-", 1, true, 4, shade), ++now);
        require(session.visibleMap(now).frame().nativeState().life() == 4, "Never hold a previous life");
        session.disconnect();
        session.unpin();
        require(session.visibleMap(now) == null, "Unpin still works when paused");
    }

    private static void testImageTransport() throws Exception {
        MapSession session = new MapSession();
        session.requestOpen();
        AtomicInteger updates = new AtomicInteger();
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a2d8AAAAASUVORK5CYII=");
        String valid = regionalLine("Save1", "A", "0.2", "0.3", 1, true, 0, "-\t-\t-");
        RegionMap.Key key = MapSession.Frame.parse(valid).nativeState().key();
        String header = "HKMAP/IMAGE\t" + MapSession.PROGRAM_ID + "\t" + MapSession.BUILD_ID
                + "\tSave1\tCrossroads\t1\t" + png.length + "\t2\t1\n";
        String rooms = "A\t0.1\t0.2\t0.4\t0.5\nB\t0.5\t0.2\t0.8\t0.5\n";
        try (TelemetryServer server = new TelemetryServer(session, 0, updates::incrementAndGet);
             Socket socket = new Socket("127.0.0.1", server.port())) {
            OutputStream output = socket.getOutputStream();
            output.write(((valid + "\n").repeat(20) + header + rooms + "A\tB\n").getBytes(StandardCharsets.US_ASCII));
            output.write(png);
            output.write((valid + "\n").getBytes(StandardCharsets.US_ASCII));
            waitFor(() -> session.region(key) != null, "A PNG and visible graph follow the regional frame");
            require(session.region(key).routes("A", "B").equals(List.of(List.of("A", "B"))),
                    "An image message preserves directed passages");
            waitFor(() -> !session.trail(key, false).isEmpty(), "An image message preserves the next frame boundary");
            String prefix = "HKMAP/" + "LAYOUT\t" + MapSession.PROGRAM_ID + "\t" + MapSession.BUILD_ID;
            output.write((prefix + "\tSave1\tCrossroads\t1\t0\t2\t1\t-4\t-2\t4\t2\n" + rooms + "B\tA\n")
                    .getBytes(StandardCharsets.US_ASCII));
            output.write((prefix.replace("LAYOUT", "TILE") + "\tSave1\tPeak\t1\t" + png.length
                    + "\t0\t0\t4\t-2\t12\t2\n").getBytes(StandardCharsets.US_ASCII));
            output.write(png);
            waitFor(() -> session.atlas().size() == 2, "A background tile is placed without switching the active room");
            require(session.region(key).routes("B", "A").size() == 1, "Live layout replaces demo graph");
            output.write((header + rooms + "A\tDark\n").getBytes(StandardCharsets.US_ASCII));
            waitFor(() -> updates.get() >= 6 && session.latestFrame(System.nanoTime()) == null,
                    "A passage into a dark room is rejected");
            require(updates.get() == 6, "Notify for position, image, first dot, layout, tile and disconnect only");
        }
    }

    private static void testFrameReuse() {
        MapSession.Frame.Decoder decoder = new MapSession.Frame.Decoder();
        String line = regionalLine("Save1", "A", "0.2", "0.3", 1, true, 0, "-\t-\t-")
                .replace("HKMAP/3", "HKMAP/5") + "\t7\t7\t7\t0\t55\t66\t11\t33\t29";
        MapSession.Frame first = decoder.parse(line);
        require(decoder.parse(line) == first, "A heartbeat reuses the last validated frame");
        MapSession.Frame moved = decoder.parse(line.replace("0.2", "0.2345678"));
        require(moved.x() == 0.2345678 && moved.nativeState() == first.nativeState()
                && moved.vitals() == first.vitals(), "Motion keeps unchanged metadata");
        for (String changed : List.of(line.replace("0.2\t0.3", "-\t-"), line.replace("\t29", "\t30"),
                line.replace("A\t0.2", "B\t0.2"), line.replace("Save1", "Save2"),
                line.replace("\t0\t0\tSave1", "\t1\t1\tSave1"))) {
            require(decoder.parse(changed).equals(MapSession.Frame.parse(changed)), "Every changed field reaches the UI");
        }
        decoder.parse(line);
        for (String invalid : List.of(line.replace("0.2", "-"), line.replace("0.3", "1.1"),
                line.replace("0.2", "0.2\t"), line.replace("\t29", "\t-1"))) {
            try {
                decoder.parse(invalid);
                throw new AssertionError("A malformed update bypassed validation");
            } catch (IllegalArgumentException expected) {}
        }
        String unowned = regionalLine("Save1", "A", "-", "-", 1, false, 0, "-\t-\t-");
        decoder.parse(unowned);
        try {
            decoder.parse(unowned.replace("A\t-\t-", "A\t0.1\t0.3"));
            throw new AssertionError("Unowned maps cannot gain a marker through a position update");
        } catch (IllegalArgumentException expected) {}
    }

    private static void testRefreshTiming() {
        MapSession session = new MapSession();
        String line = regionalLine("Save1", "A", "0.2", "0.3", 1, true, 0, "-\t-\t-");
        MapSession.Frame.Decoder decoder = new MapSession.Frame.Decoder();
        MapSession.Frame start = decoder.parse(line);
        RegionMap.Key key = start.nativeState().key();
        session.receive(start, 0);
        session.cache(new RegionMap(key, new byte[0], Map.of("A", RegionMap.Bounds.FULL),
                Map.of(), RegionMap.Bounds.FULL));
        MapSession.Frame moved = decoder.parse(line.replace("0.2", "0.4"));
        require(!session.receive(moved, 1) && session.latestTrailPoint().point().x() == 0.4,
                "Hidden native motion records the trail without waking the UI");
        require(session.receive(decoder.parse(line.replace("\t0\t0\tSave1", "\t1\t0\tSave1")), 2)
                && session.visibleMap(2) != null, "L1 still opens the preview");
        start = decoder.parse(line);
        require(session.receive(start, 3) && session.visibleMap(3) == null, "L1 release closes the preview immediately");
        session.requestOpen();
        require(session.receive(start, 4) && session.visibleMap(4).pinned(), "A heartbeat can complete a pending open");

        long now = TimeUnit.SECONDS.toNanos(20);
        long timeout = TimeUnit.MILLISECONDS.toNanos(MapSession.TIMEOUT_MS);
        long interval = TimeUnit.MILLISECONDS.toNanos(40);
        for (long time = interval; time <= now; time += interval) {
            require(!session.receive(decoder.parse(line), time),
                    "A stationary heartbeat does not wake the UI");
        }
        require(session.nextRefreshNanos(now) == timeout, "Each heartbeat renews the timer");
        MapSession.Frame missing = decoder.parse(line.replace("0.2\t0.3", "-\t-"));
        require(session.receive(missing, now + 1) && session.visibleMap(now + 1).frame() == start
                && session.nextRefreshNanos(now + 1) == MapSession.DOOR_GRACE - 1,
                "Door grace starts at the last stationary sample");
        require(!session.receive(missing, now + 2)
                && session.visibleMap(now + MapSession.DOOR_GRACE).frame() == missing,
                "Repeated missing samples cannot extend the hold");
        long stale = now + 2 + timeout;
        require(session.visibleMap(stale).paused() && session.nextRefreshNanos(stale) == Long.MAX_VALUE,
                "A stalled feed pauses without polling");
        require(session.receive(missing, stale + 1) && !session.visibleMap(stale + 1).paused(),
                "Identical data resumes a stalled feed");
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
