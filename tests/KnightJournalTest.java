package dev.hkmap.companion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.hkmap.companion.JournalEntry.State;
import static dev.hkmap.companion.JournalEntry.State.*;

public final class KnightJournalTest {
    public static void main(String[] args) {
        partialSave();
        progress();
        status();
        abilities();
        inventory();
        charms();
        fields();
        System.out.println("Knight journal tests passed");
    }

    private static void partialSave() {
        for (List<JournalEntry> page : pages(Map.of())) {
            Set<String> names = new HashSet<>();
            for (JournalEntry row : page) {
                require(names.add(row.name()), "Duplicate " + row.name());
                require(!row.detail().isBlank() && !row.group().isBlank(), "Incomplete " + row.name());
                if (!row.name().equals("Focus")) {
                    require(row.state() == UNKNOWN && row.value().equals("Unknown"), "Missing " + row.name());
                }
            }
        }
        List<JournalEntry> rows = KnightJournal.progress(Map.of("grubsCollected", "47", "playTime", "NaN",
                "geo", "-1", "health", "0", "completionPercent", "0", "lurienDefeated", "true"));
        for (String name : List.of("Grubs rescued", "Rewards waiting", "Play time", "Geo",
                "Completion", "Seals broken", "Herrah")) {
            check(rows, name, UNKNOWN, "Unknown");
        }
        check(KnightJournal.abilities(Map.of("hasDash", "1")), "Mothwing Cloak", UNKNOWN, "Unknown");
        check(KnightJournal.inventory(Map.of("hasWhiteKey", "false")), "Elegant Key", UNKNOWN, "Unknown");
    }

    private static void progress() {
        List<JournalEntry> rows = KnightJournal.progress(Map.of("grubsCollected", "16", "grubRewards", "13",
                "completionPercentage", "54.0", "playTime", "7323.75", "permadeathMode", "1",
                "health", "0", "maxHealth", "7", "charmSlotsFilled", "9", "charmSlots", "8", "geo", "0"));
        check(rows, "Grubs rescued", INFO, "16 / 46");
        check(rows, "Rewards waiting", INFO, "3");
        check(rows, "Play time", INFO, "2h 2m");
        check(rows, "Completion", INFO, "54%");
        check(rows, "Mode", INFO, "Steel Soul");
        require(rows.stream().noneMatch(e -> e.group().equals("Knight")) && rows.stream().anyMatch(
                e -> e.group().equals("Hunter's Journal")), "Progress groups are separate from status");
        check(rows, "Notches", INFO, "9 / 8");
        check(rows, "Geo", INFO, "0");
        rows = KnightJournal.progress(Map.of("lurienDefeated", "false", "hegemolDefeated", "true",
                "monomonDefeated", "false", "grubsCollected", "1", "grubRewards", "2"));
        check(rows, "Herrah", YES, "Seal broken");
        check(rows, "Lurien", NO, "Sealed");
        check(rows, "Monomon", NO, "Sealed");
        check(rows, "Seals broken", INFO, "1 / 3");
        check(rows, "Rewards waiting", UNKNOWN, "Unknown");
        rows = KnightJournal.progress(Map.of("guardiansDefeated", "2"));
        check(rows, "Seals broken", INFO, "2 / 3");
        check(rows, "Herrah", UNKNOWN, "Unknown");
    }

