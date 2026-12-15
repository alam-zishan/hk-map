package dev.hkmap.companion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.hkmap.companion.JournalEntry.State;

/** Synthetic playerData only. Run directly with Java 17. */
public final class BossJournalTest {
    public static void main(String[] args) {
        testPrivacy();
        testEncounters();
        testDreams();
        testVariants();
        testGodhome();
        testCoverage();
        System.out.println("Boss journal passed for 47 fights and " + BossJournal.fields().size() + " save fields");
    }

    private static void testPrivacy() {
        hidden(Map.of());
        Map<String, String> data = new HashMap<>();
        for (String field : BossJournal.fields()) data.put(field, "false");
        hidden(data);
        for (String field : List.of("visitedGreenpath", "enteredMantisLordArea", "watcherChandelier",
                "openedBlackEggDoor", "openedLoveDoor", "dungDefenderEncounterReady", "encounteredHornet",
                "metGrimm", "destroyedNightmareLantern", "gotGrimmNotch", "zoteDead", "zoteRescuedDeepnest",
                "metNailmasterSheo", "encounteredMimicSpider", "GALIEN_encountered", "xeroPinned",
                "colosseumSilverOpened", "colosseumBronzeCompleted", "killedHornet", "killedMegaBeamMiner",
                "godseekerUnlocked", "statueStateVengefly.isUnlocked", "bossDoorStateTier5.unlocked",
                "newDataInfectedKnight")) {
            data.put(field, "true");
        }
        data.put("scenesVisited", "[Crossroads_10, Mines_18, Dream_Final_Boss]");
        data.put("shadeScene", "Ruins1_24");
        data.put("killsOblobble", "1");
        data.put("killsMegaBeamMiner", "0");
        data.put("killsFinalBoss", "0");
        data.put("dreamOrbs", "1200");
        data.put("xeroDefeated", "0");
        data.put("mageLordDefeated", "1");
        data.put("foughtGrimm", "TRUE");
        hidden(data);
        data.put("foughtGrimm", "true");
        only(data, "Troupe Master Grimm", State.SEEN);
        hidden(Map.of()); // Loading another profile must revoke every reveal.
    }

    private static void testEncounters() {
        Map<String, String> starts = Map.of(
                "mageLordEncountered", "Soul Master", "mageLordEncountered_2", "Soul Master",
                "encounteredMegaJelly", "Uumuu", "unchainedHollowKnight", "The Hollow Knight",
                "falseKnightWallBroken", "False Knight", "foughtGrimm", "Troupe Master Grimm",
                "infectedKnightEncountered", "Broken Vessel", "flukeMotherEncountered", "Flukemarm",
                "megaMossChargerEncountered", "Massive Moss Charger", "killedOblobble", "Oblobbles");
        starts.forEach((field, name) -> {
            JournalEntry row = only(Map.of(field, "true"), name, State.SEEN);
            check(row.group().equals("Encounters") && row.value().equals("Fought"), field);
        });
        only(Map.of("killedOblobble", "true", "colosseumSilverCompleted", "true"), "Oblobbles", State.YES);
        JournalEntry row = only(Map.of("mageLordEncountered", "true", "mageLordDefeated", "true",
                "killedMageLord", "true", "playTime", "321"), "Soul Master", State.YES);
        check(row.value().equals("Defeated") && row.detail().contains("Soul Sanctum"), "single victory");
        check(!row.detail().contains("321") && !row.detail().contains("attempt"), "unknown history");
        List<JournalEntry> rows = BossJournal.bosses(Map.of("foughtGrimm", "true", "killedZote", "true"));
        check(rows.get(0).state() == State.YES && rows.get(1).state() == State.SEEN, "group order");
    }

