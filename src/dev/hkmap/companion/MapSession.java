package dev.hkmap.companion;

import java.util.ArrayDeque;
import java.util.ArrayList;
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
    static final String STAG_TRAVEL_SCENE = "Cinematic_Stag_travel";
    static final String ENABLED_KEY = "enabled." + PROGRAM_ID;
    static final int TIMEOUT_MS = 1500;
    private static final long TIMEOUT = TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MS);
    static final long DOOR_GRACE = TimeUnit.MILLISECONDS.toNanos(750);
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
                 boolean roomCoordinates, NativeState nativeState, KnightJournal.Vitals vitals) {
        Frame {
            if (Double.isNaN(x) != Double.isNaN(y)
                    || (nativeState != null && !nativeState.owned() && !Double.isNaN(x))) {
                throw new IllegalArgumentException("Invalid map position");
            }
        }

        static Frame parse(String line) {
            String[] fields = line.split("\t", -1);
            boolean geo = fields[0].equals("HKMAP/5");
            boolean status = geo || fields[0].equals("HKMAP/4");
            boolean regional = status || fields[0].equals("HKMAP/3");
            if (fields.length != (geo ? 25 : status ? 24 : regional ? 16 : 9)
                    || !(regional || fields[0].equals("HKMAP/1") || fields[0].equals("HKMAP/2"))
                    || !matchesGame(fields[1], fields[2])
                    || !validArea(fields[3]) || !validArea(fields[4])) {
                throw new IllegalArgumentException("Unsupported map frame");
            }
            boolean roomCoordinates = fields[0].equals("HKMAP/2");
            double x = coordinate(fields[5], roomCoordinates);
            double y = coordinate(fields[6], roomCoordinates);
            NativeState nativeState = null;
            if (regional) {
                RegionMap.Key key = mapKey(fields[9], fields[3], fields[10]);
                boolean owned = button(fields[11]);
                long life = Long.parseLong(fields[12]);
                String shadeRoom = fields[13].equals("-") ? null : fields[13];
                RegionMap.Point shade = RegionMap.Point.parse(fields[14], fields[15]);
                if (life < 0 || (shadeRoom != null && !validArea(shadeRoom))
                        || (shadeRoom == null) != (shade == null)
                        || (!owned && shade != null)) {
                    throw new IllegalArgumentException("Invalid regional map state");
                }
                nativeState = new NativeState(key, owned, life, shadeRoom, shade);
            }
            return new Frame(fields[3], fields[4], x, y, button(fields[7]), button(fields[8]),
                    roomCoordinates, nativeState, status ? KnightJournal.Vitals.parse(fields) : null);
        }

        // Each connection keeps only its last validated sample. Reuse the immutable
        // metadata when everything outside the two position fields matches exactly.
        static final class Decoder {
            private Frame frame;
            private String previous;
            private int positionStart, positionEnd;

            Frame parse(String line) {
                if (line.equals(previous)) return frame;
                if (previous != null && line.regionMatches(0, previous, 0, positionStart)) {
                    int split = line.indexOf('\t', positionStart);
                    int end = split < 0 ? -1 : line.indexOf('\t', split + 1);
                    int suffix = previous.length() - positionEnd;
                    if (end >= 0 && line.length() - end == suffix
                            && line.regionMatches(end, previous, positionEnd, suffix)) {
                        frame = new Frame(frame.area, frame.room,
                                coordinate(line.substring(positionStart, split), frame.roomCoordinates),
                                coordinate(line.substring(split + 1, end), frame.roomCoordinates),
                                frame.l1, frame.l3, frame.roomCoordinates, frame.nativeState, frame.vitals);
                        previous = line;
                        positionEnd = end;
                        return frame;
                    }
                }
                frame = Frame.parse(line);
                previous = line;
                positionStart = 0;
                for (int i = 0; i < 5; i++) positionStart = line.indexOf('\t', positionStart) + 1;
                positionEnd = line.indexOf('\t', line.indexOf('\t', positionStart) + 1);
                return frame;
            }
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

    record VisibleMap(Frame frame, boolean pinned, boolean paused) {}

    private Frame frame;
    private Frame presented;
    private long lastMappedAt;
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

    static boolean isStagTravel(Frame frame) {
        return frame != null && STAG_TRAVEL_SCENE.equals(frame.room());
    }

    static String frameTitle(Frame frame) {
        return isStagTravel(frame) ? "Stagways" : areaLabel(frame.area());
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

    // Return true when the UI has new data. Repeated samples still renew freshness.
    synchronized boolean receive(Frame next, long now) {
        expire(now);
        boolean changed = next != frame;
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
                return false;
            }
            if (state.life() > life) {
                previous = state.life() - life == 1 ? current : new ArrayDeque<>();
                current = new ArrayDeque<>();
                life = state.life();
            }
            if (!state.owned()) {
                if (changed) maps.keySet().removeIf(key -> key.area().equals(state.key().area()));
            } else if (addTrailPoint(next, state.key(), now)) {
                changed = true;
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
            changed = true;
        }
        // A held image must never cross a save, revision, ownership, life or Shade change.
        if (!pinned || (presented != null && !Objects.equals(presented.nativeState(), state))) presented = null;
        // A stationary Knight may have gone many seconds without a UI refresh.
        if (next == presented && lastMappedAt == lastFrame) lastMappedAt = now;
        // Position-only updates still record the trail while the native map is hidden.
        if (state != null && frame != null && frame.nativeState() == state
                && !pinned && !openRequested && !frame.l1() && !frame.l3()
                && !next.l1() && !next.l3()) changed = false;
        frame = next;
        lastFrame = now;
        return changed;
    }

    private boolean addTrailPoint(Frame next, RegionMap.Key key, long now) {
        if (Double.isNaN(next.x())) return false;
        TrailPoint last = current.peekLast();
        if (last != null && key.equals(last.key()) && next.room().equals(last.room())
                && Math.hypot((last.point().x() - next.x()) * 1920, (last.point().y() - next.y()) * 1080) < 7) {
            return false;
        }
        RegionMap region = maps.get(key);
        if (region == null) return false;
        RegionMap.Point projected = new RegionMap.Point(next.x(), next.y());
        if (!region.contains(next.room(), projected)) return false;
        if (current.size() == 4096) current.removeFirst();
        current.addLast(new TrailPoint(key, next.room(), projected, now));
        return true;
    }

    synchronized VisibleMap visibleMap(long now) {
        expire(now);
        if (frame == null) {
            // The feed can stall during a first room load. An explicit pin
            // owns the lower display until unpinned or a new session starts.
            return pinned && presented != null ? new VisibleMap(presented, true, true) : null;
        }
        if (!pinned && (!frame.l1() || waitForL1Up)) return null;
        NativeState state = frame.nativeState();
        RegionMap map = state == null ? null : maps.get(state.key());
        if (pinned && state != null && state.owned() && map != null && map.world() != null) {
            if (map.tracksKnight(frame.room(), new RegionMap.Point(frame.x(), frame.y()))) {
                lastMappedAt = lastFrame;
            } else if (presented != null && now - lastMappedAt < DOOR_GRACE
                    && map.tracksKnight(presented.room(), new RegionMap.Point(presented.x(), presented.y()))) {
                // Only the display holds a position. Missing samples never become trail points.
                return new VisibleMap(presented, true, false);
            }
            presented = frame;
        } else {
            presented = null;
        }
        return new VisibleMap(frame, pinned, false);
    }

    synchronized Frame latestFrame(long now) {
        expire(now);
        return frame;
    }

    // Called after visibleMap. A held position can expire before the feed does.
    synchronized long nextRefreshNanos(long now) {
        if (frame == null) return Long.MAX_VALUE;
        long delay = TIMEOUT - (now - lastFrame);
        if (presented != null && presented != frame) {
            delay = Math.min(delay, DOOR_GRACE - (now - lastMappedAt));
        }
        return Math.max(0, delay);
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
        RegionMap prior = maps.get(map.key());
        // On reconnect the relay repeats IMAGE before LAYOUT. Do not tear
        // down a complete map or its routes while the same PNG is in flight.
        if (prior != null && prior.world() != null && map.rooms().isEmpty()
                && map.world() == null) return;
        if (map.equals(prior)) return;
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
        var result = new ArrayList<TrailPoint>();
        recent(key, now, result);
        return result;
    }

    synchronized TrailPoint latestTrailPoint() {
        return current.peekLast();
    }

    synchronized void recent(RegionMap.Key key, long now, List<TrailPoint> result) {
        result.clear();
        var points = current.descendingIterator();
        while (points.hasNext() && result.size() < 128) {
            TrailPoint sample = points.next();
            if (now - sample.time() >= TRAIL_AGE) break;
            if (sample.key().equals(key)) result.add(sample);
        }
    }

    synchronized List<TrailPoint> trail(RegionMap.Key key, boolean lastLife) {
        var result = new ArrayList<TrailPoint>();
        trail(key, lastLife, result);
        return List.copyOf(result);
    }

    synchronized void trail(RegionMap.Key key, boolean lastLife, List<TrailPoint> result) {
        result.clear();
        for (TrailPoint point : lastLife ? previous : current) {
            if (point.key().equals(key)) result.add(point);
        }
    }

    synchronized boolean hasPreviousTrail(RegionMap.Key key) {
        for (TrailPoint point : previous) {
            if (point.key().equals(key)) return true;
        }
        return false;
    }

    synchronized void requestOpen() {
        openRequested = true;
    }

    synchronized boolean waitingToOpen() {
        // A pinned area still awaiting its first image has no frame to freeze.
        return openRequested || (pinned && nativeSession != null && frame == null && presented == null);
    }

    synchronized void unpin() {
        openRequested = false;
        pinned = false;
        presented = null;
        waitForL1Up = frame != null && frame.l1();
    }

    synchronized void disconnect() {
        frame = null;
        if (nativeSession == null) {
            resetView();
        }
    }

    private void resetView() {
        presented = null;
        frame = null;
        pinned = false;
        waitForL1Up = false;
    }

    private void expire(long now) {
        if (frame != null && now - lastFrame >= TIMEOUT) {
            disconnect();
        }
    }
}
