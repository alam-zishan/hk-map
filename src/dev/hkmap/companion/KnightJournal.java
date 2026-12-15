package dev.hkmap.companion;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.hkmap.companion.JournalEntry.State;
import static dev.hkmap.companion.JournalEntry.State.*;

/** Saved field notes plus the current frame’s optional health and Soul readings. */
final class KnightJournal {
    private final Function<String, String> read;
    private final List<JournalEntry> rows = new ArrayList<>();
    private String group;

    private KnightJournal(Function<String, String> read) {
        this.read = read;
    }

    static List<JournalEntry> progress(Map<String, String> data) {
        return new KnightJournal(data::get).progress();
    }

    static List<JournalEntry> abilities(Map<String, String> data) {
        return new KnightJournal(data::get).abilities();
    }

    static List<JournalEntry> inventory(Map<String, String> data) {
        return new KnightJournal(data::get).inventory();
    }

    static List<JournalEntry> charms(Map<String, String> data) {
        return new KnightJournal(data::get).charms();
    }

    private State flag(String key) {
        String value = read.apply(key);
        return "true".equals(value) ? YES : "false".equals(value) ? NO : UNKNOWN;
    }

    // All counters on these pages are nonnegative. A missing counter must stay distinct from zero.
    private int number(String key) {
        String value = read.apply(key);
        if (value == null) return -1;
        try {
            return Math.max(-1, new BigDecimal(value).intValueExact());
        } catch (NumberFormatException | ArithmeticException ignored) {
            return -1;
        }
    }

    private void add(String name, String value, String detail, State state) {
        rows.add(new JournalEntry(name, state == UNKNOWN ? "Unknown" : value, detail, group, state));
    }

    private void stat(String name, String value, String detail) {
        add(name, value, detail, value == null ? UNKNOWN : INFO);
    }

    private void count(String name, String key, String detail) {
        int value = number(key);
        stat(name, value >= 0 ? Integer.toString(value) : null, detail);
    }

    private void progress(String name, int count, int total, String detail) {
        stat(name, count >= 0 && count <= total ? count + " / " + total : null, detail);
    }

    private void meter(String name, String currentKey, String maxKey, String detail) {
        int current = number(currentKey), max = number(maxKey);
        // An overcharmed Knight can exceed the notch limit.
        stat(name, current >= 0 && max >= 0 ? current + " / " + max : null, detail);
    }

    private List<JournalEntry> progress() {
        group = "Journey";
        int completion = number("completionPercentage");
        stat("Completion", completion >= 0 ? completion + "%" : null, "Progress recorded by the game.");
        stat("Play time", playTime(), "Time spent on this save.");
        stat("Mode", switch (number("permadeathMode")) {
            case 0 -> "Normal";
            case 1 -> "Steel Soul";
            case 2 -> "Broken";
            default -> null;
        }, "Game mode recorded for this save.");
        count("Geo", "geo", "Currency held at the last save.");
        count("Essence", "dreamOrbs", "Bring Essence to the Seer in the Resting Grounds.");
        progress("Charms", number("charmsOwned"), 40, "The game counts each charm slot once.");
        meter("Notches", "charmSlotsFilled", "charmSlots", "Notches in use and total capacity.");

        group = "Grubs";
        int grubs = number("grubsCollected"), rewards = number("grubRewards");
        progress("Grubs rescued", grubs, 46, "Listen for cries from glass jars.");
        progress("Rewards given", rewards, 46, "Rewards already offered by Grubfather.");
        stat("Rewards waiting", rewards >= 0 && rewards <= grubs && grubs <= 46
                ? Integer.toString(grubs - rewards) : null, "Visit Grubfather in the Forgotten Crossroads.");

        group = "Dreamers";
        State lurien = flag("lurienDefeated"), monomon = flag("monomonDefeated"), herrah = flag("hegemolDefeated");
        int seals = number("guardiansDefeated");
        if (seals < 0 && lurien != UNKNOWN && monomon != UNKNOWN && herrah != UNKNOWN) {
            seals = (lurien == YES ? 1 : 0) + (monomon == YES ? 1 : 0) + (herrah == YES ? 1 : 0);
        }
        progress("Seals broken", seals, 3, "Three seals guard the Black Egg.");
        dreamer("Lurien", lurien, "The Watcher rests in the City of Tears.");
        dreamer("Monomon", monomon, "The Teacher rests in Fog Canyon.");
        dreamer("Herrah", herrah, "The Beast rests in Deepnest.");

        group = "Hunter's Journal";
        meter("Creatures", "journalEntriesCompleted", "journalEntriesTotal", "Entries recorded by the game.");
        meter("Notes", "journalNotesCompleted", "journalEntriesTotal", "Entries with completed notes.");
        return rows;
    }

