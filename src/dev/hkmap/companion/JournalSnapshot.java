package dev.hkmap.companion;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** A complete, read-only projection of the save on disk, independent of map telemetry. */
record JournalSnapshot(int slot, long savedAt, Map<String,String> data) {
    static int liveSlot(String session) {
        if (session == null || !session.matches("Live_[0-9]{1,20}_[1-4]")) return 0;
        return session.charAt(session.length() - 1) - '0';
    }

    static JournalSnapshot read(int slot, Set<String> fields, InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(65537);
        if (bytes.length > 65536) throw new IOException("Oversized snapshot");
        String[] lines = new String(bytes, StandardCharsets.US_ASCII).split("\n", -1);
        if (lines.length < 4 || !lines[lines.length-1].isEmpty() || !".".equals(lines[lines.length-2])) {
            throw new IOException("Save unavailable");
        }
        String[] header = lines[0].split(" ");
        if (header.length != 3 || !"HKJ1".equals(header[0]) || !Integer.toString(slot).equals(header[1])
                || !header[2].matches("[0-9]{1,11}")) throw new IOException("Unmatched save");
        Map<String,String> values = new HashMap<>();
        for (int i = 1; i < lines.length - 2; i++) {
            String[] row = lines[i].split(" ", -1);
            if (row.length != 2 || !fields.contains(row[0]) || row[1].length() > 32
                    || !(row[1].equals("true") || row[1].equals("false") || validNumber(row[1]))
                    || values.put(row[0], row[1]) != null) throw new IOException("Invalid field");
        }
        return new JournalSnapshot(slot, Long.parseLong(header[2]), Map.copyOf(values));
    }

    private static boolean validNumber(String value) {
        try {
            return Double.isFinite(Double.parseDouble(value));
        } catch (NumberFormatException invalid) {
            return false;
        }
    }
}
