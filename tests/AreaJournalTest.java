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

    private static List<JournalEntry> creatures(Map<String,String> data, String id) {
        return AreaJournal.guides(data,id,Set.of()).stream().flatMap(g -> g.wildlife().stream()).toList();
    }

    private static void testHidden() {
        require(AreaJournal.guides(Map.of(),null,Set.of()).isEmpty(),"No guide before discovery");
        var data = Map.of("mapMines", "false", "mapCity", "1", "mapWaterways", "TRUE",
                "killedCrystalFlyer", "true", "defeatedMegaBeamMiner","true");
        require(AreaJournal.guides(data,"Mines_18",Set.of()).isEmpty(),"No reveal from a room or defeat");
        var live = AreaJournal.guides(data,"Greenpath",Set.of("Crystal_Peak"));
        require(live.size()==2 && live.get(0).here() && !live.get(0).mapped(), "Current area first");
        require(live.get(0).bosses().isEmpty(), "No unrelated or hidden boss names");
        var peak = live.get(1);
        require(peak.id().equals("Crystal_Peak") && !peak.here() && peak.mapped(), "World selection");
        require(peak.bosses().size()==1 && row(peak.bosses(),"Crystal Guardian").state()==State.YES,
                "Boss evidence in the correct area");
        require(row(peak.wildlife(), "Crystal Hunter").state()==State.YES,"Defeat anywhere");
    }

    private static void testRoots() {
        Map<String,String> all = new HashMap<>();
        ROOTS.keySet().forEach(key -> all.put(key,"true"));
        require(AreaJournal.fields().containsAll(ROOTS.keySet()), "Request every map flag");
        for (var root : ROOTS.entrySet()) {
            String id = root.getValue();
            var local = AreaJournal.guides(Map.of(),id,Set.of());
            var mapped = AreaJournal.guides(Map.of(root.getKey(),"true"),null,Set.of());
            require(local.size()==1 && mapped.size()==1 && mapped.get(0).id().equals(id),id);
            var first = local.get(0);
            require(first.name().replace("'","").replace(' ','_').equals(id),id);
            require(!first.mapped() && first.here() && mapped.get(0).mapped(),id);
            require(first.wildlife().size()>=3 && first.wildlife().equals(mapped.get(0).wildlife()),id);
            var visible = AreaJournal.guides(all,id,Set.of());
            require(visible.size()==14 && visible.get(0).here() && visible.get(0).id().equals(id),id);
            require(visible.stream().map(AreaJournal.Guide::name).distinct().count()==14,id);
            require(visible.stream().allMatch(g->g.mapped() && g.bosses().isEmpty()),id);
            var animals = creatures(all,id);
            require(animals.size()==49 && animals.stream().allMatch(e -> e.state()==State.INFO),
                    "Map possession cannot confirm a creature defeat");
        }
    }

    private static void testCreatures() {
        Map<String, String> data = Map.of("killedCrystalCrawler", "true", "killedLaserBug", "false",
                "killedZombieMiner", "1", "killsCrystalFlyer", "0");
        List<JournalEntry> peak = creatures(data, "Crystal_Peak");
        require(row(peak, "Glimback").state() == State.YES, "CrystalCrawler means Glimback");
        require(row(peak, "Crystal Crawler").state() == State.INFO, "False stays informational");
        require(row(peak, "Husk Miner").state() == State.INFO, "Malformed stays informational");
        require(row(peak, "Crystal Hunter").state() == State.INFO, "Ignore remaining counts");
        require(row(creatures(Map.of("killedLaserBug", "true"), "Crystal_Peak"),
                "Crystal Crawler").state() == State.YES, "LaserBug means Crystal Crawler");
        require(row(creatures(Map.of("killedCrawler", "true"), "Dirtmouth"),
                "Crawlid").state() == State.INFO, "Automatic journal unlock");
        Map<String, String> all = new HashMap<>();
        ROOTS.keySet().forEach(key -> all.put(key, "true"));
        Set<String> names = new HashSet<>();
        for (String key : AreaJournal.fields()) {
            if (ROOTS.containsKey(key)) continue;
            require(key.startsWith("killed"), "Only map and defeat flags");
            all.put(key, "true");
            List<JournalEntry> defeated = creatures(all, null).stream()
                    .filter(e -> e.state() == State.YES).toList();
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
