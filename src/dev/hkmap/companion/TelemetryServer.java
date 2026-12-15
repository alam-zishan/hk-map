package dev.hkmap.companion;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class TelemetryServer implements Closeable {
    static final int PORT = 42681;
    private static final int MAX_FRAME_BYTES = 512;
    private static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;
    private static final long PNG_SIGNATURE = 0x89504e470d0a1a0aL;

    private final ServerSocket listener;
    private final MapSession session;
    private volatile Socket client;

    TelemetryServer(MapSession session, int port) throws IOException {
        this.session = session;
        listener = new ServerSocket();
        try {
            listener.setReuseAddress(true);
            listener.bind(new InetSocketAddress("127.0.0.1", port));
        } catch (IOException error) {
            listener.close();
            throw error;
        }
        Thread worker = new Thread(this::serve, "hk-map-telemetry");
        worker.setDaemon(true);
        worker.start();
    }

    int port() {
        return listener.getLocalPort();
    }

    private void serve() {
        while (!listener.isClosed()) {
            try (Socket connection = listener.accept()) {
                client = connection;
                if (listener.isClosed()) {
                    return;
                }
                // A loading pause can outlast the UI freshness threshold.
                // Keep the socket so the relay need not resend every tile.
                connection.setSoTimeout(10_000);
                InputStream input = new BufferedInputStream(connection.getInputStream());
                String line;
                while ((line = readFrame(input)) != null) {
                    if (line.startsWith("HKMAP/TILE\t")) {
                        session.cacheTile(readRegion(line, input));
                    } else if (line.startsWith("HKMAP/IMAGE\t") || line.startsWith("HKMAP/LAYOUT\t")) {
                        session.cache(readRegion(line, input));
                    } else {
                        session.receive(MapSession.Frame.parse(line), System.nanoTime());
                    }
                }
            } catch (IllegalArgumentException invalidFrame) {
                // A different game or malformed position cannot resume a pinned map.
                session.unpin();
            } catch (IOException disconnected) {
                // Leave an explicit pin in place while waiting for the same feed.
            } finally {
                client = null;
                session.disconnect();
            }
        }
    }

    private RegionMap readRegion(String header, InputStream input) throws IOException {
        String[] fields = header.split("\t", -1);
        boolean layout = fields[0].equals("HKMAP/LAYOUT");
        boolean tile = fields[0].equals("HKMAP/TILE");
        if (fields.length != (layout || tile ? 13 : 9) || !MapSession.matchesGame(fields[1], fields[2])) {
            throw new IOException("Invalid map image header");
        }
        RegionMap.Key key = MapSession.mapKey(fields[3], fields[4], fields[5]);
        int length = layout ? boundedInt(fields[6], 0, 0) : boundedInt(fields[6], 33, MAX_IMAGE_BYTES);
        int roomCount = boundedInt(fields[7], 0, 256);
        int passageCount = boundedInt(fields[8], 0, 1024);
        Map<String, RegionMap.Bounds> rooms = new HashMap<>();
        for (int i = 0; i < roomCount; i++) {
            String[] room = readFields(input);
            if (room.length != 5 || !MapSession.validArea(room[0])
                    || rooms.putIfAbsent(room[0], RegionMap.Bounds.parse(room)) != null) {
                throw new IOException("Invalid map room");
            }
        }
        Map<String, List<String>> passages = new HashMap<>();
        for (int i = 0; i < passageCount; i++) {
            String[] passage = readFields(input);
            if (passage.length != 2 || !rooms.containsKey(passage[0]) || !rooms.containsKey(passage[1])
                    || passage[0].equals(passage[1])) {
                throw new IOException("Invalid map passage");
            }
            List<String> entries = passages.computeIfAbsent(passage[0], unused -> new ArrayList<>());
            if (!entries.contains(passage[1])) {
                entries.add(passage[1]);
            }
        }
        passages.replaceAll((room, entries) -> entries.stream().sorted().collect(Collectors.toUnmodifiableList()));
        if (layout) {
            RegionMap active = session.region(key);
            if (active == null) throw new IOException("Layout without matching art");
            return new RegionMap(key, active.picture(), Map.copyOf(rooms), Map.copyOf(passages),
                    RegionMap.Bounds.world(fields));
        }
        byte[] picture = input.readNBytes(length);
        if (picture.length != length) {
            throw new IOException("Incomplete map image");
        }
        ByteBuffer png = ByteBuffer.wrap(picture);
        if (png.getLong() != PNG_SIGNATURE || png.getInt() != 13 || png.getInt() != 0x49484452) {
            throw new IOException("Invalid PNG image");
        }
        int width = png.getInt();
        int height = png.getInt();
        if (width <= 0 || height <= 0 || width > 2048 || height > 2048
                || (long) width * height > 2_097_152) {
            throw new IOException("Map image is too large");
        }
        return new RegionMap(key, picture, Map.copyOf(rooms), Map.copyOf(passages),
                tile ? RegionMap.Bounds.world(fields) : null);
    }

    private static int boundedInt(String value, int minimum, int maximum) throws IOException {
        int result = Integer.parseInt(value);
        if (result < minimum || result > maximum) {
            throw new IOException("Invalid map image size");
        }
        return result;
    }

    private static String[] readFields(InputStream input) throws IOException {
        String line = readFrame(input);
        if (line == null) {
            throw new IOException("Incomplete map layout");
        }
        return line.split("\t", -1);
    }

    private static String readFrame(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int value;
        while ((value = input.read()) != -1) {
            if (value == '\n') {
                return bytes.toString(StandardCharsets.US_ASCII);
            }
            if (bytes.size() == MAX_FRAME_BYTES || (value != '\t' && (value < 32 || value > 126))) {
                throw new IOException("Invalid map frame");
            }
            bytes.write(value);
        }
        return null;
    }

    @Override
    public void close() throws IOException {
        Socket connection = client;
        try {
            listener.close();
        } finally {
            if (connection != null) {
                connection.close();
            }
        }
    }
}