    record Vitals(int health, int maximum, int base, int blue, int soul, int capacity, int reserve, int storage, int geo) {
        static Vitals parse(String[] fields) {
            int[] values = new int[8];
            for (int i = 0; i < values.length; i++) {
                values[i] = Integer.parseInt(fields[i + 16]);
                if (values[i] < 0 || values[i] > 999) throw new IllegalArgumentException("Invalid Knight status");
            }
            if (values[0] > 64 || values[1] > 64 || values[2] < 1 || values[2] > 32 || values[3] > 255
                    || values[5] == 0) throw new IllegalArgumentException("Invalid Knight capacity");
            int geo = fields.length == 25 ? Integer.parseInt(fields[24]) : -1;
            if (fields.length == 25 && geo < 0) throw new IllegalArgumentException("Invalid Geo");
            return new Vitals(values[0],values[1],values[2],values[3],values[4],values[5],values[6],values[7],geo);
        }
    }

    record Status(Vitals vitals, boolean live, int tier, int damage, int geo, List<String> spells) {
        boolean liveGeo() { return vitals.geo() >= 0; }

        String nail() {
            return switch (tier) {
                case 0 -> "Old Nail";
                case 1 -> "Sharpened Nail";
                case 2 -> "Channelled Nail";
                case 3 -> "Coiled Nail";
                case 4 -> "Pure Nail";
                default -> "Nail unknown";
            };
        }
    }

    static Status status(Map<String,String> save, Vitals live) {
        return new KnightJournal(save::get).status(live);
    }

    private Status status(Vitals live) {
        Vitals vitals = live != null ? live : new Vitals(number("health"), number("maxHealth"),
                number("maxHealthBase"), number("healthBlue"), number("MPCharge"), number("maxMP"),
                number("MPReserve"), number("MPReserveMax"), -1);
        int tier = number("nailSmithUpgrades");
        return new Status(vitals, live != null, tier <= 4 ? tier : -1, number("nailDamage"),
                live != null && live.geo() >= 0 ? live.geo() : number("geo"), List.of(
                    spellName("fireballLevel", "Vengeful Spirit", "Shade Soul"),
                    spellName("screamLevel", "Howling Wraiths", "Abyss Shriek"),
                    spellName("quakeLevel", "Desolate Dive", "Descending Dark")));
    }

    private String spellName(String key, String base, String upgrade) {
        return switch (number(key)) {
            case 1 -> base;
            case 2 -> upgrade;
            case 0 -> "";
            default -> "?";
        };
    }

