package dev.hkmap.companion;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.hkmap.companion.JournalEntry.State;

/** A personal meeting or a specific exchange can identify a resident. An open door cannot. */
final class NpcJournal {
    private NpcJournal() {}

    private record Signal(String key, String label, State state, int min, int max) {
        String read(String raw) {
            if (raw == null) return null;
            if (max == 0) return "true".equals(raw) ? label : null;
            try {
                int n = Integer.parseInt(raw);
                if (n < min || n > max || !Integer.toString(n).equals(raw)) return null;
                return switch (key) {
                    case "mrMushroomState" -> (n - 1) + "/7 talks";
                    case "grubRewards" -> n + "/46 rewards";
                    case "nailSmithUpgrades" -> n + "/4 upgrades";
                    default -> label;
                };
            } catch (NumberFormatException invalid) {
                return null;
            }
        }
    }

    private static Signal met(String key) {
        return new Signal(key, "Met", State.SEEN, 0, 0);
    }

    private static Signal done(String key, String label) {
        return new Signal(key, label, State.YES, 0, 0);
    }

    private static Signal open(String key, String detail) {
        return new Signal(key, detail, State.INFO, 0, 0);
    }

    // Most specific evidence first. A service opening can only produce an anonymous note.
    private record Person(String group, String name, String note, Signal... signals) {
        JournalEntry entry(Map<String, String> data) {
            for (Signal signal : signals) {
                String label = signal.read(data.get(signal.key));
                if (label == null) continue;
                if (signal.state == State.INFO) {
                    return new JournalEntry("???", "Open", label, "Unlocked", State.INFO);
                }
                return new JournalEntry(name, label, note, group, signal.state);
            }
            return new JournalEntry("???", "Unknown", "No confirmed encounter in this save.",
                    "Unconfirmed", State.UNKNOWN);
        }
    }

