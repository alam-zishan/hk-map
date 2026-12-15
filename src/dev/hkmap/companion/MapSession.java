package dev.hkmap.companion;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class MapSession {
    static final int MAP_CACHE_SIZE = 14;
    static final long TRAIL_AGE = TimeUnit.SECONDS.toNanos(18);
    static final String PROGRAM_ID = "0100633007D48000";
    static final String BUILD_ID = "155C8506C654FB4DB14CC3AA668D029E";
    static final String ENABLED_KEY = "enabled." + PROGRAM_ID;
    static final int TIMEOUT_MS = 1500;
    private static final Pattern AREA_ID = Pattern.compile("[A-Za-z0-9_ -]{1,48}");
    private static final Pattern AREA_SEPARATOR = Pattern.compile("[_\\s]+");
    private static final Pattern AREA_INITIAL = Pattern.compile("\\b[a-z]");

    record NativeState(RegionMap.Key key, boolean owned, long life, String shadeRoom, RegionMap.Point shade) {}
    record TrailPoint(RegionMap.Key key, String room, RegionMap.Point point, long time) {
        double strength(long now) {
            return Math.min(1, Math.max(0, 1 - (double) (now - time) / TRAIL_AGE));
        }
    }

    record Frame(String area, String room, double x, double y, boolean l1, boolean l3,
                 boolean roomCoordinates, NativeState nativeState) {
        static Frame parse(String line) {
            String[] fields = line.split("\t", -1);
            boolean regional = fields[0].equals("HKMAP/3");
            if (fields.length != (regional ? 16 : 9)
                    || !(regional || fields[0].equals("HKMAP/1") || fields[0].equals("HKMAP/2"))
                    || !matchesGame(fields[1], fields[2])
                    || !validArea(fields[3]) || !validArea(fields[4])) {
                throw new IllegalArgumentException("Unsupported map frame");
            }
            boolean roomCoordinates = fields[0].equals("HKMAP/2");
            double x = coordinate(fields[5], roomCoordinates);
            double y = coordinate(fields[6], roomCoordinates);
            if (Double.isNaN(x) != Double.isNaN(y)) {
                throw new IllegalArgumentException("Incomplete position");
            }
            NativeState nativeState = null;
            if (regional) {
                RegionMap.Key key = mapKey(fields[9], fields[3], fields[10]);
                boolean owned = button(fields[11]);
                long life = Long.parseLong(fields[12]);
                String shadeRoom = fields[13].equals("-") ? null : fields[13];
                RegionMap.Point shade = RegionMap.Point.parse(fields[14], fields[15]);
                if (life < 0 || (shadeRoom != null && !validArea(shadeRoom))
                        || (shadeRoom == null) != (shade == null)
                        || (!owned && (!Double.isNaN(x) || shade != null))) {
                    throw new IllegalArgumentException("Invalid regional map state");
                }
                nativeState = new NativeState(key, owned, life, shadeRoom, shade);
            }
            return new Frame(fields[3], fields[4], x, y, button(fields[7]), button(fields[8]),
                    roomCoordinates, nativeState);
        }

        private static double coordinate(String value, boolean roomCoordinates) {
            if (value.equals("-")) {
                return Double.NaN;
            }
            double coordinate = Double.parseDouble(value);
            if (!Double.isFinite(coordinate) || (roomCoordinates ? Math.abs(coordinate) > 10000
                    : coordinate < 0 || coordinate > 1)) {
                throw new IllegalArgumentException("Position is outside the map");
            }
            return coordinate;
        }

        private static boolean button(String value) {
            return switch (value) {
                case "1" -> true;
                case "0" -> false;
                default -> throw new IllegalArgumentException("Invalid button state");
            };
        }
    }

    record VisibleMap(Frame frame, boolean pinned) {}

    private Frame frame;
    private long lastFrame;
    private boolean pinned;
    private boolean openRequested;
    private boolean waitForL1Up;
    private String nativeSession;
    private long life;
    private final LinkedHashMap<RegionMap.Key, RegionMap> maps = new LinkedHashMap<>(4, 0.75f, true);
    private ArrayDeque<TrailPoint> current = new ArrayDeque<>();
    private ArrayDeque<TrailPoint> previous = new ArrayDeque<>();

    static boolean matchesGame(String program, String build) {
        return PROGRAM_ID.equals(program) && BUILD_ID.equals(build);
    }

    static RegionMap.Key mapKey(String session, String area, String revision) {
        if (!validArea(session) || session.equals("-") || !validArea(area)
                || !validArea(revision) || revision.equals("-")) {
            throw new IllegalArgumentException("Invalid map key");
        }
        return new RegionMap.Key(session, area, revision);
    }

    static boolean validArea(String value) {
        return !value.isBlank() && AREA_ID.matcher(value).matches();
    }

    static String areaLabel(String area) {
        if (area.equals("Room_Tram")) {
            return "Tram";
        }
        String words = AREA_SEPARATOR.matcher(area).replaceAll(" ").trim().toLowerCase(Locale.ROOT);
        if (words.isEmpty()) {
            return "Unknown";
        }
        StringBuilder label = new StringBuilder(words);
        Matcher initials = AREA_INITIAL.matcher(words);
        while (initials.find()) {
            int index = initials.start();
            label.setCharAt(index, Character.toUpperCase(words.charAt(index)));
        }
        return label.toString();
    }

    static String imageKey(String area) {
        return "image." + PROGRAM_ID + "." + area;
    }

    synchronized void receive(Frame next, long now) {
        expire(now);
        NativeState state = next.nativeState();
        String sessionId = state == null ? null : state.key().session();
        if (!Objects.equals(nativeSession, sessionId)) {
            nativeSession = sessionId;
            life = 0;
            maps.clear();
            current.clear();
            previous.clear();
            resetView();
        }
        if (state != null) {
            if (state.life() < life) {
                return;
            }
            if (state.life() > life) {
                previous = state.life() - life == 1 ? current : new ArrayDeque<>();
                current = new ArrayDeque<>();
                life = state.life();
            }
            if (!state.owned()) {
                maps.keySet().removeIf(key -> key.area().equals(state.key().area()));
            }
            RegionMap region = maps.get(state.key());
            RegionMap.Point projected = new RegionMap.Point(next.x(), next.y());
            if (state.owned() && region != null && region.contains(next.room(), projected)) {
                TrailPoint point = new TrailPoint(state.key(), next.room(), projected, now);
                TrailPoint last = current.peekLast();
                if (last == null || !last.key().equals(point.key()) || !last.room().equals(point.room())
                        || Math.hypot((last.point().x() - next.x()) * 1920, (last.point().y() - next.y()) * 1080) >= 7) {
                    if (current.size() == 4096) {
                        current.removeFirst();
                    }
                    current.addLast(point);
                }
            }
        }
        if (!next.l1()) {
            waitForL1Up = false;
        }
        if (next.l3() && frame != null && !frame.l3()) {
            if (pinned) {
                pinned = false;
                waitForL1Up = next.l1();
            } else if (!waitForL1Up && next.l1()) {
                pinned = true;
            }
        }
        if (openRequested && state != null && state.owned() && !next.l1() && !next.l3()) {
            pinned = true;
            openRequested = false;
        }
        frame = next;
        lastFrame = now;
    }

    synchronized VisibleMap visibleMap(long now) {
        expire(now);
        if (frame == null || (!pinned && (!frame.l1() || waitForL1Up))) {
            return null;
        }
        return new VisibleMap(frame, pinned);
    }

    synchronized Frame latestFrame(long now) {
        expire(now);
        return frame;
    }

    synchronized void cache(RegionMap map) {
        if (frame == null || frame.nativeState() == null || !frame.nativeState().owned()
                || !map.key().equals(frame.nativeState().key())) {
            return;
        }
        put(map);
    }

    synchronized void cacheTile(RegionMap map) {
        if (frame == null || frame.nativeState() == null || !frame.nativeState().owned()) return;
        RegionMap.Key active = frame.nativeState().key();
        if (active.session().equals(map.key().session()) && active.revision().equals(map.key().revision())
                && !active.area().equals(map.key().area()) && map.world() != null) {
            put(map);
        }
    }

    private void put(RegionMap map) {
        maps.keySet().removeIf(key -> key.area().equals(map.key().area()) && !key.equals(map.key()));
        maps.put(map.key(), map);
        while (maps.size() > MAP_CACHE_SIZE) {
            maps.remove(maps.keySet().iterator().next());
        }
    }

    synchronized RegionMap region(RegionMap.Key key) {
        return maps.get(key);
    }

    synchronized List<RegionMap> atlas() {
        if (frame == null || frame.nativeState() == null || !frame.nativeState().owned()) return List.of();
        return maps.values().stream().filter(map -> map.world() != null
                        && map.key().revision().equals(frame.nativeState().key().revision()))
                .collect(Collectors.toUnmodifiableList());
    }

    synchronized List<TrailPoint> recent(RegionMap.Key key, long now) {
        var result = new java.util.ArrayList<TrailPoint>();
        var points = current.descendingIterator();
        while (points.hasNext() && result.size() < 128) {
            TrailPoint sample = points.next();
            if (sample.strength(now) <= 0) break;
            if (sample.key().equals(key)) result.add(sample);
        }
        return result;
    }

    synchronized List<TrailPoint> trail(RegionMap.Key key, boolean lastLife) {
        return (lastLife ? previous : current).stream().filter(point -> point.key().equals(key))
                .collect(Collectors.toUnmodifiableList());
    }

    synchronized boolean hasPreviousTrail(RegionMap.Key key) {
        return previous.stream().anyMatch(point -> point.key().equals(key));
    }

    synchronized void requestOpen() {
        openRequested = true;
    }

    synchronized boolean waitingToOpen() {
        return openRequested;
    }

    synchronized void unpin() {
        openRequested = false;
        pinned = false;
        waitForL1Up = frame != null && frame.l1();
    }

    synchronized void disconnect() {
        frame = null;
        if (nativeSession == null) {
            resetView();
        }
    }

    private void resetView() {
        frame = null;
        pinned = false;
        waitForL1Up = false;
    }

    private void expire(long now) {
        if (frame != null && now - lastFrame >= TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MS)) {
            disconnect();
        }
    }
}