    private static void status() {
        Map<String,String> save = Map.of("health","0","maxHealth","7","nailSmithUpgrades","2","nailDamage","13");
        KnightJournal.Status old = KnightJournal.status(save, null);
        require(!old.live() && old.vitals().health() == 0 && old.vitals().reserve() == -1, "Zero and missing");
        String frame = "HKMAP/4\t" + MapSession.PROGRAM_ID + "\t" + MapSession.BUILD_ID
                + "\tCrystal_Peak\tMines_18\t0.3\t0.5\t0\t0\tLive_123_1\t51\t1\t1\t-\t-\t-";
        MapSession.Frame next = MapSession.Frame.parse(frame + "\t7\t9\t7\t2\t44\t66\t13\t33");
        KnightJournal.Status active = KnightJournal.status(save, next.vitals());
        require(active.live() && active.vitals().equals(new KnightJournal.Vitals(7,9,7,2,44,66,13,33,-1)),
                "Active frame overrides the last save");
        require(active.nail().equals("Channelled Nail") && active.damage() == 13, "Saved Nail");
        require(MapSession.Frame.parse(frame.replace("HKMAP/4","HKMAP/3")).vitals() == null, "Old relay");
        for (String invalid : List.of("", "\t1", "\t-1\t7\t7\t0\t24\t99\t0\t0", "\t0\t7\t7\t0\t0\t0\t0\t0")) {
            try {
                MapSession.Frame.parse(frame + invalid);
                throw new AssertionError("Invalid readings");
            } catch (IllegalArgumentException expected) {}
        }
        var stash = Map.of("geo", "110", "fireballLevel", "2", "screamLevel", "1", "quakeLevel", "0");
        var now = MapSession.Frame.parse(frame.replace("HKMAP/4", "HKMAP/5") + "\t7\t7\t7\t0\t55\t66\t11\t33\t29");
        var status = KnightJournal.status(stash, now.vitals());
        require(status.geo() == 29 && status.liveGeo() &&
                status.spells().equals(List.of("Shade Soul","Howling Wraiths","")), "Live wallet and spells");
        require(KnightJournal.status(stash, next.vitals()).geo() == 110 &&
                !KnightJournal.status(stash, next.vitals()).liveGeo(), "Saved Geo on old relay");
        MapSession session = new MapSession();
        session.requestOpen();
        session.receive(next, 1);
        var key = next.nativeState().key();
        session.cache(new RegionMap(key, new byte[0], Map.of("Mines_18", RegionMap.Bounds.FULL),
                Map.of(), new RegionMap.Bounds(-1, -1, 1, 1)));
        require(session.visibleMap(1).frame().vitals().blue() == 2, "Initial Lifeblood");
        session.receive(MapSession.Frame.parse(frame + "\t7\t9\t7\t1\t55\t66\t11\t33"), 2);
        var updated = session.visibleMap(2).frame().vitals();
        require(updated.equals(new KnightJournal.Vitals(7, 9, 7, 1, 55, 66, 11, 33, -1)),
                "Stationary Knight still updates");
        session.disconnect();
        require(session.visibleMap(3).paused() && session.visibleMap(3).frame().vitals().equals(updated),
                "Pause holds the latest readings");
        session.receive(next, 4);
        require(!session.visibleMap(4).paused() && session.visibleMap(4).frame().vitals().equals(next.vitals()),
                "Resume restores live counters");
        session.receive(MapSession.Frame.parse(frame.replace("Live_123_1", "Live_124_2")
                .replace("HKMAP/4", "HKMAP/3")), 5);
        require(session.visibleMap(5) == null && session.latestFrame(5).vitals() == null,
                "New slot cannot inherit the last readings");
        Set<String> names = new HashSet<>();
        for (int i = 0; i <= 4; i++) {
            names.add(KnightJournal.status(Map.of("nailSmithUpgrades", Integer.toString(i)), null).nail());
        }
        require(names.size()==5 && KnightJournal.status(Map.of("nailSmithUpgrades","9"),null).tier()==-1,
                "Five distinct Nail tiers");
    }

    private static void abilities() {
        List<JournalEntry> rows = KnightJournal.abilities(Map.of(
                "hasSuperDash", "true", "canSuperDash", "false", "hasWalljump", "true",
                "hasDoubleJump", "false", "hasDashSlash", "true", "hasUpwardSlash", "false",
                "fireballLevel", "2", "quakeLevel", "1", "screamLevel", "0", "hasDreamGate", "true"));
        require(rows.size() == 19, "All ability rows");
        check(rows, "Focus", INFO, "Innate");
        check(rows, "Crystal Heart", YES, "Owned");
        check(rows, "Mantis Claw", YES, "Owned");
        check(rows, "Monarch Wings", NO, "Missing");
        check(rows, "Great Slash", YES, "Owned");
        check(rows, "Dash Slash", NO, "Missing");
        check(rows, "Vengeful Spirit", YES, "Upgraded");
        check(rows, "Shade Soul", YES, "Learned");
        check(rows, "Desolate Dive", YES, "Learned");
        check(rows, "Descending Dark", NO, "Missing");
        check(rows, "Howling Wraiths", NO, "Missing");
        check(rows, "Abyss Shriek", NO, "Missing");
        check(rows, "Dreamgate", YES, "Owned");
        for (String invalid : List.of("-1", "1.5", "3", "x", "999999999999")) {
            rows = KnightJournal.abilities(Map.of("fireballLevel", invalid));
            check(rows, "Vengeful Spirit", UNKNOWN, "Unknown");
            check(rows, "Shade Soul", UNKNOWN, "Unknown");
        }
    }