    private String playTime() {
        String raw = read.apply("playTime");
        if (raw == null) return null;
        try {
            double seconds = Double.parseDouble(raw);
            if (!Double.isFinite(seconds) || seconds < 0 || seconds > Long.MAX_VALUE) return null;
            long minutes = (long) seconds / 60;
            return minutes / 60 + "h " + minutes % 60 + "m";
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void dreamer(String name, State state, String detail) {
        add(name, state == YES ? "Seal broken" : "Sealed", detail, state);
    }

    private List<JournalEntry> abilities() {
        group = "Movement";
        item("Mothwing Cloak", "hasDash", "Dash across gaps on the ground or in the air.");
        item("Mantis Claw", "hasWalljump", "Cling to walls and kick away to climb.");
        item("Crystal Heart", "hasSuperDash", "Charge a long dash from a wall or the ground.");
        item("Monarch Wings", "hasDoubleJump", "Jump a second time in midair.");
        item("Isma's Tear", "hasAcidArmour", "Swim through acid without losing masks.");
        item("Shade Cloak", "hasShadowDash", "Dash through shade gates and enemies.");

        group = "Spells";
        stat("Focus", "Innate", "Hold Focus to turn Soul into health.");
        spell("fireballLevel", "Vengeful Spirit", "Send a spirit straight ahead.",
                "Shade Soul", "A larger spirit passes through walls.");
        spell("quakeLevel", "Desolate Dive", "Break fragile floors with a downward plunge.",
                "Descending Dark", "A stronger dive with a burst of shadow.");
        spell("screamLevel", "Howling Wraiths", "Release a wave of Soul overhead.",
                "Abyss Shriek", "A stronger burst reaches high above the Knight.");

        group = "Dream Nail";
        item("Dream Nail", "hasDreamNail", "Read thoughts and enter dreams.");
        item("Dreamgate", "hasDreamGate", "Set a return point and spend Essence to travel back.");
        item("Awoken Dream Nail", "dreamNailUpgraded", "Reach dreams beyond the ordinary Dream Nail.");
        group = "Nail Arts";
        // These two internal names differ from their in-game names.
        item("Great Slash", "hasDashSlash", "Sheo's art sweeps a wide arc ahead.");
        item("Dash Slash", "hasUpwardSlash", "Oro's art extends a dash with a long strike.");
        item("Cyclone Slash", "hasCyclone", "Mato's art spins the Nail to either side.");
        return rows;
    }

    private void spell(String key, String base, String baseDetail, String upgrade, String upgradeDetail) {
        int level = number(key);
        boolean valid = level >= 0 && level <= 2;
        add(base, level == 2 ? "Upgraded" : level == 1 ? "Learned" : "Missing", baseDetail,
                !valid ? UNKNOWN : level >= 1 ? YES : NO);
        add(upgrade, level == 2 ? "Learned" : "Missing", upgradeDetail,
                !valid ? UNKNOWN : level == 2 ? YES : NO);
    }

    private void item(String name, String key, String detail) {
        State state = flag(key);
        add(name, state == YES ? "Owned" : "Missing", detail, state);
    }

    private List<JournalEntry> inventory() {
        group = "Supplies";
        count("Pale Ore", "ore", "Bring ore to the Nailsmith in the City of Tears.");
        count("Rancid Eggs", "rancidEggs", "A rare trade good in Dirtmouth.");
        count("Mask Shards", "heartPieces", "Four shards form a new mask.");
        count("Vessel Fragments", "vesselFragments", "Three fragments form a Soul vessel.");
        count("Simple Keys", "simpleKeys", "Each opens one simple lock.");
        group = "Keys";
        key("City Crest", "hasCityKey", "openedCityGate", "Fits the city gate in the Fungal Wastes.");
        key("Shopkeeper's Key", "hasSlykey", "gaveSlykey", "Return it to Sly to expand his stock.");
        key("Elegant Key", "hasWhiteKey", "usedWhiteKey", "Unlocks an ornate door in the Soul Sanctum.");
        key("Love Key", "hasLoveKey", "openedLoveDoor", "Opens the Tower of Love.");
        item("King's Brand", "hasKingsBrand", "Grants passage into the Abyss.");
        group = "Tools";
        item("Lumafly Lantern", "hasLantern", "Lights the darkest passages.");
        item("Tram Pass", "hasTramPass", "Allows travel on both tram lines.");
        item("Hunter's Journal", "hasJournal", "Records encounters with Hallownest's creatures.");
        item("Hunter's Mark", "hasHuntersMark", "A token from the Hunter for a completed journal.");
        item("Salubra's Blessing", "salubraBlessing", "Resting at a bench refills Soul.");
        State flower = flag("hasXunFlower"), broken = flag("xunFlowerBroken"), reward = flag("xunRewardGiven");
        if (flower == YES && broken == YES) add("Delicate Flower", "Broken", "Return for a replacement.", SEEN);
        else if (flower == YES) add("Delicate Flower", "Held", "Keep the flower safe from damage.", YES);
        else if (reward == YES) add("Delicate Flower", "Delivered", "The Grey Mourner gave her reward.", SEEN);
        else add("Delicate Flower", "Missing", "Keep the flower safe from damage.",
                    flower == NO && reward == NO ? NO : UNKNOWN);
        group = "Relics";
        relic("Wanderer's Journal", 1, 200);
        relic("Hallownest Seal", 2, 450);
        relic("King's Idol", 3, 800);
        relic("Arcane Egg", 4, 1200);
        group = "Cartography";
        item("Map", "hasMap", "See the areas charted so far.");
        item("Quill", "hasQuill", "Add explored rooms to a map at a bench.");
        item("Collector's Map", "hasPinGrub", "Marks the remaining grubs on the map.");
        group = "Map pins";
        item("Bench", "hasPinBench", "Shows places to rest.");
        item("Vendor", "hasPinShop", "Shows shops and traders.");
        item("Lifeblood Cocoon", "hasPinCocoon", "Shows sources of blue masks.");
        item("Hot Spring", "hasPinSpa", "Shows pools that restore health and Soul.");
        item("Stag Station", "hasPinStag", "Shows stops on the Stagways.");
        item("Tram", "hasPinTram", "Shows tram stops.");
        item("Warrior's Grave", "hasPinGhost", "Shows graves of past warriors.");
        item("Whispering Root", "hasPinDreamPlant", "Shows roots that scatter Essence.");
        item("Dreamers", "hasPinGuardian", "Shows the resting places of the Dreamers.");
        item("Black Egg", "hasPinBlackEgg", "Shows the Temple of the Black Egg.");
        group = "Map markers";
        item("Shell", "hasMarker_r", "Red markers for places to revisit.");
        item("Scarab", "hasMarker_b", "Blue markers for places to revisit.");
        item("Token", "hasMarker_y", "Yellow markers for places to revisit.");
        item("Gleaming", "hasMarker_w", "White markers for places to revisit.");
        return rows;
    }

    private void key(String name, String heldKey, String usedKey, String detail) {
        State held = flag(heldKey), used = flag(usedKey);
        if (used == YES) add(name, "Used", detail, SEEN);
        else if (held == YES) add(name, "Held", detail, YES);
        else add(name, "Missing", detail, held == NO && used == NO ? NO : UNKNOWN);
    }

    private void relic(String name, int id, int price) {
        int sold = number("soldTrinket" + id);
        count(name, "trinket" + id, "Lemm pays " + price + " Geo each." + (sold >= 0 ? " Sold " + sold + "." : ""));
    }

    // Save IDs start at one. Alternate forms share their original slot.
    private record Charm(String name, String effect) {}
    private static final List<Charm> CHARMS = List.of(
            new Charm("Gathering Swarm", "Collects scattered Geo for you."),
            new Charm("Wayward Compass", "Shows your position on the map."),
            new Charm("Grubsong", "Taking damage restores a little Soul."),
            new Charm("Stalwart Shell", "Extends protection after a hit."),
            new Charm("Baldur Shell", "Shields the Knight while focusing."),
            new Charm("Fury of the Fallen", "Boosts Nail damage at one mask."),
            new Charm("Quick Focus", "Speeds up healing."),
            new Charm("Lifeblood Heart", "Adds blue masks when resting."),
            new Charm("Lifeblood Core", "Adds a larger supply of blue masks."),
            new Charm("Defender's Crest", "Leaves a damaging cloud behind."),
            new Charm("Flukenest", "Turns the forward spell into a swarm."),
            new Charm("Thorns of Agony", "Taking a hit sends thorns outward."),
            new Charm("Mark of Pride", "Greatly extends Nail reach."),
            new Charm("Steady Body", "Keeps you in place on a Nail hit."),
            new Charm("Heavy Blow", "Pushes enemies farther away."),
            new Charm("Sharp Shadow", "A shadow dash can damage enemies."),
            new Charm("Spore Shroom", "Healing releases a cloud of spores."),
            new Charm("Longnail", "Extends Nail reach."),
            new Charm("Shaman Stone", "Strengthens spells."),
            new Charm("Soul Catcher", "Nail hits gather extra Soul."),
            new Charm("Soul Eater", "Nail hits gather much more Soul."),
            new Charm("Glowing Womb", "Spends Soul to summon hatchlings."),
            new Charm("Fragile Heart", "Adds two masks."),
            new Charm("Fragile Greed", "Enemies drop more Geo."),
            new Charm("Fragile Strength", "Increases Nail damage."),
            new Charm("Nailmaster's Glory", "Charges Nail Arts faster."),
            new Charm("Joni's Blessing", "Turns ordinary masks into Lifeblood."),
            new Charm("Shape of Unn", "Allows movement while focusing."),
            new Charm("Hiveblood", "Restores the last mask lost over time."),
            new Charm("Dream Wielder", "Speeds up the Dream Nail."),
            new Charm("Dashmaster", "Shortens the wait between dashes."),
            new Charm("Quick Slash", "Speeds up Nail swings."),
            new Charm("Spell Twister", "Reduces the Soul cost of spells."),
            new Charm("Deep Focus", "Heals two masks at a slower pace."),
            new Charm("Grubberfly's Elegy", "Fires beams at full health."),
            new Charm("White Fragment", "Two halves complete this charm."),
            new Charm("Sprintmaster", "Increases running speed."),
            new Charm("Dreamshield", "A rotating shield guards the Knight."),
            new Charm("Weaversong", "Small spiders seek out enemies."),
            new Charm("Grimmchild", "A companion that grows with flames.")
    );

    private List<JournalEntry> charms() {
        for (int id = 1; id <= CHARMS.size(); id++) {
            Charm charm = CHARMS.get(id - 1);
            State owned = flag("gotCharm_" + id), equipped = flag("equippedCharm_" + id);
            int cost = number("charmCost_" + id);
            State state = owned;
            String status = owned == YES ? "Owned" : "Missing";
            if (equipped == YES) {
                status = "Equipped";
                state = SEEN;
            }
            if (id >= 23 && id <= 25) {
                String suffix = id == 23 ? "Heart" : id == 24 ? "Greed" : "Strength";
                String prefix = id == 23 ? "Health" : suffix;
                State upgraded = flag("fragile" + prefix + "_unbreakable");
                State broken = flag("brokenCharm_" + id), given = flag("gaveFragile" + suffix);
                if (upgraded == YES) {
                    charm = new Charm("Unbreakable " + suffix, charm.effect());
                } else if (given == YES && owned == NO) {
                    status = "With Divine";
                    state = SEEN;
                } else if (broken == YES && owned == YES) {
                    status = "Broken";
                    state = SEEN;
                }
            } else if (id == 36) {
                int royal = number("royalCharmState");
                State shade = flag("gotShadeCharm");
                if (shade == YES || royal == 4) {
                    charm = new Charm("Void Heart", "Permanently bound to the Knight.");
                } else if (royal == 3) {
                    charm = new Charm("Kingsoul", "Slowly generates Soul.");
                } else {
                    cost = -1; // A fragment cannot be equipped.
                    if (royal == 1 || royal == 2) {
                        state = SEEN;
                        status = "1 / 2";
                    } else if (owned == YES) {
                        charm = new Charm("Royal charm", "Form unknown.");
                    }
                }
            } else if (id == 40) {
                int level = number("grimmChildLevel");
                if (level == 5) charm = new Charm("Carefree Melody", "Can prevent a hit from causing harm.");
                else if (level >= 1 && level <= 4 && owned == YES) {
                    charm = new Charm(charm.name(), "Stage " + level + ". " + charm.effect());
                } else if (owned == YES) {
                    charm = new Charm("Troupe charm", "Form unknown.");
                }
            }
            group = switch (state) {
                case YES -> "Owned";
                case NO -> "Missing";
                case UNKNOWN -> "Unknown";
                case SEEN -> equipped == YES ? "Equipped" : "Special";
                default -> throw new AssertionError(state);
            };
            String detail = charm.effect();
            if (cost >= 0) detail += " " + cost + (cost == 1 ? " notch." : " notches.");
            if (owned == YES && equipped == UNKNOWN) detail += " Equipment unknown.";
            add(charm.name(), status, detail, state);
        }
        List<String> order = List.of("Equipped", "Owned", "Special", "Missing", "Unknown");
        rows.sort((a, b) -> Integer.compare(order.indexOf(a.group()), order.indexOf(b.group())));
        return rows;
    }

    // Request only the scalar fields used by the pages. Read every key before branching
    // on its value so this single pass also covers equipment variants and partial saves.
    private static final Set<String> FIELDS = collectFields();

    private static Set<String> collectFields() {
        Set<String> keys = new LinkedHashSet<>();
        Function<String, String> collect = key -> {
            keys.add(key);
            return null;
        };
        new KnightJournal(collect).progress();
        new KnightJournal(collect).status(null);
        new KnightJournal(collect).abilities();
        new KnightJournal(collect).inventory();
        new KnightJournal(collect).charms();
        return Set.copyOf(keys);
    }

    static Set<String> fields() {
        return FIELDS;
    }
}
