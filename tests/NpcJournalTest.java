package dev.hkmap.companion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.hkmap.companion.JournalEntry.State;

public final class NpcJournalTest {
    public static void main(String[] args) {
        testPrivacy();
        var data = Map.of("metElderbug","true","openedMapperShop","true");
        var hints = NpcJournal.npcs(data,true);
        require(hints.stream().filter(e -> e.value().equals("Hint")).count()==38, "Hints cover strangers");
        require(hints.stream().anyMatch(e -> e.name().equals("Iselda") && e.state()==State.INFO),
                "An anonymous shop stays unconfirmed");
        require(NpcJournal.npcs(data).stream().noneMatch(e -> e.name().equals("Iselda")), "Hints reset");
        testProgress();
        testNumbers();
        testCoverage();
        System.out.println("NPC journal tests passed");
    }

    private static void testPrivacy() {
        List<JournalEntry> hidden = NpcJournal.npcs(Map.of());
        require(hidden.size() == 39 && hidden.stream().distinct().count() == 1, "Identical placeholders");
        require(hidden.get(0).name().equals("???") && hidden.get(0).state() == State.UNKNOWN, "Hidden");
        require(hidden.equals(NpcJournal.npcs(Map.of(
                "visitedDirtmouth", "true", "mapGreenpath", "true", "jijiDoorUnlocked", "true",
                "openedTown", "true", "grubsCollected", "46", "hunterRoared", "true",
                "troupeInTown", "true", "metMiner", "1", "metStag", "TRUE", "metCloth", "false"))),
                "Visits, unlocks, proximity and malformed flags cannot identify anyone");
        List<JournalEntry> shops = NpcJournal.npcs(Map.of(
                "openedMapperShop", "true", "openedSlyShop", "true", "metDivine", "true"));
        require(shops.get(0).name().equals("Divine"), "Known first, even in the last group");
        for (JournalEntry shop : shops.subList(1, 3)) {
            require(shop.state() == State.INFO && shop.name().equals("???")
                    && !shop.detail().contains("Iselda") && !shop.detail().contains("Sly"), "Open only");
        }
        require(shops.subList(3, shops.size()).stream().allMatch(hidden.get(0)::equals), "Unknown last");
    }

    private static void testProgress() {
        expect(Map.of("metIselda", "true", "openedMapperShop", "true"), "Iselda", "Met", State.SEEN);
        expect(Map.of("metSlyShop", "true", "gaveSlykey", "true"), "Sly", "Key returned", State.YES);
        expect(Map.of("metMoth", "true"), "Seer", "Met", State.SEEN);
        expect(Map.of("metGiraffe", "true"), "Willoh", "Met", State.SEEN);
        expect(Map.of("metMiner", "true"), "Myla", "Met", State.SEEN);
        expect(Map.of("xunFlowerGiven", "true"), "Grey Mourner", "Accepted", State.YES);
        expect(Map.of("xunFlowerGiven", "true", "xunRewardGiven", "true"), "Grey Mourner", "Reward", State.YES);
        expect(Map.of("hasDashSlash", "true"), "Nailmaster Sheo", "Art learned", State.YES);
        expect(Map.of("hasUpwardSlash", "true"), "Nailmaster Oro", "Art learned", State.YES);
        expect(Map.of("hasCyclone", "true"), "Nailmaster Mato", "Art learned", State.YES);
    }

    private static void testNumbers() {
        expect(Map.of("mrMushroomState", "2"), "Mister Mushroom", "1/7 talks", State.YES);
        expect(Map.of("mrMushroomState", "8"), "Mister Mushroom", "7/7 talks", State.YES);
        expect(Map.of("grubRewards", "46"), "Grubfather", "46/46 rewards", State.YES);
        expect(Map.of("nailSmithUpgrades", "4"), "Nailsmith", "4/4 upgrades", State.YES);
        expect(Map.of("fireballLevel", "1"), "Snail Shaman", "Spell learned", State.YES);
        List<JournalEntry> hidden = NpcJournal.npcs(Map.of());
        for (String value : List.of("0", "-1", "+2", "2.0", "02", "true", "9999999999999")) {
            require(hidden.equals(NpcJournal.npcs(Map.of("grubRewards", value))), value);
        }
        require(hidden.equals(NpcJournal.npcs(Map.of("mrMushroomState", "1", "fireballLevel", "2",
                "grubRewards", "47", "nailSmithUpgrades", "5"))), "Invalid or insufficient evidence");
        require(hidden.equals(NpcJournal.npcs(Map.of("mrMushroomState", "9"))), "Unknown stage");
    }

    private static void testCoverage() {
        Map<String, String> all = new HashMap<>();
        for (String key : NpcJournal.fields()) {
            String value = switch (key) {
                case "mrMushroomState" -> "2";
                case "fireballLevel", "nailSmithUpgrades", "grubRewards" -> "1";
                default -> "true";
            };
            all.put(key, value);
            require(NpcJournal.npcs(Map.of(key, value)).stream()
                    .filter(e -> e.state() != State.UNKNOWN).count() == 1, key);
        }
        List<JournalEntry> rows = NpcJournal.npcs(all);
        require(!ResidentInk.supports("???") && rows.stream().allMatch(e -> ResidentInk.supports(e.name())),
                "Every known resident has an illustration");
        require(rows.size() == 39 && rows.stream().noneMatch(e -> e.name().equals("???"))
                && rows.stream().map(JournalEntry::name).distinct().count() == 39, "Complete catalog");
    }

    private static void expect(Map<String, String> data, String name, String value, State state) {
        List<JournalEntry> rows = NpcJournal.npcs(data);
        JournalEntry first = rows.get(0);
        require(first.name().equals(name) && first.value().equals(value) && first.state() == state, name);
        require(rows.get(1).state() == State.UNKNOWN, "Only one revealed for " + name);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