    private static void inventory() {
        List<JournalEntry> rows = KnightJournal.inventory(Map.of("hasSlykey", "false", "gaveSlykey", "true",
                "hasWhiteKey", "true", "usedWhiteKey", "true", "hasLoveKey", "true",
                "hasCityKey", "false", "openedCityGate", "false", "trinket2", "3", "soldTrinket2", "7"));
        check(rows, "Shopkeeper's Key", SEEN, "Used");
        check(rows, "Elegant Key", SEEN, "Used");
        check(rows, "Love Key", YES, "Held");
        check(rows, "City Crest", NO, "Missing");
        JournalEntry seal = check(rows, "Hallownest Seal", INFO, "3");
        require(seal.detail().contains("Sold 7"), "Sold and held relics are distinct");
        check(KnightJournal.inventory(Map.of("hasXunFlower", "true", "xunFlowerBroken", "true")),
                "Delicate Flower", SEEN, "Broken");
        check(KnightJournal.inventory(Map.of("xunFlowerGiven", "true")),
                "Delicate Flower", UNKNOWN, "Unknown");
        check(KnightJournal.inventory(Map.of("xunRewardGiven", "true")),
                "Delicate Flower", SEEN, "Delivered");
    }

    private static void charms() {
        List<JournalEntry> rows = KnightJournal.charms(Map.of("gotCharm_1", "false", "gotCharm_2", "true",
                "equippedCharm_2", "true", "charmCost_2", "1", "gotCharm_23", "true",
                "brokenCharm_23", "true", "gotCharm_24", "true", "fragileGreed_unbreakable", "true",
                "gotCharm_25", "false", "gaveFragileStrength", "true"));
        require(rows.size() == 40 && rows.get(0).name().equals("Wayward Compass"), "Equipped first");
        require(check(rows, "Wayward Compass", SEEN, "Equipped").detail().contains("1 notch."), "Cost");
        check(rows, "Gathering Swarm", NO, "Missing");
        check(rows, "Fragile Heart", SEEN, "Broken");
        check(rows, "Unbreakable Greed", YES, "Owned");
        check(rows, "Fragile Strength", SEEN, "With Divine");
        check(rows, "Grubsong", UNKNOWN, "Unknown");
        rows = KnightJournal.charms(Map.of("royalCharmState", "2", "gotCharm_36", "false", "charmCost_36", "5",
                "grimmChildLevel", "1", "gotCharm_40", "false"));
        require(!check(rows, "White Fragment", SEEN, "1 / 2").detail().contains("notch"), "Half cannot equip");
        check(rows, "Grimmchild", NO, "Missing");
        rows = KnightJournal.charms(Map.of("royalCharmState", "3", "gotCharm_36", "true",
                "grimmChildLevel", "5", "gotCharm_40", "true"));
        check(rows, "Kingsoul", YES, "Owned");
        check(rows, "Carefree Melody", YES, "Owned");
        rows = KnightJournal.charms(Map.of("gotShadeCharm", "true", "equippedCharm_36", "true",
                "charmCost_36", "0", "fragileHealth_unbreakable", "true", "gotCharm_23", "true"));
        require(check(rows, "Void Heart", SEEN, "Equipped").detail().contains("0 notches"), "Free charm");
        check(rows, "Unbreakable Heart", YES, "Owned");
    }

    private static void fields() {
        Set<String> keys = KnightJournal.fields();
        for (int id = 1; id <= 40; id++) {
            for (String prefix : List.of("gotCharm_", "equippedCharm_", "charmCost_")) {
                require(keys.contains(prefix + id), "Missing field " + prefix + id);
            }
        }
        require(!keys.contains("canSuperDash") && !keys.contains("equippedCharms"), "Only needed fields");
        for (String value : List.of("true", "false", "1", "4")) {
            Map<String, String> data = new HashMap<>() {
                @Override public String get(Object key) {
                    require(keys.contains(key), "Undeclared field " + key);
                    return value;
                }
            };
            pages(data);
            KnightJournal.status(data,null);
        }
    }

    private static List<List<JournalEntry>> pages(Map<String, String> data) {
        return List.of(KnightJournal.progress(data), KnightJournal.abilities(data),
                KnightJournal.inventory(data), KnightJournal.charms(data));
    }

    private static JournalEntry check(List<JournalEntry> rows, String name, State state, String value) {
        for (JournalEntry row : rows) {
            if (!row.name().equals(name)) continue;
            require(row.state() == state && row.value().equals(value), "Unexpected " + row);
            return row;
        }
        throw new AssertionError("Missing row " + name);
    }

    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}
