package dev.hkmap.companion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.hkmap.companion.JournalEntry.State;

/** A fresh view of one save. Never retain a reveal when changing profiles. */
final class BossJournal {
    private static final JournalEntry HIDDEN = new JournalEntry("???", "Unknown",
            "A recorded fight or victory will reveal this entry.", "Unrevealed", State.UNKNOWN);
    private static final List<String> TIERS = List.of("Attuned", "Ascended", "Radiant");

    private enum Kind { WIN, FIGHT, WARRIOR, DREAM_WINS, HALL, PANTHEON }
    private record Evidence(String field, Kind kind, int number) {}
    private record Boss(String name, String note, List<Evidence> evidence) {}

    private static Evidence win(String field) {
        return new Evidence(field, Kind.WIN, 0);
    }

    private static Evidence fight(String field) {
        return new Evidence(field, Kind.FIGHT, 0);
    }

    private static Evidence warrior(String field) {
        return new Evidence(field, Kind.WARRIOR, 0);
    }

    private static Evidence dreamWins(String field, int max) {
        return new Evidence(field, Kind.DREAM_WINS, max);
    }

    private static Evidence pantheon(int tier) {
        return new Evidence("bossDoorStateTier" + tier + ".completed", Kind.PANTHEON, tier);
    }

    private static Boss boss(String name, String statue, String note, Evidence... flags) {
        List<Evidence> evidence = new ArrayList<>(List.of(flags));
        if (statue != null) {
            for (int tier = 1; tier <= TIERS.size(); tier++) {
                String field = "statueState" + statue + ".completedTier" + tier;
                evidence.add(new Evidence(field, Kind.HALL, tier));
            }
        }
        return new Boss(name, note, evidence);
    }

