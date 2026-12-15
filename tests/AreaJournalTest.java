package dev.hkmap.companion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.hkmap.companion.JournalEntry.State;

public final class AreaJournalTest {
    // Independent pairs in GameMap order, as in tools/verify-atlas.py.
    private static final Map<String, String> ROOTS = Map.ofEntries(
            Map.entry("mapAbyss", "Ancient_Basin"),
            Map.entry("mapCity", "City_of_Tears"),
            Map.entry("mapCliffs", "Howling_Cliffs"),
            Map.entry("mapCrossroads", "Forgotten_Crossroads"),
            Map.entry("mapMines", "Crystal_Peak"),
            Map.entry("mapDeepnest", "Deepnest"),
            Map.entry("mapFogCanyon", "Fog_Canyon"),
            Map.entry("mapFungalWastes", "Fungal_Wastes"),
            Map.entry("mapGreenpath", "Greenpath"),
            Map.entry("mapOutskirts", "Kingdoms_Edge"),
            Map.entry("mapRoyalGardens", "Queens_Gardens"),
            Map.entry("mapRestingGrounds", "Resting_Grounds"),
            Map.entry("mapDirtmouth", "Dirtmouth"),
            Map.entry("mapWaterways", "Royal_Waterways"));

    public static void main(String[] args) {
        testHidden();
        testRoots();
        testCreatures();
        System.out.println("Area journal tests passed");
    }

    private static void testHidden() {
        List<JournalEntry> hidden = AreaJournal.areas(Map.of(), null);
        require(hidden.size() == 1 && hidden.get(0).state() == State.UNKNOWN
                && hidden.get(0).value().equals("14 areas"), "Only a count before discovery");
        Map<String, String> data = Map.of("mapMines", "false", "mapCity", "1",
                "mapWaterways", "TRUE", "killedCrystalFlyer", "true", "killedMegaBeamMiner", "true");
        require(hidden.equals(AreaJournal.areas(data, "Mines_18")), "No reveal from a room or defeat");
        require(row(AreaJournal.areas(data, "Crystal_Peak"), "Crystal Hunter").state() == State.YES,
                "The current area can show the saved defeat without a map");
    }

    private static void testRoots() {
        Map<String, String> all = new HashMap<>();
        ROOTS.keySet().forEach(key -> all.put(key, "true"));
        require(AreaJournal.fields().containsAll(ROOTS.keySet()), "Request every map flag");
        for (var root : ROOTS.entrySet()) {
            String id = root.getValue();
            List<JournalEntry> here = AreaJournal.areas(Map.of(), id);
            List<JournalEntry> mapped = AreaJournal.areas(Map.of(root.getKey(), "true"), "");
            String group = here.get(0).group();
            require(group.replace("'", "").replace(' ', '_').equals(id), id);
            require(here.get(0).state() == State.SEEN && here.get(0).name().equals("Area guide"), id);
            require(mapped.get(0).state() == State.YES && mapped.get(0).group().equals(group), id);
            require(here.size() >= 5 && here.subList(1, here.size()).equals(mapped.subList(1, mapped.size())),
                    "Current and mapped areas have the same wildlife " + id);
            require(row(here, "Uncharted").value().equals("13 areas"), id);
            List<JournalEntry> visible = AreaJournal.areas(all, id);
            require(visible.get(0).group().equals(group) && visible.get(0).value().equals("Here · mapped"),
                    "Current area first " + id);
            require(visible.stream().noneMatch(e -> e.state() == State.UNKNOWN), "All mapped");
            require(visible.size() == 14 + 49, "No missing or duplicated entries");
            String last = "";
            Set<String> groups = new HashSet<>();
            for (JournalEntry entry : visible) {
                if (!last.equals(entry.group())) {
                    last = entry.group();
                    require(groups.add(last) && entry.name().equals("Area guide"), "Contiguous groups");
                } else {
                    require(entry.state() == State.INFO, "A map cannot confirm a creature defeat");
                }
            }
            require(groups.size() == ROOTS.size(), id);
        }
        all.remove("mapCity");
        require(row(AreaJournal.areas(all, null), "Uncharted").value().equals("1 area"), "Singular");
    }

    private static void testCreatures() {
        Map<String, String> data = Map.of("killedCrystalCrawler", "true", "killedLaserBug", "false",
                "killedZombieMiner", "1", "killsCrystalFlyer", "0");
        List<JournalEntry> peak = AreaJournal.areas(data, "Crystal_Peak");
        require(row(peak, "Glimback").state() == State.YES, "CrystalCrawler means Glimback");
        require(row(peak, "Crystal Crawler").state() == State.INFO, "False stays informational");
        require(row(peak, "Husk Miner").state() == State.INFO, "Malformed stays informational");
        require(row(peak, "Crystal Hunter").state() == State.INFO, "Ignore remaining counts");
        require(row(AreaJournal.areas(Map.of("killedLaserBug", "true"), "Crystal_Peak"),
                "Crystal Crawler").state() == State.YES, "LaserBug means Crystal Crawler");
        require(row(AreaJournal.areas(Map.of("killedCrawler", "true"), "Dirtmouth"),
                "Crawlid").state() == State.INFO, "Automatic journal unlock");
        Map<String, String> all = new HashMap<>();
        ROOTS.keySet().forEach(key -> all.put(key, "true"));
        Set<String> names = new HashSet<>();
        for (String key : AreaJournal.fields()) {
            if (ROOTS.containsKey(key)) continue;
            require(key.startsWith("killed"), "Only map and defeat flags");
            all.put(key, "true");
            List<JournalEntry> defeated = AreaJournal.areas(all, null).stream()
                    .filter(e -> e.state() == State.YES && !e.name().equals("Area guide")).toList();
            require(defeated.size() == 1 && names.add(defeated.get(0).name()), key);
            all.remove(key);
        }
        require(names.size() == 48, "A separate flag for every tracked creature");
    }

    private static JournalEntry row(List<JournalEntry> rows, String name) {
        return rows.stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