    private static final List<Person> PEOPLE = List.of(
        new Person("Dirtmouth", "Elderbug",
            "The elder by the bench keeps track of town life. Ask him about new arrivals and roads below the well.",
            done("elderbugGaveFlower", "Gift given"), met("metElderbug")),
        new Person("Dirtmouth", "Iselda",
            "Her map shop stocks pins, a quill and maps you missed on the road. Rest at a bench to ink new rooms.",
            done("hasQuill", "Quill bought"), met("metIselda"),
            open("openedMapperShop", "The map shop in Dirtmouth is open.")),
        new Person("Dirtmouth", "Sly",
            "The small shopkeeper from the Crossroads trades in Dirtmouth. His lantern lights dark passages.",
            done("gaveSlykey", "Key returned"), met("metSlyShop"), done("slyRescued", "Rescued"),
            open("openedSlyShop", "The general store in Dirtmouth is open.")),
        new Person("Dirtmouth", "Bretta",
            "Rescued from the Fungal Wastes, this quiet writer gives her adventures a romantic turn in her diary.",
            done("brettaRescued", "Rescued")),
        new Person("Dirtmouth", "Confessor Jiji",
            "In the cave beyond the graveyard, she accepts a Rancid Egg to call a lost Shade back to you.",
            met("jijiMet")),
        new Person("Dirtmouth", "Steel Soul Jinn",
            "A metal visitor in the cave east of town. She buys Rancid Eggs for Geo in Steel Soul mode.",
            met("metJinn")),
        new Person("Dirtmouth", "Nymm",
            "This musician hopes a tune can brighten the town. Stop by the bench to hear his accordion.",
            met("nymmSpoken")),

        new Person("On the road", "Cornifer",
            "A wandering cartographer sells sketches of the surrounding tunnels. Listen for humming and follow loose pages.",
            met("metCornifer"), met("corniferIntroduced")),
        new Person("On the road", "The Last Stag",
            "Ring a station bell for a ride through the Stagways. Ask this old traveller what he remembers of each stop.",
            met("metStag")),
        new Person("On the road", "Quirrel",
            "A curious explorer with a mask perched on his head. At the temple and roadside benches he shares thoughts on the ruins.",
            met("metQuirrel")),
        new Person("On the road", "Cloth",
            "A wandering warrior with a great club and a habit of hiding underground. Listen for rustling in the Fungal Wastes.",
            done("savedCloth", "Helped"), met("metCloth")),
        new Person("On the road", "Zote",
            "This boastful traveller carries a wooden Nail and has strong opinions about heroism. His trouble starts in Greenpath.",
            done("zoteRescuedDeepnest", "Helped again"), done("zoteRescuedBuzzer", "Rescued"),
            met("zoteSpokenCity"), met("zoteSpokenColosseum")),
        new Person("On the road", "Tiso",
            "A shield bearer in search of a worthy contest. Even at a bench he seems impatient for the next challenge.",
            met("tisoShieldConvo")),
        new Person("On the road", "Mister Mushroom",
            "A traveller whose babble carries through the Fungal Wastes. Wear Spore Shroom to understand him.",
            new Signal("mrMushroomState", "", State.YES, 2, 8)),

        new Person("Trade", "Salubra",
            "The collector above the southeastern Crossroads sells charms. A larger collection lets you buy more notches.",
            done("salubraBlessing", "Blessed"), met("metCharmSlug")),
        new Person("Trade", "Leg Eater",
            "In the Fungal Wastes, this merchant charges to show his stock. Bring broken fragile charms back for repair.",
            done("paidLegEater", "Fee paid"), met("metLegEater"), met("refusedLegEater")),
        new Person("Trade", "Millibelle",
            "A banker near the south end of Fog Canyon. Her little counter offers deposits and withdrawals for account holders.",
            done("bankerAccountPurchased", "Fee paid"), met("metBanker"), met("bankerDeclined")),
        new Person("Trade", "Relic Seeker Lemm",
            "His City of Tears shop buys old seals and journals. Listen to the history behind each relic as you sell it.",
            met("metRelicDealerShop"), met("metRelicDealer")),
        new Person("Trade", "Tuk",
            "A scavenger in the Royal Waterways who sells Rancid Eggs. The asking price can vary.",
            met("tukMet")),
        new Person("Trade", "Little Fool",
            "This captive attendant collects entry fees at the Colosseum of Fools. Look by the trial boards.",
            met("littleFoolMet")),

        new Person("Teachers", "Nailsmith",
            "Follow the hammering on the west side of the City of Tears. Bring Geo for the first refinement and ore as well for later ones.",
            new Signal("nailSmithUpgrades", "", State.YES, 1, 4), met("metNailsmith")),
        new Person("Teachers", "Nailmaster Mato",
            "A warm welcome awaits in a hut on the Howling Cliffs. His Cyclone Slash spins through foes on both sides.",
            done("hasCyclone", "Art learned"), met("metNailmasterMato")),
        new Person("Teachers", "Nailmaster Sheo",
            "A painter in western Greenpath who still remembers his old craft. He teaches the sweeping Great Slash.",
            done("hasDashSlash", "Art learned"), met("metNailmasterSheo")),
        new Person("Teachers", "Nailmaster Oro",
            "This strict teacher lives at Kingdom's Edge. He asks 800 Geo for a lesson in Dash Slash.",
            done("hasUpwardSlash", "Art learned"), met("metNailmasterOro")),
        new Person("Teachers", "Snail Shaman",
            "A spellmaker in the Ancestral Mound. His Vengeful Spirit sends a burst of Soul along a passage.",
            new Signal("fireballLevel", "Spell learned", State.YES, 1, 1),
            met("shamanFireball2Convo"), met("shamanQuakeConvo"), met("shamanScreamConvo"),
            met("shamanScream2Convo"), met("shamanQuake2Convo")),
        new Person("Teachers", "The Hunter",
            "A pair of eyes watches from a Greenpath cave. His journal gathers observations as you study each species.",
            done("hasHuntersMark", "Mark earned"), done("hasJournal", "Journal"), met("metHunter")),
        new Person("Teachers", "Seer",
            "This moth tends the Resting Grounds. Bring her Essence to learn more about the Dream Nail and earn rewards.",
            done("dreamNailUpgraded", "Awakened"), done("dreamReward1", "Reward"), met("metMoth")),

        new Person("Local lives", "Grubfather",
            "He waits in a high chamber of the Forgotten Crossroads. Return after freeing his children to collect gifts.",
            new Signal("grubRewards", "", State.YES, 1, 46)),
        new Person("Local lives", "Myla",
            "A miner at the entrance to Crystal Peak. Her song keeps time with the swing of her pick.",
            met("metMiner")),
        new Person("Local lives", "Willoh",
            "At Queen's Station a long neck reaches up to the ceiling. Ask this traveller about the fungus growing there.",
            met("metGiraffe")),
        new Person("Local lives", "Eternal Emilitia",
            "Her laughter echoes through a room in the City of Tears. The chamber links the city to the waterways.",
            met("metEmilitia")),
        new Person("Local lives", "Grey Mourner",
            "In a secluded home in the Resting Grounds, she asks for a flower delivery. Plan a route that avoids damage.",
            done("xunRewardGiven", "Reward"), done("xunFlowerGiven", "Accepted"), met("metXun")),
        new Person("Local lives", "Mask Maker",
            "A carver working in northwest Deepnest. Among the painted faces, ask what separates a mask from its wearer.",
            met("maskmakerMet")),
        new Person("Local lives", "Midwife",
            "A voice in the walls of Deepnest offers stories of the old brood. Keep a little distance while listening.",
            met("midwifeMet")),
        new Person("Local lives", "Bardoon",
            "This enormous thinker found a quiet perch high in Kingdom's Edge. He knows why pale flakes drift below.",
            met("bigCatMeet")),
        new Person("Local lives", "White Lady",
            "A pale figure bound among roots in Queen's Gardens. Her memories reach back to the old court.",
            done("gotQueenFragment", "Gift received"), met("metQueen")),

        new Person("Performers", "Grimm",
            "The leader of the visiting troupe holds court in a large tent in Dirtmouth. Ask him about the scarlet flames.",
            met("metGrimm")),
        new Person("Performers", "Brumm",
            "A masked musician plays in the large tent in Dirtmouth. His music sets the rhythm of the troupe's visit.",
            met("metBrum")),
        new Person("Performers", "Divine",
            "A guest in the small tent in Dirtmouth who can smell fragile charms. Her unusual craft costs plenty of Geo.",
            met("metDivine"))
    );