    // The statue ID identifies the fight. Several IDs refer to a stronger variant.
    private static final List<Boss> ROSTER = List.of(
        boss("Absolute Radiance", "Radiance",
                "At the summit of Godhome, shafts of light follow the climb from one platform to the next.",
                pantheon(5)),
        boss("Broken Vessel", "BrokenVessel",
                "In the Ancient Basin, a swarm of orange motes lifts a discarded shell to its feet.",
                win("killedInfectedKnight"), fight("infectedKnightEncountered")),
        boss("Brooding Mawlek", "BroodingMawlek",
                "A lone survivor calls from a pit in the Forgotten Crossroads. Its spray can cover half the floor.",
                win("killedMawlek"), win("mawlekDefeated")),
        boss("Brothers Oro & Mato", "Nailmasters",
                "At the end of Godhome’s first Pantheon, two brothers set an old rivalry aside to test a challenger.",
                win("killedNailBros"), pantheon(1)),
        boss("The Collector", "Collector",
                "Laughter rings through the Tower of Love in the City of Tears. Every falling jar brings another captive into the fight.",
                win("collectorDefeated"), win("killedJarCollector")),
        boss("Crystal Guardian", "CrystalGuardian1",
                "A sleeping figure claims a bench in Crystal Peak. When it wakes, light spills from the ceiling.",
                win("defeatedMegaBeamMiner")),
        boss("Dung Defender", "DungDefender",
                "A booming laugh carries through the Royal Waterways. A moving ridge of earth marks the defender’s path.",
                win("defeatedDungDefender"), win("killedDungDefender")),
        boss("Elder Hu", "ElderHu",
                "Rings gather above a memorial in the Fungal Wastes. The gaps between them shift with each volley.",
                win("killedGhostHu"), warrior("elderHuDefeated")),
        boss("Enraged Guardian", "CrystalGuardian2",
                "Above the bench in Crystal Peak, a familiar guardian burns brighter and gives less warning.",
                win("defeatedMegaBeamMiner2")),
        boss("Failed Champion", "FailedChampion",
                "Above the arena in the Forgotten Crossroads, a fallen dreamer remembers being strong enough to shake the roof.",
                win("falseKnightDreamDefeated"), win("falseKnightOrbsCollected")),
        boss("False Knight", "FalseKnight",
                "Heavy armour rattles in the Forgotten Crossroads. A small face appears each time the shell topples.",
                win("falseKnightDefeated"), win("killedFalseKnight"), fight("falseKnightWallBroken")),
        boss("Flukemarm", "Flukemarm",
                "Deep in the Royal Waterways, this mother hangs motionless while her brood fills the air.",
                win("flukeMotherDefeated"), win("killedFlukeMother"), fight("flukeMotherEncountered")),
        boss("Galien", "Galien",
                "A restless warrior waits below Deepnest’s Failed Tramway. His spinning blade keeps moving even as he drifts away.",
                win("killedGhostGalien"), warrior("galienDefeated")),
        boss("God Tamer", "GodTamer",
                "The Trial of the Fool ends with a rider and her beast in the Colosseum. When the beast falls, the rider yields.",
                win("killedLobsterLancer"), win("colosseumGoldCompleted")),
        boss("Gorb", "Gorb",
                "A voice floats above the Howling Cliffs. Rings of light spread from it in widening circles.",
                win("killedGhostAladar"), warrior("aladarSlugDefeated")),
        boss("Great Nailsage Sly", "Sly",
                "Godhome’s third Pantheon ends with a tiny master whose spinning arc spans much of the arena.",
                win("killedNailsage"), pantheon(3)),
        boss("Grey Prince Zote", "GreyPrince",
                "A statue in Bretta’s basement in Dirtmouth holds an extravagant dream. Even a stumble can shake the floor.",
                win("greyPrinceDefeated"), win("killedGreyPrince"), win("greyPrinceOrbsCollected"),
                dreamWins("greyPrinceDefeats", 10)),
        boss("Gruz Mother", "GruzMother",
                "In the Forgotten Crossroads, a dozing mother blocks a village gate. Her brood stirs after she falls.",
                win("killedBigFly"), win("giantFlyDefeated")),
        boss("Hive Knight", "HiveKnight",
                "At the heart of the Hive, a loyal guard calls a swarm to defend a silent queen.",
                win("killedHiveKnight")),
        boss("The Hollow Knight", null,
                "Four broken chains start a duel in the Temple of the Black Egg. Each roar signals a change of pace.",
                win("killedHollowKnight"), fight("unchainedHollowKnight")),
        boss("Hornet Protector", "Hornet1",
                "In a Greenpath clearing, a red cloak cuts through the mist. A thread draws her needle back along the same path.",
                win("hornet1Defeated")),
        boss("Hornet Sentinel", "Hornet2",
                "In the ash of Kingdom’s Edge, the sentinel strings barbs in the air, closing off open paths.",
                win("hornetOutskirtsDefeated")),
        boss("Lost Kin", "LostKin",
                "In a dream beneath the Ancient Basin, a broken shell springs back to life. Orange shapes gather as the duel goes on.",
                win("infectedKnightDreamDefeated"), win("infectedKnightOrbsCollected")),
        boss("Mantis Lords", "MantisLords",
                "In Mantis Village beneath the Fungal Wastes, three sisters keep watch. One tests a challenger before the other two join forces.",
                win("defeatedMantisLords"), win("killedMantisLord")),
        boss("Markoth", "Markoth",
                "A lone moth lingers at Kingdom’s Edge. His orbiting shield swings farther out as it gathers speed.",
                win("killedGhostMarkoth"), warrior("markothDefeated")),
        boss("Marmu", "Marmu",
                "Near the Stag Station in Queen’s Gardens, a playful guardian curls into a ball and rebounds across the clearing.",
                win("killedGhostMarmu"), warrior("mumCaterpillarDefeated")),
        boss("Massive Moss Charger", "MegaMossCharger",
                "A moving hill breaks the stillness of Greenpath. A crowd of small creatures hides beneath the moss.",
                win("megaMossChargerDefeated"), win("killedMegaMossCharger"), fight("megaMossChargerEncountered")),
        boss("Nightmare King Grimm", "NightmareGrimm",
                "A crimson heart beats inside a dream in Dirtmouth’s great tent. Pillars of flame rise in time with the dance.",
                win("defeatedNightmareGrimm"), win("killedNightmareGrimm")),
        boss("No Eyes", "NoEyes",
                "A lullaby fills Greenpath’s Stone Sanctuary. Pale shapes drift between the ledges as the singer fades from view.",
                win("killedGhostNoEyes"), warrior("noEyesDefeated")),
        boss("Nosk", "Nosk",
                "Beyond Deepnest’s hot spring, a familiar silhouette leads travellers into a nest of stolen faces.",
                win("killedMimicSpider")),
        boss("Oblobbles", "Oblobbles",
                "A pair circles above the Colosseum in the Trial of the Conqueror. The survivor flies into a frenzy.",
                win("colosseumSilverCompleted"), fight("killedOblobble")),
        boss("Paintmaster Sheo", "Paintmaster",
                "At the end of Godhome’s second Pantheon, the colour on the master’s brush signals his next stroke.",
                win("killedPaintmaster"), pantheon(2)),
        boss("Pure Vessel", "HollowKnight",
                "The fourth Pantheon in Godhome ends in silence. Pale pillars rise in rows across the floor.",
                win("killedHollowKnightPrime"), pantheon(4)),
        boss("The Radiance", null,
                "In a dream within the Temple of the Black Egg, the sun opens its wings and fills the sky with light.",
                win("killedFinalBoss")),
        boss("Sisters of Battle", "MantisLordsExtra",
                "In Godhome’s final Pantheon, all three sisters take the floor together. Their movements form a single rhythm.",
                pantheon(5)),
        boss("Soul Master", "SoulMaster",
                "High in the Soul Sanctum in the City of Tears, a scholar vanishes and reappears to the sound of shattering glass.",
                win("mageLordDefeated"), win("killedMageLord"), fight("mageLordEncountered"), fight("mageLordEncountered_2")),
        boss("Soul Tyrant", "SoulTyrant",
                "A dream haunts the Soul Sanctum. The scholar moves in a blur, trailing a wheel of pale lights.",
                win("mageLordDreamDefeated"), win("mageLordOrbsCollected")),
        boss("Soul Warrior", "MageKnight",
                "These sentries guard the Soul Sanctum in the City of Tears. A flash overhead heralds a sudden descent.",
                win("killedMageKnight")),
        boss("Traitor Lord", "TraitorLord",
                "In Queen’s Gardens, a hulking exile stands between the thorns and a sheltered grove. His steps shake the ground.",
                win("killedTraitorLord")),
        boss("Troupe Master Grimm", "Grimm",
                "The ringmaster opens his performance in Dirtmouth with a bow. The floor of his tent becomes a sea of scarlet.",
                win("killedGrimm"), fight("foughtGrimm")),
        boss("Uumuu", "Uumuu",
                "Electric light dances across the water in the Teacher’s Archives in Fog Canyon. Its source floats inside a protective membrane.",
                win("defeatedMegaJelly"), win("killedMegaJellyfish"), fight("encounteredMegaJelly")),
        boss("Vengefly King", "Vengefly",
                "In Greenpath and the Colosseum of Fools, a piercing cry summons smaller fliers to the king’s side.",
                win("killedBigBuzzer"), win("giantBuzzerDefeated")),
        boss("Watcher Knights", "WatcherKnights",
                "In the Watcher’s Spire in the City of Tears, a swarm of flies awakens one empty shell after another.",
                win("killedBlackKnight")),
        boss("White Defender", "WhiteDefender",
                "In a chamber beneath the Royal Waterways, an old knight dreams of a palace and the friends he once knew.",
                win("whiteDefenderDefeated"), win("killedWhiteDefender"), win("whiteDefenderOrbsCollected"),
                dreamWins("whiteDefenderDefeats", 5)),
        boss("Winged Nosk", "NoskHornet",
                "In Godhome’s final Pantheon, a familiar silhouette takes flight. Drops of infection linger where they land.",
                pantheon(5)),
        boss("Xero", "Xero",
                "Above a tomb in the Resting Grounds, a warrior calls his floating blades back after each pass.",
                win("killedGhostXero"), warrior("xeroDefeated")),
        boss("Zote the Mighty", null,
                "In the Colosseum’s Trial of the Warrior, the loudest challenger trips over his own feet.",
                win("zoteDefeated"), win("killedZote"))
    );

