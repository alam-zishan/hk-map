package dev.hkmap.companion;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Exercise the drawing registry without initializing Android graphics. */
public final class CharmInkTest {
    public static void main(String[] args) {
        Set<String> names = new HashSet<>();
        checkPage(names, Map.of());
        checkPage(names, Map.of("fragileHealth_unbreakable", "true", "fragileGreed_unbreakable", "true",
                "fragileStrength_unbreakable", "true", "royalCharmState", "3", "grimmChildLevel", "5"));
        checkPage(names, Map.of("gotShadeCharm", "true"));
        checkPage(names, Map.of("gotCharm_36", "true", "gotCharm_40", "true"));
        if (names.size() != 48) throw new AssertionError("Unexpected charm set " + names);
        if (CharmInk.supports(null) || CharmInk.supports("") || CharmInk.supports("Focus")) {
            throw new AssertionError("Unrelated entries need their own artwork");
        }
        System.out.println("All " + names.size() + " charm names have illustrations");
    }

    private static void checkPage(Set<String> names, Map<String, String> data) {
        for (JournalEntry row : KnightJournal.charms(data)) {
            if (!CharmInk.supports(row.name())) throw new AssertionError("Missing art for " + row.name());
            names.add(row.name());
        }
    }
}