    private static void testDreams() {
        for (String value : List.of("0", "-1", "true", "1.0", "99999999999", "3", "")) {
            hidden(Map.of("xeroDefeated", value));
        }
        for (String value : List.of("1", "2")) {
            JournalEntry row = only(Map.of("aladarSlugDefeated", value), "Gorb", State.YES);
            check(row.value().equals("Defeated"), "warrior state must not become a count");
        }
        only(Map.of("mumCaterpillarDefeated", "1"), "Marmu", State.YES);
        only(Map.of("killedGhostHu", "true"), "Elder Hu", State.YES);
        only(Map.of("mageLordOrbsCollected", "true"), "Soul Tyrant", State.YES);
        only(Map.of("infectedKnightDreamDefeated", "true"), "Lost Kin", State.YES);
        only(Map.of("falseKnightDreamDefeated", "true"), "Failed Champion", State.YES);
        for (String value : List.of("0", "-1", "true", "2.0", "11", "5000000000", "")) {
            hidden(Map.of("greyPrinceDefeats", value));
        }
        hidden(Map.of("whiteDefenderDefeats", "6"));
        JournalEntry one = only(Map.of("greyPrinceDefeats", "1"), "Grey Prince Zote", State.YES);
        check(one.value().equals("1 dream win"), "singular count");
        JournalEntry ten = only(Map.of("greyPrinceDefeats", "10", "killedGreyPrince", "true",
                "greyPrinceDefeated", "true"), "Grey Prince Zote", State.YES);
        check(ten.value().equals("10 dream wins"), "duplicate flags count once");
        JournalEntry five = only(Map.of("whiteDefenderDefeats", "5"), "White Defender", State.YES);
        check(five.value().equals("5 dream wins"), "saved count");
        JournalEntry unknown = only(Map.of("whiteDefenderDefeated", "true", "whiteDefenderDefeats", "0"),
                "White Defender", State.YES);
        check(unknown.value().equals("Defeated"), "a flag alone supplies no count");
    }

    private static void testVariants() {
        only(Map.of("hornet1Defeated", "true"), "Hornet Protector", State.YES);
        only(Map.of("hornetOutskirtsDefeated", "true"), "Hornet Sentinel", State.YES);
        only(Map.of("defeatedMegaBeamMiner", "true"), "Crystal Guardian", State.YES);
        only(Map.of("defeatedMegaBeamMiner2", "true"), "Enraged Guardian", State.YES);
        only(Map.of("killedGrimm", "true"), "Troupe Master Grimm", State.YES);
        only(Map.of("defeatedNightmareGrimm", "true"), "Nightmare King Grimm", State.YES);
        only(Map.of("killedHollowKnight", "true"), "The Hollow Knight", State.YES);
        only(Map.of("killedFinalBoss", "true"), "The Radiance", State.YES);
        only(Map.of("killedBlackKnight", "true"), "Watcher Knights", State.YES);
        only(Map.of("killedZote", "true"), "Zote the Mighty", State.YES);
    }

    private static void testGodhome() {
        hidden(Map.of("bossRushMode", "true", "killedGrimm", "true", "greyPrinceDefeats", "4",
                "statueStateNightmareGrimm.isUnlocked", "true", "foughtGrimm", "true"));
        only(Map.of("statueStateHollowKnight.completedTier1", "true"), "Pure Vessel", State.YES);
        only(Map.of("statueStateRadiance.completedTier1", "true"), "Absolute Radiance", State.YES);
        only(Map.of("statueStateMantisLordsExtra.completedTier3", "true"), "Sisters of Battle", State.YES);
        JournalEntry hall = only(Map.of("statueStateNoskHornet.completedTier1", "true",
                "statueStateNoskHornet.completedTier3", "true", "bossRushMode", "true"), "Winged Nosk", State.YES);
        check(hall.detail().contains("Attuned, Radiant") && !hall.detail().contains("Ascended"), "independent tiers");
        only(Map.of("bossDoorStateTier3.completed", "true"), "Great Nailsage Sly", State.YES);
        Set<String> names = new HashSet<>();
        for (JournalEntry row : BossJournal.bosses(Map.of("bossDoorStateTier5.completed", "true"))) {
            if (row.state() == State.YES) names.add(row.name());
        }
        check(names.equals(Set.of("Sisters of Battle", "Winged Nosk", "Absolute Radiance")), "final pantheon");
    }