    private static final Set<String> FIELDS = collectFields();

    static Set<String> fields() {
        return FIELDS;
    }

    private static Set<String> collectFields() {
        Set<String> keys = new LinkedHashSet<>();
        keys.add("bossRushMode");
        for (Boss boss : ROSTER) {
            for (Evidence signal : boss.evidence) keys.add(signal.field);
        }
        return Collections.unmodifiableSet(keys);
    }

    static List<JournalEntry> bosses(Map<String, String> data) {
        return bosses(data, true, false);
    }

    // The supported Switch build predates Godmaster. Its progress total must be attainable.
    static List<JournalEntry> switchBosses(Map<String, String> data, boolean hints) {
        return bosses(data, false, hints);
    }

    private static List<JournalEntry> bosses(Map<String, String> data, boolean includeGodmaster, boolean hints) {
        boolean godseeker = includeGodmaster && "true".equals(data.get("bossRushMode"));
        List<JournalEntry> entries = new ArrayList<>(ROSTER.size());
        for (Boss boss : ROSTER) {
            // Only the seven Godhome-exclusive fights have Pantheon completion evidence.
            if (!includeGodmaster && boss.evidence.stream().anyMatch(e -> e.kind == Kind.PANTHEON)) continue;
            JournalEntry row = entry(boss, data, godseeker);
            if (hints && row.state() == State.UNKNOWN) {
                row = new JournalEntry(boss.name, "Hint", hint(boss.name), "Unconfirmed", State.UNKNOWN);
            }
            entries.add(row);
        }
        // Keep the new clues in view when switching modes, without changing a single result.
        entries.sort(java.util.Comparator.comparingInt(row ->
                hints && row.state() == State.UNKNOWN ? -1 : row.state().ordinal()));
        return entries;
    }

