package dev.hkmap.companion;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import dev.hkmap.companion.JournalEntry.State;

/** Field notes by Quick Map root. A creature flag belongs to the save, not to a room. */
final class AreaJournal {
    private AreaJournal() {}

    private record Creature(String name, String flag, String note) {}
    private record Area(String id, String name, String map, String note, Creature... creatures) {}

    private static final List<Area> AREAS = List.of(
        new Area("Dirtmouth", "Dirtmouth", "mapDirtmouth",
            "The well leads down into the ruins. Look for these creatures west of town in King's Pass.",
            // The Hunter's Journal gives the Crawlid entry automatically.
            new Creature("Crawlid", null,
                "It paces the floor between ledges. Its spines make a poor landing spot."),
            new Creature("Vengefly", "killedBuzzer",
                "A sharp cry signals the start of a chase. Draw it over solid ground before you jump."),
            new Creature("Lifeseed", "killedHealthScuttler",
                "Blue seeds scatter from a broken cocoon. Each one you catch with the Nail adds a temporary mask.")),
        new Area("Forgotten_Crossroads", "Forgotten Crossroads", "mapCrossroads",
            "Roads branch off the deep shafts below the well. Look down before dropping past a side passage.",
            new Creature("Gruzzer", "killedBouncer",
                "This round flier bounces off stone. Watch one rebound to see where it will cross your path."),
            new Creature("Aspid Hunter", "killedSpitter",
                "It spits from the air. Sidestep the shot before jumping to meet it."),
            new Creature("Husk Guard", "killedZombieGuard",
                "It waits at a post until you draw close. Leave room to retreat when it raises its club.")),
        new Area("Greenpath", "Greenpath", "mapGreenpath",
            "Moss hangs over pools of acid. Check a landing for movement in the leaves.",
            new Creature("Mosscreep", "killedMossWalker",
                "A patch of trembling leaves may grow legs and wander across your ledge."),
            new Creature("Moss Charger", "killedMossCharger",
                "The first hit strips away its leafy coat. Follow the little bug as it scurries for cover."),
            new Creature("Fool Eater", "killedSnapperTrap",
                "Teeth peek through the ground. Step back as the jaws shake. Strike after they snap shut."),
            new Creature("Squit", "killedMosquito",
                "A hiss comes just before its straight lunge. A quick change of height can let it sail past.")),
        new Area("Fog_Canyon", "Fog Canyon", "mapFogCanyon",
            "Jellies drift above acid pools. Give the glowing orange bubbles a wide berth.",
            new Creature("Ooma", "killedJellyfish",
                "Breaking the large jelly releases a core that chases you and explodes. Slip past if you can."),
            new Creature("Uoma", "killedJellyCrawler",
                "These smaller jellies drift slowly and sting on contact. A clear swing can refill Soul."),
            new Creature("Mossfly", "killedMossFlyer",
                "This leafy flier drifts your way. Let it come closer while you stand on a safe ledge.")),
        new Area("Fungal_Wastes", "Fungal Wastes", "mapFungalWastes",
            "Purple mushrooms make springboards. Strike down with the Nail for a higher bounce.",
            new Creature("Fungoon", "killedFungusFlyer",
                "This floating mushroom vents gas straight down. Approach from the side."),
            new Creature("Shrumal Warrior", "killedMushroomRoller",
                "It rolls inside its cap. If it leaps, slip under it and turn to meet the landing."),
            new Creature("Mantis Youth", "killedMantisFlyerChild",
                "Check the walls and ceiling. A young mantis can drop from its perch and lunge in midair.")),
        new Area("City_of_Tears", "City of Tears", "mapCity",
            "Rain falls between tall buildings. Look for lift switches as you climb the towers.",
            new Creature("Husk Sentry", "killedSentry",
                "A patrolling guard may chain several swings. Wait for the pause before stepping in."),
            new Creature("Husk Dandy", "killedRoyalDandy",
                "This finely dressed husk throws a flurry of short punches. Stay just beyond its reach."),
            new Creature("Lance Sentry", "killedFlyingSentryJavelin",
                "It holds back in the air, then charges. Jump over the lance as it passes."),
            new Creature("Soul Twister", "killedMage",
                "It vanishes and reappears with an orb. Keep the orb in sight as you follow it.")),
        new Area("Royal_Waterways", "Royal Waterways", "mapWaterways",
            "Drainpipes twist beneath the city. Listen at the edge of each dark drop.",
            new Creature("Pilflip", "killedFlipHopper",
                "A hit tips it onto its back. Watch for the sudden change from walking to hopping."),
            new Creature("Hwurmp", "killedInflater",
                "A bump can turn this tiny drifter into a bouncing ball that fills the passage."),
            new Creature("Flukemon", "killedFlukeman",
                "Both halves keep moving after it splits. Watch the air first, then the floor."),
            new Creature("Flukefey", "killedFlukefly",
                "It bares its teeth before diving in a curve. Leave space for the upswing.")),
        new Area("Crystal_Peak", "Crystal Peak", "mapMines",
            "Conveyor belts carry ore through the mines. Check which way the belt runs before landing.",
            new Creature("Husk Miner", "killedZombieMiner",
                "A pick flies in an arc. A well-timed Nail swing can knock it back."),
            new Creature("Glimback", "killedCrystalCrawler",
                "Crystals shield its back. Aim for the exposed face and leave room to retreat."),
            new Creature("Crystal Crawler", "killedLaserBug",
                "A fine line warns where its beam will flare. It can crawl around corners."),
            new Creature("Crystal Hunter", "killedCrystalFlyer",
                "Its shots leave spikes on the rock. Draw its aim away from the next landing."),
            new Creature("Shardmite", "killedMinesCrawler",
                "This wall climber bristles with spikes as you approach. Wait for them to fold away.")),
        new Area("Resting_Grounds", "Resting Grounds", "mapRestingGrounds",
            "Blue Lake stretches west of the graves. The quiet paths above give way to narrow crypts below.",
            new Creature("Entombed Husk", "killedMummy",
                "A slow crawl turns into three quick swipes. Give it room in the crypts."),
            new Creature("Belfly", "killedCeilingDropper",
                "Listen for a squeak overhead. When it dives, move clear of the blast."),
            new Creature("Winged Sentry", "killedFlyingSentrySword",
                "It hovers before swooping in with its blade. Wait for it to commit before moving.")),
        new Area("Howling_Cliffs", "Howling Cliffs", "mapCliffs",
            "Wind tears across the western rim. Check each shelf below you before dropping into the gale.",
            new Creature("Tiktik", "killedClimber",
                "It follows the outline of a ledge. Watch for it rounding the lip from underneath."),
            new Creature("Leaping Husk", "killedZombieLeaper",
                "It jumps as you draw close. Lure it off a higher shelf before climbing up."),
            new Creature("Husk Hornhead", "killedZombieHornhead",
                "Its horn leads a charge along the ground. Jump once it starts forward.")),
        new Area("Deepnest", "Deepnest", "mapDeepnest",
            "Silk veils the passages. Pause on firm ground to spot movement along the walls.",
            new Creature("Dirtcarver", "killedBabyCentipede",
                "It bursts from the soil and can climb after you. A ledge offers little shelter."),
            new Creature("Deepling", "killedMiniSpider",
                "A tiny, quick runner that can reach your landing spot before you do."),
            new Creature("Deephunter", "killedShootSpider",
                "Scan walls and ceilings for this spitter. Its venom can reach across a gap."),
            new Creature("Stalking Devout", "killedSlashSpider",
                "It guards tight passages behind a hard mask. The face opens just before it strikes.")),
        new Area("Ancient_Basin", "Ancient Basin", "mapAbyss",
            "Dark rock closes around the tram tunnels. Look for small side paths along the shafts.",
            new Creature("Shadow Creeper", "killedAbyssCrawler",
                "Its dark shell blends into the stone. Check the walls as well as the floor."),
            new Creature("Mawlurk", "killedMawlekTurret",
                "It stays rooted and sprays venom in a wide fan. Watch for gaps between the drops."),
            new Creature("Lesser Mawlek", "killedLesserMawlek",
                "Its spit lingers on the floor. Up close, a raised claw warns of a swipe.")),
        new Area("Kingdoms_Edge", "Kingdom's Edge", "mapOutskirts",
            "Pale flakes fall through the eastern caverns. Watch the open air between the narrow shelves.",
            new Creature("Hopper", "killedHopper",
                "It keeps bouncing in one direction until it meets a wall. Leave room for its return."),
            new Creature("Great Hopper", "killedGiantHopper",
                "It changes course to follow you. Move beneath a high leap to trade places."),
            new Creature("Primal Aspid", "killedSuperSpitter",
                "It fires three shots with the middle one aimed at you. Distance widens the gaps."),
            new Creature("Boofly", "killedBlowFly",
                "This slow flier can block a jump. Bounce off its back with a downward strike.")),
        new Area("Queens_Gardens", "Queen's Gardens", "mapRoyalGardens",
            "Thorns line the garden paths. Plan the next jump before stepping on a folding platform.",
            new Creature("Loodle", "killedGrassHopper",
                "It leaps between surfaces and sticks where it lands. Check the wall before clinging to it."),
            new Creature("Mantis Petra", "killedMantisHeavyFlyer",
                "The blade it throws dips low and curves back up. Watch the far end of the arc."),
            new Creature("Spiny Husk", "killedGardenZombie",
                "Five spines shoot out in a fan. Step close to draw the volley, then back away."))
    );

