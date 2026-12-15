package dev.hkmap.companion;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

public final class JournalSnapshotTest {
    private static JournalSnapshot read(String feed) throws IOException {
        return JournalSnapshot.read(1, Set.of("hasDash", "geo"),
                new ByteArrayInputStream(feed.getBytes(StandardCharsets.US_ASCII)));
    }

    public static void main(String[] args) throws IOException {
        if (JournalSnapshot.liveSlot("Live_1800000000000000_3") != 3
                || JournalSnapshot.liveSlot("Other_1_2") != 0 || JournalSnapshot.liveSlot(null) != 0
                || JournalSnapshot.liveSlot("Live_123_0") != 0) throw new AssertionError("Slot selection");
        String header = "HKJ1 1 1234567890\n";
        JournalSnapshot saved = read(header + "geo 0\nhasDash false\n.\n");
        if (saved.savedAt() != 1234567890L || !saved.data().get("geo").equals("0")
                || !saved.data().get("hasDash").equals("false")) throw new AssertionError("Snapshot");
        for (String bad : List.of("HKJ1 2 123\ngeo 7\n.\n", header + "geo 0\n",
                header + "geo 1\ngeo 2\n.\n", header + "name abc\n.\n", header + "geo NaN\n.\n",
                header + "geo 6\n.\nextra\n", "a".repeat(65537))) {
            try {
                read(bad);
                throw new AssertionError("Invalid journal accepted");
            } catch (IOException expected) {}
        }
        System.out.println("Journal slot and snapshot checks passed.");
    }
}