    static Set<String> fields() {
        Set<String> keys = new LinkedHashSet<>();
        for (Person person : PEOPLE) {
            for (Signal signal : person.signals) keys.add(signal.key);
        }
        return keys;
    }

    static List<JournalEntry> npcs(Map<String, String> data) {
        return npcs(data, false);
    }

    static List<JournalEntry> npcs(Map<String, String> data, boolean hints) {
        List<JournalEntry> known = new ArrayList<>();
        List<JournalEntry> unlocked = new ArrayList<>();
        List<JournalEntry> hidden = new ArrayList<>();
        for (Person person : PEOPLE) {
            JournalEntry entry = person.entry(data);
            if (hints && (entry.state() == State.UNKNOWN || entry.state() == State.INFO)) {
                int end = person.note.indexOf(". ");
                String clue = end < 0 ? person.note : person.note.substring(0, end+1);
                hidden.add(new JournalEntry(person.name, "Hint", clue, "Unconfirmed", entry.state()));
                continue;
            }
            switch (entry.state()) {
                case INFO -> unlocked.add(entry);
                case UNKNOWN -> hidden.add(entry);
                default -> known.add(entry);
            }
        }
        if (hints) {
            hidden.addAll(known);
            return hidden;
        }
        known.addAll(unlocked);
        known.addAll(hidden);
        return known;
    }
}