    private static int savedWins(String value, int max) {
        try {
            int count = Integer.parseInt(value);
            return count > 0 && count <= max && value.equals(Integer.toString(count)) ? count : 0;
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }

    private static JournalEntry entry(Boss boss, Map<String, String> data, boolean godseeker) {
        boolean victory = false, fought = false;
        int wins = 0;
        String hall = "";
        for (Evidence signal : boss.evidence) {
            // Godseeker mode grants access up front. Trust only completed Godhome fights.
            if (godseeker && signal.kind != Kind.HALL && signal.kind != Kind.PANTHEON) continue;
            String value = data.get(signal.field);
            if (value == null) continue;
            switch (signal.kind) {
                case WIN, PANTHEON -> victory |= "true".equals(value);
                case FIGHT -> fought |= "true".equals(value);
                // 1 = defeated, 2 = Essence collected. This is a state, never a win count.
                case WARRIOR -> victory |= "1".equals(value) || "2".equals(value);
                case DREAM_WINS -> wins = savedWins(value, signal.number);
                case HALL -> {
                    if ("true".equals(value)) {
                        hall += (hall.isEmpty() ? "" : ", ") + TIERS.get(signal.number - 1);
                    }
                }
            }
        }
        if (!victory && wins == 0 && hall.isEmpty()) {
            if (!fought) return HIDDEN;
            return new JournalEntry(boss.name, "Fought", boss.note + " No victory recorded.", "Encounters", State.SEEN);
        }
        String result = wins == 0 ? "Defeated" : wins + (wins == 1 ? " dream win" : " dream wins");
        String detail = boss.note;
        if (!hall.isEmpty()) detail += " Hall of Gods clears include " + hall + ".";
        return new JournalEntry(boss.name, result, detail, "Victories", State.YES);
    }

    private static String hint(String name) {
        return switch (name) {
            case "Broken Vessel" -> "In the Ancient Basin, something stirs inside an empty shell.";
            case "Brooding Mawlek" -> "A lonely call rises from a pit in the Crossroads.";
            case "The Collector" -> "Behind a locked tower door in the City, the jars are laughing.";
            case "Crystal Guardian" -> "One bench in Crystal Peak is already taken.";
            case "Dung Defender" -> "Laughter travels further than light in the Royal Waterways.";
            case "Elder Hu" -> "A memorial in the Fungal Wastes still rings with old regrets.";
            case "Enraged Guardian" -> "Above a stolen seat in the Peak, the light burns twice as hot.";
            case "Failed Champion" -> "Above an old Crossroads arena, armour weighs less in dreams.";
            case "False Knight" -> "At the Crossroads, a great suit of armour hides a small secret.";
            case "Flukemarm" -> "Something beneath the Waterways feeds an entire brood.";
            case "Galien" -> "A great warrior lies near a failed railway in Deepnest.";
            case "God Tamer" -> "The Colosseum saves a rider and a beast for its last trial.";
            case "Gorb" -> "The wind over the Howling Cliffs carries a single thought.";
            case "Grey Prince Zote" -> "In a Dirtmouth cellar, devotion makes a hero taller.";
            case "Gruz Mother" -> "A sleeping mother blocks a road at the foot of the Crossroads.";
            case "Hive Knight" -> "Deep in the Hive, a silent throne still has a guard.";
            case "The Hollow Knight" -> "Three seals. A black egg. A mindless wreck still bound in chains.";
            case "Hornet Protector" -> "Follow a flash of scarlet through the leaves of Greenpath.";
            case "Hornet Sentinel" -> "At Kingdom’s Edge, a familiar thread cuts through falling ash.";
            case "Lost Kin" -> "An abandoned shell in the Basin still has a dream to share.";
            case "Mantis Lords" -> "In the village below the mushrooms, bow before three thrones.";
            case "Markoth" -> "A lone warrior meditates beyond the shadows at Kingdom’s Edge.";
            case "Marmu" -> "In the Queen’s Gardens, a little guardian still waits for a lesson.";
            case "Massive Moss Charger" -> "In Greenpath, watch for a hill that moves.";
            case "Nightmare King Grimm" -> "In the troupe’s tent, a sleeping heart sets a faster rhythm.";
            case "No Eyes" -> "The darkest sanctuary in Greenpath echoes with a lullaby.";
            case "Nosk" -> "Beyond a warm pool in Deepnest, a familiar face leads the way.";
            case "Oblobbles" -> "Two heavy wingspans darken the end of the second trial.";
            case "The Radiance" -> "Behind the last dream, a forgotten sun still simmers.";
            case "Soul Master" -> "High above the rainy City, a scholar refuses to let go.";
            case "Soul Tyrant" -> "Even in sleep, the master of the Sanctum will not rest.";
            case "Soul Warrior" -> "A blade guards the halls of the Soul Sanctum.";
            case "Traitor Lord" -> "A banished lord took root among the Queen’s thorns.";
            case "Troupe Master Grimm" -> "Dirtmouth has a new stage. Wait for the bow.";
            case "Uumuu" -> "Something electric drifts between the shelves of the Archives.";
            case "Vengefly King" -> "A cry for help hangs over a ledge in Greenpath.";
            case "Watcher Knights" -> "In the City’s tallest watchtower, six shells wait in silence.";
            case "White Defender" -> "A secret below the Waterways guards a dream of five knights.";
            case "Xero" -> "In the Resting Grounds, an old grave remembers two blades.";
            case "Zote the Mighty" -> "The Colosseum may have room for one more hero.";
            default -> throw new IllegalArgumentException("No clue for " + name);
        };
    }
}
