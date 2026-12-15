package dev.hkmap.companion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Name coverage runs on the JVM without invoking Android drawing code. */
public final class BossInkTest {
    public static void main(String[] args) {
        for (JournalEntry row : BossJournal.bosses(Map.of())) {
            checkHidden(row.name());
        }
        checkHidden(null);
        checkHidden("");
        checkHidden("Unknown");
        checkHidden("Hornet");
        checkHidden("killedGrimm");

        Map<String, String> complete = new HashMap<>();
        for (String key : BossJournal.fields()) complete.put(key, "true");
        complete.put("bossRushMode", "false");
        Set<String> faces = new HashSet<>();
        for (JournalEntry row : BossJournal.bosses(complete)) {
            if (!BossInk.supports(row.name())) throw new AssertionError("Missing face for " + row.name());
            if (!faces.add(row.name())) throw new AssertionError("Repeated name " + row.name());
        }
        if (faces.size() != 47) throw new AssertionError("Unexpected face count " + faces.size());
        System.out.println("Boss art passed for 47 revealed names and hidden entries");
    }

    private static void checkHidden(String name) {
        // A hidden name must return before allocating a Path or touching the Canvas.
        if (BossInk.supports(name) || BossInk.draw(null, name)) {
            throw new AssertionError("Unexpected portrait for " + name);
        }
    }
}