    private static void testCoverage() {
        Map<String, String> data = new HashMap<>();
        for (String field : BossJournal.fields()) {
            check(!field.contains("isUnlocked") && !field.startsWith("kills"), "unsafe field " + field);
            data.put(field, "true");
        }
        data.put("bossRushMode", "false");
        Set<String> names = new HashSet<>();
        for (JournalEntry row : BossJournal.bosses(data)) {
            check(row.state() == State.YES && names.add(row.name()), "missing or duplicate boss " + row.name());
            check(row.detail().length() > 40 && row.group().equals("Victories"), row.name());
        }
        check(names.size() == 47, "complete roster");
        Map<String, String> legacy = new HashMap<>(data);
        legacy.keySet().removeIf(key -> key.contains("."));
        for (String key : List.of("bossRushMode", "killedNailBros", "killedPaintmaster",
                "killedNailsage", "killedHollowKnightPrime")) legacy.remove(key);
        int victories = 0;
        for (JournalEntry row : BossJournal.bosses(legacy)) if (row.state() == State.YES) victories++;
        check(victories == 40, "pre-Godmaster roster");
        List<JournalEntry> available = BossJournal.switchBosses(legacy, false);
        check(available.size() == 40 && available.stream().allMatch(row -> row.state() == State.YES),
                "The supported Switch version has 40 fights");
        check(BossJournal.switchBosses(Map.of(), false).size() == 40, "Availability does not depend on progress");
        List<JournalEntry> clues = BossJournal.switchBosses(Map.of(), true);
        check(clues.size() == 40 && clues.stream().map(JournalEntry::name).distinct().count() == 40
                && clues.stream().allMatch(e -> e.state() == State.UNKNOWN && e.value().equals("Hint")
                && e.detail().length() > 25), "Each clue names one fight without confirming it");
        Map<String,String> progress = Map.of("killedInfectedKnight","true","foughtGrimm","true");
        List<JournalEntry> annotated = BossJournal.switchBosses(progress, true);
        List<JournalEntry> normal = BossJournal.switchBosses(progress, false);
        check(annotated.subList(38,40).equals(normal.subList(0,2)), "Info mode preserves fights and wins");
        for (JournalEntry hidden : normal.subList(2,40)) checkHidden(hidden);

        data.keySet().removeIf(key -> !key.endsWith(".completedTier2"));
        check(data.size() == 44, "statue count");
        names.clear();
        for (JournalEntry row : BossJournal.bosses(data)) if (row.state() == State.YES) names.add(row.name());
        check(names.size() == 44 && !names.contains("The Radiance") && !names.contains("The Hollow Knight")
                && !names.contains("Zote the Mighty"), "statues must target distinct variants");
    }

    private static void hidden(Map<String, String> data) {
        List<JournalEntry> rows = BossJournal.bosses(data);
        check(rows.size() == 47, "hidden roster");
        for (JournalEntry row : rows) checkHidden(row);
    }

    private static JournalEntry only(Map<String, String> data, String name, State state) {
        List<JournalEntry> rows = BossJournal.bosses(data);
        check(rows.size() == 47, name);
        JournalEntry first = rows.get(0);
        check(first.name().equals(name) && first.state() == state, "expected " + name + " but got " + first);
        for (int i = 1; i < rows.size(); i++) checkHidden(rows.get(i));
        return first;
    }

    private static void checkHidden(JournalEntry row) {
        check(row.state() == State.UNKNOWN && row.name().equals("???") && row.group().equals("Unrevealed")
                && row.value().equals("Unknown")
                && row.detail().equals("A recorded fight or victory will reveal this entry."), "leaked row " + row);
    }

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }
}