    static Set<String> fields() {
        Set<String> keys = new LinkedHashSet<>();
        for (Area area : AREAS) {
            keys.add(area.map);
            for (Creature creature : area.creatures) {
                if (creature.flag != null) keys.add(creature.flag);
            }
        }
        return keys;
    }

    record Guide(String id, String name, boolean here, boolean mapped, String summary,
                 List<JournalEntry> wildlife, List<JournalEntry> bosses) {}

    // Use map roots, not sub-area titles. No hidden boss names leave the journal.
    private static String root(String boss) {
        return switch (boss) {
            case "Grey Prince Zote", "Troupe Master Grimm", "Nightmare King Grimm" -> "Dirtmouth";
            case "False Knight", "Failed Champion", "Gruz Mother", "Brooding Mawlek",
                    "The Hollow Knight", "The Radiance" -> "Forgotten_Crossroads";
            case "No Eyes", "Hornet Protector", "Massive Moss Charger", "Vengefly King" -> "Greenpath";
            case "Uumuu" -> "Fog_Canyon";
            case "Mantis Lords", "Elder Hu" -> "Fungal_Wastes";
            case "Soul Master", "Soul Tyrant", "Soul Warrior", "Watcher Knights", "The Collector" -> "City_of_Tears";
            case "Dung Defender", "White Defender", "Flukemarm" -> "Royal_Waterways";
            case "Crystal Guardian", "Enraged Guardian" -> "Crystal_Peak";
            case "Xero" -> "Resting_Grounds";
            case "Gorb" -> "Howling_Cliffs";
            case "Nosk", "Galien" -> "Deepnest";
            case "Broken Vessel", "Lost Kin" -> "Ancient_Basin";
            case "Hornet Sentinel", "Markoth", "God Tamer", "Hive Knight", "Oblobbles",
                    "Zote the Mighty" -> "Kingdoms_Edge";
            case "Marmu", "Traitor Lord" -> "Queens_Gardens";
            default -> "";
        };
    }

    static List<Guide> guides(Map<String,String> data, String here, Set<String> captured) {
        var bosses = BossJournal.switchBosses(data, false);
        List<Guide> guides = new ArrayList<>();
        for (Area a : AREAS) {
            boolean current = a.id.equals(here);
            boolean mapped = captured.contains(a.id) || "true".equals(data.get(a.map));
            if (!current && !mapped) continue;
            List<JournalEntry> wildlife = new ArrayList<>();
            for (Creature creature : a.creatures) {
                boolean defeated = creature.flag != null && "true".equals(data.get(creature.flag));
                String status = creature.flag == null ? "Field note" : defeated ? "Defeated" : "Unconfirmed";
                wildlife.add(new JournalEntry(creature.name, status, creature.note, a.name,
                        defeated ? State.YES : State.INFO));
            }
            var fights = bosses.stream().filter(row -> a.id.equals(root(row.name()))).collect(Collectors.toUnmodifiableList());
            guides.add(current ? 0 : guides.size(), new Guide(a.id, a.name, current, mapped,
                    a.note, List.copyOf(wildlife), fights));
        }
        return List.copyOf(guides);
    }

}
