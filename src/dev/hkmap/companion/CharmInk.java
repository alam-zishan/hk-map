package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.concurrent.ConcurrentHashMap;

/** Original enamel miniatures. The caller owns scale, position and any dimming. */
final class CharmInk {
    private static final int INK = 0xff111426, BONE = 0xfffff5d9, GOLD = 0xffffc361;
    private static final int ICE = 0xffa7f5ff, PEARL = 0xffe8e8ff, ROSE = 0xffff7488;
    private static final int MINT = 0xffa7f7bd, LILAC = 0xffd8afff;

    private enum Setting {
        STAR("M 32 4 L 39 8 Q 54 10 56 25 L 60 32 L 56 39 Q 54 54 39 56 L 32 60 L 25 56 Q 10 54 8 39 L 4 32 L 8 25 Q 10 10 25 8 Z"),
        DROP("M 32 4 C 42 14 57 14 57 32 Q 57 51 32 60 Q 7 51 7 32 C 7 14 22 14 32 4 Z"),
        PETAL("M 32 8 Q 46 0 49 15 Q 64 18 56 32 Q 64 46 49 49 Q 46 64 32 56 Q 18 64 15 49 Q 0 46 8 32 Q 0 18 15 15 Q 18 0 32 8 Z"),
        SHIELD("M 32 4 Q 44 12 56 11 C 61 37 52 52 32 60 C 12 52 3 37 8 11 Q 20 12 32 4 Z"),
        FACET("M 32 4 L 52 12 L 60 32 L 52 52 L 32 60 L 12 52 L 4 32 L 12 12 Z"),
        WINGS("M 32 10 Q 44 4 57 8 Q 59 24 53 30 Q 62 51 41 53 L 32 60 L 23 53 Q 2 51 11 30 Q 5 24 7 8 Q 20 4 32 10 Z"),
        CROWN("M 32 4 L 43 12 L 55 7 L 53 19 C 65 33 53 54 32 59 C 11 54 -1 33 11 19 L 9 7 L 21 12 Z"),
        ORB("M 32 5 C 68 5 68 59 32 59 C -4 59 -4 5 32 5 Z");

        final String path;
        Setting(String path) { this.path = path; }
    }

    private enum Gem {
        AMBER(0xffffbf52, 0xff9a481d), OPAL(0xffbce5fc, 0xff584c87),
        CARNELIAN(0xffff7961, 0xff92223e), JADE(0xff91f9ac, 0xff1d7065),
        TOPAZ(0xfff7eb87, 0xff90782d), LAPIS(0xff7ccfff, 0xff2b50a7),
        VIOLET(0xffc89aff, 0xff60318c), RUBY(0xffff659a, 0xff8e194f),
        ONYX(0xff888cbe, 0xff303257), AQUA(0xff5ce7fb, 0xff126389),
        SEA(0xff7cf0dd, 0xff167977), IRIS(0xffffabd5, 0xff843d88);

        final int light, body;
        Gem(int light, int body) { this.light = light; this.body = body; }
    }

    private enum Charm {
        SWARM("Gathering Swarm", Gem.AMBER, Setting.PETAL),
        COMPASS("Wayward Compass", Gem.LAPIS, Setting.STAR),
        GRUB("Grubsong", Gem.JADE, Setting.DROP),
        STALWART("Stalwart Shell", Gem.ONYX, Setting.SHIELD),
        BALDUR("Baldur Shell", Gem.SEA, Setting.ORB),
        FURY("Fury of the Fallen", Gem.CARNELIAN, Setting.CROWN),
        QUICK("Quick Focus", Gem.IRIS, Setting.FACET),
        LIFE("Lifeblood Heart", Gem.AQUA, Setting.DROP),
        CORE("Lifeblood Core", Gem.LAPIS, Setting.PETAL),
        CREST("Defender's Crest", Gem.AMBER, Setting.SHIELD),
        FLUKE("Flukenest", Gem.IRIS, Setting.ORB),
        THORNS("Thorns of Agony", Gem.JADE, Setting.STAR),
        PRIDE("Mark of Pride", Gem.VIOLET, Setting.CROWN),
        STEADY("Steady Body", Gem.LAPIS, Setting.SHIELD),
        BLOW("Heavy Blow", Gem.CARNELIAN, Setting.FACET),
        SHADOW("Sharp Shadow", Gem.ONYX, Setting.STAR),
        SHROOM("Spore Shroom", Gem.TOPAZ, Setting.PETAL),
        LONG("Longnail", Gem.SEA, Setting.FACET),
        STONE("Shaman Stone", Gem.RUBY, Setting.DROP),
        CATCHER("Soul Catcher", Gem.AQUA, Setting.WINGS),
        EATER("Soul Eater", Gem.ONYX, Setting.CROWN),
        WOMB("Glowing Womb", Gem.AMBER, Setting.ORB),
        HEART("Fragile Heart", Gem.RUBY, Setting.SHIELD),
        GREED("Fragile Greed", Gem.TOPAZ, Setting.FACET),
        STRENGTH("Fragile Strength", Gem.CARNELIAN, Setting.SHIELD),
        GLORY("Nailmaster's Glory", Gem.AMBER, Setting.CROWN),
        JONI("Joni's Blessing", Gem.LAPIS, Setting.WINGS),
        UNN("Shape of Unn", Gem.JADE, Setting.ORB),
        HIVE("Hiveblood", Gem.AMBER, Setting.FACET),
        DREAM("Dream Wielder", Gem.IRIS, Setting.PETAL),
        DASH("Dashmaster", Gem.AQUA, Setting.FACET),
        SLASH("Quick Slash", Gem.RUBY, Setting.STAR),
        TWISTER("Spell Twister", Gem.VIOLET, Setting.ORB),
        DEEP("Deep Focus", Gem.VIOLET, Setting.FACET),
        ELEGY("Grubberfly's Elegy", Gem.JADE, Setting.WINGS),
        FRAGMENT("White Fragment", Gem.OPAL, Setting.DROP),
        SPRINT("Sprintmaster", Gem.CARNELIAN, Setting.WINGS),
        SHIELD("Dreamshield", Gem.IRIS, Setting.SHIELD),
        WEAVER("Weaversong", Gem.VIOLET, Setting.STAR),
        CHILD("Grimmchild", Gem.RUBY, Setting.WINGS),
        ETERNAL_HEART("Unbreakable Heart", Gem.RUBY, Setting.CROWN),
        ETERNAL_GREED("Unbreakable Greed", Gem.TOPAZ, Setting.CROWN),
        ETERNAL_STRENGTH("Unbreakable Strength", Gem.CARNELIAN, Setting.CROWN),
        KING("Kingsoul", Gem.OPAL, Setting.CROWN),
        VOID("Void Heart", Gem.ONYX, Setting.PETAL),
        ROYAL("Royal charm", Gem.OPAL, Setting.ORB),
        MELODY("Carefree Melody", Gem.CARNELIAN, Setting.PETAL),
        TROUPE("Troupe charm", Gem.RUBY, Setting.ORB);

        final String name;
        final Gem gem;
        final Setting setting;
        Charm(String name, Gem gem, Setting setting) {
            this.name = name;
            this.gem = gem;
            this.setting = setting;
        }
    }

    private static final Map<String, Charm> CHARMS = new HashMap<>();
    static {
        for (Charm charm : Charm.values()) CHARMS.put(charm.name, charm);
    }

    static boolean supports(String name) {
        return CHARMS.containsKey(name);
    }

    /** Draw within the transparent 64 by 64 square without altering the canvas transform. */
    static boolean draw(Canvas canvas, String name) {
        Charm charm = CHARMS.get(name);
        if (charm == null) return false;
        new Painter(canvas).draw(charm);
        return true;
    }

    private static final class Painter {
        // Share immutable paths and gradients between list rows and detail views.
        private static final Map<String, Path> PATHS = new ConcurrentHashMap<>();
        private static final Map<Gem, Shader> GLAZES = new ConcurrentHashMap<>();
        private static final Map<Integer, Shader> ENAMELS = new ConcurrentHashMap<>();
        private static final Shader RIM = new LinearGradient(16, 6, 46, 59,
                new int[] {0xfffffff6, 0xfff0ce94, 0xff7b5a4b, 0xffeed6b4, 0xff8a6a5b},
                null, Shader.TileMode.CLAMP);
        private static final ThreadLocal<Paint> BRUSH = ThreadLocal.withInitial(() -> {
            Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
            ink.setStrokeJoin(Paint.Join.ROUND);
            ink.setStrokeCap(Paint.Cap.ROUND);
            return ink;
        });

        private final Canvas canvas;
        private final Paint paint = BRUSH.get();

        Painter(Canvas canvas) {
            this.canvas = canvas;
        }

        private void draw(Charm charm) {
            String shape = charm.setting.path;
            stroke(shape, 7.2f, 0xff090b15);
            paint.setStrokeWidth(5.1f);
            paint.setColor(0xffffffff);
            paint.setShader(RIM);
            canvas.drawPath(path(shape), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(GLAZES.computeIfAbsent(charm.gem, gem ->
                    new RadialGradient(25, 22, 35, new int[] {gem.light, gem.body, INK},
                            new float[] {0, .59f, 1}, Shader.TileMode.CLAMP)));
            canvas.drawPath(path(shape), paint);
            paint.setShader(null);
            // Recessed bezel inner shadow & delicate enamel rim gleam.
            stroke(shape, 2.2f, 0x62060918);
            stroke(shape, .8f, 0x55fff7e0);
            stroke("M 15 22 Q 19 13 28 13", 2.3f, 0x52ffffff);
            stroke("M 48 43 Q 45 50 37 51", 1.4f, 0x35ffffff);
            emblem(charm);
            dot(19.5f, 13.5f, 1.4f, 0xc8ffffed);
            dot(44.5f, 50, 1.25f, charm.gem.light);
        }

        private void emblem(Charm charm) {
            switch (charm) {
                case SWARM -> {
                    both(() -> {
                        jewel("M 32 33 C 4 32 13 9 27 22 L 32 33 Z", BONE);
                        stroke("M 27 28 Q 19 23 15 21", 1.3f, 0x998e755c);
                        dot(20, 26, 2.1f, GOLD);
                        stroke("M 29 22 Q 26 16 23 16", 1.6f, INK);
                    });
                    jewel("M 32 23 C 42 23 42 40 32 49 C 22 40 22 23 32 23 Z", GOLD);
                    stroke("M 25.5 31 L 38.5 31 M 26.5 37 L 37.5 37 M 29 42.5 L 35 42.5", 2.4f, INK);
                    dot(29.5f, 27, 1.4f, INK);
                    dot(34.5f, 27, 1.4f, INK);
                    dot(18, 40, 2.4f, BONE);
                    dot(45, 42, 2.1f, GOLD);
                    dot(43, 21, 1.5f, BONE);
                }
                case COMPASS -> {
                    ring(32, 32, 16.5f, 3.2f, INK);
                    ring(32, 32, 16, 2.1f, GOLD);
                    ring(32, 32, 12.2f, 1f, 0x88fff5d9);
                    repeat(8, () -> stroke("M 32 13 L 32 16", 1.6f, BONE));
                    stroke("M 13 32 L 51 32 M 32 13 L 32 51", 1.4f, 0xbbfff5d9);
                    jewel("M 45 14 L 38 36 L 19 50 L 26 28 Z", BONE);
                    fill("M 45 14 L 38 36 L 26 28 Z", ROSE);
                    fill("M 45 14 L 32 32 L 26 28 Z", 0xffffb6c2);
                    dot(32, 32, 4, INK);
                    dot(32, 32, 2.1f, GOLD);
                }
                case GRUB -> {
                    jewel("M 25 40 C 13 28 22 16 31 19 Q 43 22 36 35 Q 37 42 47 35 C 45 50 30 50 25 40 Z", MINT);
                    stroke("M 26 19 L 22 14 M 31 19 L 35 14", 2.1f, INK);
                    dot(22, 14, 1.4f, MINT);
                    dot(35, 14, 1.4f, MINT);
                    stroke("M 23 33 Q 29 37 36 33 M 27 40 Q 33 43 39 39 M 34 45 L 40 43", 1.8f, 0xff1c5e52);
                    dot(25.5f, 26.5f, 2.1f, INK);
                    dot(32.5f, 26.5f, 2.1f, INK);
                    dot(25, 25.8f, .75f, BONE);
                    dot(32, 25.8f, .75f, BONE);
                    dot(22.5f, 29.5f, 1.3f, ROSE);
                    dot(35.5f, 29.5f, 1.3f, ROSE);
                    stroke("M 41 21 Q 45 23 44 28 M 45 17 Q 50 21 49 29", 1.8f, BONE);
                }
                case STALWART -> {
                    jewel("M 32 13 L 48 21 Q 49 40 32 51 Q 15 40 16 21 Z", PEARL);
                    fill("M 32 15 L 46 22 Q 47 38 32 49 Z", 0xff8598d2);
                    // Layered overlapping carapace plates & central keel ridge.
                    stroke("M 20 26 Q 32 32 44 26 M 19 33 Q 32 39 45 33 M 22 40 Q 32 45 42 40", 2.6f, INK);
                    stroke("M 32 15 L 32 48", 2.2f, INK);
                    stroke("M 31 16 L 31 46", 1f, 0x99ffffff);
                    both(() -> dot(23, 22, 1.5f, BONE));
                }
                case BALDUR -> {
                    dot(32, 32, 18.5f, INK);
                    stroke("M 19 41 C 6 13 48 7 47 32 C 46 50 22 51 22 35 C 22 24 38 22 38 33 Q 38 38 32 36", 5.8f, ICE);
                    stroke("M 19 41 C 6 13 48 7 47 32 C 46 50 22 51 22 35 C 22 24 38 22 38 33 Q 38 38 32 36", 1.6f, BONE);
                    // Armored plate segment notches along the Baldur spiral shell.
                    stroke("M 20 20 L 23 24 M 33 14 L 33 19 M 45 21 L 41 24 M 45 37 L 40 36 M 33 48 L 33 43", 1.9f, INK);
                    dot(24, 20, 2, BONE);
                }
                case FURY -> {
                    // Blazing crimson-gold flames framing the fierce Fury mask!
                    jewel("M 32 51 C 17 49 11 38 20 21 L 24 30 Q 31 20 30 11 Q 43 19 40 30 L 46 22 Q 54 46 32 51 Z", GOLD);
                    fill("M 32 48 C 21 46 19 35 28 24 L 32 29 L 36 24 C 45 35 43 46 32 48 Z", ROSE);
                    // Iconic glowing white horned mask silhouette inside the fury fire.
                    jewel("M 26 32 L 24 26 L 29 30 L 35 30 L 40 26 L 38 32 Q 39 42 32 45 Q 25 42 26 32 Z", BONE);
                    both(() -> fill("M 27.5 34 L 31 36 L 28.5 39 Z", INK));
                }
                case TROUPE -> {
                    jewel("M 32 50 C 19 49 12 39 21 23 L 25 32 Q 32 23 31 12 Q 42 20 39 31 L 45 24 Q 53 46 32 50 Z", ROSE);
                    fill("M 32 47 Q 22 42 32 25 Q 42 42 32 47 Z", BONE);
                    fill("M 32 44 Q 27 40 32 33 Q 37 40 32 44 Z", INK);
                }
                case QUICK -> {
                    ring(32, 32, 16, 1.4f, 0x70ffffff);
                    jewel("M 37 11 L 17 34 L 29 34 L 23 53 L 47 27 L 35 27 Z", BONE);
                    fill("M 36 14 L 22 32 L 30 32 L 27 46 L 42 29 L 34 29 Z", 0xffffe8b6);
                    stroke("M 14 23 L 22 23 M 13 28 L 19 28 M 42 37 L 50 37 M 45 42 L 51 42", 2.2f, GOLD);
                }
                case LIFE -> {
                    heart(ICE);
                    fill("M 32 25 Q 21 38 32 42 Q 43 38 32 25 Z", 0xff2167b8);
                    // Glowing cyan veins & lifeblood sheen.
                    stroke("M 32 28 L 32 43 M 26 31 Q 30 34 32 37 M 38 31 Q 34 34 32 37", 1.4f, ICE);
                    dot(29.5f, 34, 2.2f, BONE);
                    dot(24, 25, 1.6f, 0xccffffff);
                }
                case CORE -> {
                    repeat(6, () -> {
                        jewel("M 32 11 Q 42 24 32 30 Q 22 24 32 11 Z", ICE);
                        stroke("M 32 15 L 32 27", 1.3f, 0xff2268b8);
                    });
                    dot(32, 32, 8.5f, INK);
                    dot(32, 32, 6.2f, 0xff3b9de6);
                    dot(32, 32, 3.6f, BONE);
                }
                case CREST -> {
                    // Ogrim's heroic horned beetle helmet crest!
                    both(() -> {
                        jewel("M 32 25 Q 17 18 16 12 Q 10 29 25 35 L 32 25 Z", GOLD);
                        stroke("M 15 37 Q 21 46 30 47", 2.5f, BONE);
                    });
                    jewel("M 32 17 Q 50 30 32 49 Q 14 30 32 17 Z", BONE);
                    fill("M 23 29 Q 32 25 41 29 Q 38 35 32 34 Q 26 35 23 29 Z", INK);
                    both(() -> dot(28, 30.5f, 1.7f, GOLD));
                    stroke("M 32 19 L 32 27 M 32 35 L 32 47", 2f, INK);
                }
                case FLUKE -> {
                    repeat(3, () -> {
                        jewel("M 31 35 C 9 25 32 4 39 21 Q 40 29 31 35 Z", ROSE);
                        dot(31, 22, 5.2f, INK);
                        ring(31, 22, 5.2f, 1.3f, 0xffffb4c6);
                        // Tiny white fluke teeth around the mouth.
                        dot(28.5f, 20.5f, 1.1f, BONE);
                        dot(33.5f, 20.5f, 1.1f, BONE);
                        dot(31, 25, 1.1f, BONE);
                    });
                }
                case THORNS -> {
                    ring(32, 32, 13.5f, 3.4f, INK);
                    ring(32, 32, 13.5f, 1.8f, 0xff2b7d5e);
                    repeat(6, () -> jewel("M 28 28 Q 27 20 33 11 L 35 22 L 42 19 L 35 31 Z", MINT));
                    dot(32, 32, 8.5f, INK);
                    dot(32, 32, 5.5f, ROSE);
                    dot(30.5f, 30.5f, 1.8f, BONE);
                }
                case PRIDE -> {
                    // Twin Mantis scythe blades framing the sleek Mantis Lord mask!
                    both(() -> {
                        jewel("M 29 46 Q 11 40 13 15 L 27 29 L 19 27 Q 21 37 29 46 Z", LILAC);
                        stroke("M 15 20 Q 17 34 25 42", 1.3f, BONE);
                    });
                    jewel("M 32 13 L 39 26 L 32 51 L 25 26 Z", BONE);
                    both(() -> fill("M 27.5 29 L 31 31 L 29 35 Z", INK));
                    stroke("M 32 16 L 32 25", 1.6f, LILAC);
                }
                case STEADY -> {
                    ring(32, 20, 5.2f, 6.8f, INK);
                    ring(32, 20, 5.2f, 3.6f, GOLD);
                    stroke("M 32 26 L 32 48 M 22 30 L 42 30 M 16 35 Q 32 58 48 35", 7.2f, INK);
                    stroke("M 32 26 L 32 48 M 22 30 L 42 30 M 16 35 Q 32 58 48 35", 4f, BONE);
                    stroke("M 31 27 L 31 46", 1.2f, 0x88ffffff);
                    both(() -> fill("M 14 31 L 24 35 L 16 42 Z", GOLD));
                    dot(32, 30, 2.2f, GOLD);
                }
                case BLOW -> {
                    // Heavy striking hammer/weight with shockwave impact rays!
                    jewel("M 17 23 L 32 13 L 47 23 L 47 34 L 32 44 L 17 34 Z", GOLD);
                    fill("M 19 24 L 32 15 L 45 24 L 32 33 Z", BONE);
                    stroke("M 17 23 L 32 34 L 47 23 M 32 34 L 32 44", 3f, INK);
                    // Impact cracks & shockwave below.
                    stroke("M 18 47 L 46 47", 3.2f, BONE);
                    stroke("M 14 43 L 19 46 M 50 43 L 45 46 M 24 51 L 40 51", 2f, GOLD);
                }
                case SHADOW -> {
                    jewel("M 49 14 Q 38 35 50 40 Q 25 52 13 30 L 27 33 Q 24 23 49 14 Z", INK);
                    stroke("M 14 38 Q 28 56 48 45 M 19 22 L 32 18", 2.3f, LILAC);
                    fill("M 28 31 L 41 24 L 36 32 Z", BONE);
                    // Swirling void sparks.
                    dot(18, 28, 2, LILAC);
                    dot(46, 28, 1.8f, BONE);
                }
                case SHROOM -> {
                    jewel("M 28 29 Q 28 40 23 46 Q 32 51 41 46 Q 36 38 36 29 Z", BONE);
                    stroke("M 25 33 Q 32 36 39 33", 2f, INK);
                    jewel("M 14 31 C 19 9 45 9 50 31 Q 48 36 32 33 Q 16 36 14 31 Z", 0xffff8b55);
                    dot(27, 22, 3.6f, BONE);
                    dot(39, 25, 2.8f, GOLD);
                    dot(20, 27, 2, GOLD);
                    // Floating golden spore puffs.
                    dot(18, 41, 2.4f, BONE);
                    dot(46, 39, 2.1f, BONE);
                    dot(44, 17, 1.7f, GOLD);
                }
                case LONG -> {
                    // Gleaming elongated Nail with hilt & cyan reach aura.
                    stroke("M 15 47 L 49 14", 6.5f, 0x48a7f5ff);
                    jewel("M 19 42 L 24 31 L 50 14 L 33 40 Z", ICE);
                    stroke("M 16 48 L 24 40", 4.5f, INK);
                    stroke("M 16 48 L 24 40", 2.4f, GOLD);
                    stroke("M 25 39 L 44 20", 2.1f, BONE);
                    stroke("M 16 30 L 25 21 M 34 48 L 43 39", 2.2f, BONE);
                }
                case STONE -> {
                    // Ancient carved Snail Shaman skull-stone with glowing mystic eye.
                    jewel("M 32 13 Q 41 24 50 31 Q 41 45 32 50 Q 21 43 14 31 Q 24 24 32 13 Z", GOLD);
                    stroke("M 24 21 Q 32 17 40 21 M 24 42 Q 32 46 40 42", 1.8f, INK);
                    eye(ROSE);
                }
                case CATCHER -> {
                    both(() -> {
                        jewel("M 31 49 Q 12 42 15 19 L 23 30 Q 24 37 32 38 Z", ICE);
                        stroke("M 18 27 Q 20 37 28 43", 1.3f, BONE);
                    });
                    jewel("M 32 13 Q 49 31 32 36 Q 15 31 32 13 Z", BONE);
                    // Tiny hollow vessel eyes inside the caught Soul orb.
                    dot(29, 27, 1.6f, INK);
                    dot(35, 27, 1.6f, INK);
                }
                case EATER -> {
                    jewel("M 14 21 Q 21 15 32 23 Q 43 15 50 21 Q 46 43 32 50 Q 18 43 14 21 Z", PEARL);
                    fill("M 18 25 L 23 34 L 27 27 L 32 40 L 37 27 L 41 34 L 46 25 Q 44 41 32 46 Q 20 41 18 25 Z", INK);
                    both(() -> dot(25, 36, 1.5f, ICE));
                    dot(32, 16.5f, 4.6f, INK);
                    dot(32, 16.5f, 3.2f, ICE);
                    dot(31, 15.5f, 1.2f, BONE);
                }
                case WOMB -> {
                    jewel("M 32 13 C 54 32 47 49 32 49 C 17 49 10 32 32 13 Z", GOLD);
                    // Curled hatchling glow inside the amber cocoon.
                    dot(32, 34, 9, INK);
                    dot(32, 34, 6.2f, 0xff9a481d);
                    dot(29, 32, 3.4f, BONE);
                    dot(35.5f, 36, 2.6f, GOLD);
                    both(() -> stroke("M 17 24 Q 20 27 16 30", 1.8f, BONE));
                    dot(16, 24, 2, BONE);
                    dot(48, 24, 2, BONE);
                }
                case HEART, GREED, STRENGTH, ETERNAL_HEART, ETERNAL_GREED, ETERNAL_STRENGTH -> {
                    boolean eternal = charm.setting == Setting.CROWN;
                    int enamel = eternal ? GOLD : BONE;
                    if (!eternal) {
                        // Delicate spider-leg prongs holding Leg Eater's Fragile gems!
                        both(() -> stroke("M 13 18 L 21 24 M 11 33 L 19 33 M 15 46 L 23 41", 2.8f, INK));
                        both(() -> stroke("M 13 18 L 21 24 M 11 33 L 19 33 M 15 46 L 23 41", 1.35f, 0xffe4caa2));
                    } else {
                        // Ornate Unbreakable golden crown filigree behind gem.
                        both(() -> stroke("M 16 24 Q 14 36 22 44", 2f, GOLD));
                    }
                    switch (charm) {
                        case HEART, ETERNAL_HEART -> heart(enamel);
                        case GREED, ETERNAL_GREED -> {
                            dot(32, 32, 17, INK);
                            dot(32, 32, 14.5f, enamel);
                            ring(32, 32, 10.5f, 1.6f, 0xffad691d);
                            fill("M 32 23 L 39 32 L 32 41 L 25 32 Z", 0xffaa5220);
                            dot(32, 32, 2.2f, BONE);
                        }
                        default -> jewel("M 16 25 L 24 17 L 32 29 L 40 17 L 48 25 L 32 49 Z", enamel);
                    }
                    if (eternal) {
                        stroke("M 24 41 L 32 47 L 40 41", 2.5f, BONE);
                        dot(32, 15.5f, 2.6f, BONE);
                        dot(26, 26, 1.6f, 0xccffffff);
                    } else {
                        stroke("M 36 19 L 29 29 L 36 34 L 29 45", 2.8f, INK);
                        stroke("M 36 19 L 29 29 L 36 34", .9f, 0x88ffffff);
                    }
                }
                case GLORY -> {
                    ring(32, 32, 15, 1.4f, 0x99ffc361);
                    repeat(8, () -> stroke("M 32 13 L 32 20", 2.4f, GOLD));
                    jewel("M 15 32 L 28 28 L 32 14 L 36 28 L 49 32 L 36 36 L 32 50 L 28 36 Z", BONE);
                    dot(32, 32, 4.2f, INK);
                    dot(32, 32, 2.5f, GOLD);
                }
                case JONI -> {
                    both(() -> {
                        jewel("M 31 39 Q 10 36 13 14 Q 29 18 31 39 Z", ICE);
                        stroke("M 17 20 Q 24 27 29 36", 1.3f, 0xff2268b8);
                    });
                    jewel("M 32 24 Q 49 46 32 49 Q 15 46 32 24 Z", 0xff4696f5);
                    dot(30, 40, 3.2f, BONE);
                    dot(32, 19, 2.1f, BONE);
                }
                case UNN -> {
                    jewel("M 12 39 Q 25 39 27 28 C 30 12 47 17 43 31 L 51 39 Q 33 51 12 39 Z", MINT);
                    stroke("M 31 22 L 28 14 M 37 21 L 41 14", 2.6f, INK);
                    dot(28, 14, 1.5f, MINT);
                    dot(41, 14, 1.5f, MINT);
                    dot(36.5f, 27.5f, 2.4f, INK);
                    dot(36, 26.8f, .8f, BONE);
                    stroke("M 17 37 Q 25 32 30 37", 1.6f, 0xff1f6e5c);
                    stroke("M 15 43 Q 29 52 46 45", 2.2f, ICE);
                }
                case HIVE -> {
                    repeat(3, () -> {
                        jewel("M 24 17 L 32 12 L 40 17 L 40 27 L 32 32 L 24 27 Z", GOLD);
                        fill("M 27 19 L 32 16 L 37 19 L 37 25 L 32 28 L 27 25 Z", 0xffe0842a);
                        stroke("M 28 19.5 L 32 17 L 36 19.5", 2f, BONE);
                    });
                    dot(32, 32, 2.5f, BONE);
                }
                case DREAM -> {
                    jewel("M 39 14 C 23 13 12 28 20 42 C 29 54 46 47 50 33 C 39 47 19 26 39 14 Z", BONE);
                    stroke("M 22 39 Q 30 46 41 42", 1.3f, 0x99d8afff);
                    fill("M 40 16 L 42 23 L 49 25 L 42 27 L 40 34 L 38 27 L 31 25 L 38 23 Z", GOLD);
                    dot(40, 25, 1.8f, BONE);
                    dot(27, 23, 2.1f, LILAC);
                    dot(33, 47, 1.6f, GOLD);
                }
                case DASH -> {
                    jewel("M 13 18 L 24 18 L 36 32 L 24 46 L 13 46 L 25 32 Z", ICE);
                    jewel("M 29 18 L 40 18 L 52 32 L 40 46 L 29 46 L 41 32 Z", BONE);
                    stroke("M 17 22 L 28 32 L 17 42", 1.3f, 0x99ffffff);
                    stroke("M 33 22 L 44 32 L 33 42", 1.3f, GOLD);
                }
                case SLASH -> {
                    jewel("M 13 43 Q 19 22 44 13 Z", BONE);
                    jewel("M 20 49 Q 29 29 51 19 Z", GOLD);
                    jewel("M 31 49 Q 39 38 50 32 Z", BONE);
                    dot(46, 15, 2, 0xffffffff);
                    dot(22, 22, 1.7f, GOLD);
                }
                case TWISTER -> {
                    ring(32, 32, 16, 1.2f, 0x66d8afff);
                    repeat(3, () -> {
                        jewel("M 32 31 Q 24 8 48 18 Q 33 19 38 32 Z", LILAC);
                        stroke("M 32 26 Q 32 16 42 18", 1.2f, BONE);
                    });
                    dot(32, 32, 6.5f, INK);
                    dot(32, 32, 4.6f, BONE);
                }
                case DEEP -> {
                    jewel("M 32 11 L 45 27 L 42 43 L 32 53 L 22 43 L 19 27 Z", LILAC);
                    fill("M 32 12 L 37 29 L 32 50 L 26 29 Z", PEARL);
                    stroke("M 20 27 L 32 33 L 44 27 M 32 12 L 32 51", 2f, INK);
                    stroke("M 23 26 L 32 14 L 35 28", 1.2f, 0xccffffff);
                    dot(15, 32, 2.2f, BONE);
                    dot(49, 32, 2.2f, BONE);
                }
                case ELEGY -> {
                    both(() -> {
                        jewel("M 31 33 Q 17 34 18 46 Q 25 53 32 37 Z", GOLD);
                        jewel("M 31 35 Q 11 35 12 14 Q 30 14 31 35 Z", MINT);
                        dot(20, 23, 3.2f, 0xff227f77);
                        dot(20, 22.5f, 1.3f, BONE);
                        stroke("M 29 21 Q 27 15 24 14", 1.5f, INK);
                    });
                    stroke("M 32 24 L 32 45", 4.2f, INK);
                    stroke("M 32 25 L 32 44", 1.6f, GOLD);
                    dot(32, 22, 3.1f, BONE);
                }
                case FRAGMENT -> {
                    jewel("M 34 14 L 29 26 L 36 32 L 29 39 L 34 50 Q 17 46 17 31 Q 17 18 34 14 Z", BONE);
                    stroke("M 22 25 Q 25 32 22 39", 1.6f, 0xff99a8c8);
                    stroke("M 40 18 Q 52 27 49 36 M 47 41 Q 44 45 39 46", 2f, 0xaaeaf0ff);
                }
                case SPRINT -> {
                    jewel("M 12 16 L 37 22 L 47 43 L 31 38 Q 16 38 14 30 L 25 31 Q 13 26 12 16 Z", BONE);
                    stroke("M 20 22 L 34 27 M 21 28 L 36 33", 1.6f, 0xffc86442);
                    stroke("M 17 43 L 31 43 M 23 48 L 41 48", 2.5f, GOLD);
                }
                case SHIELD -> {
                    ring(32, 32, 17, 3.8f, INK);
                    ring(32, 32, 15.5f, 2.3f, GOLD);
                    ring(32, 32, 12.2f, 1f, 0x88fff5d9);
                    repeat(4, () -> {
                        dot(32, 16, 3.4f, INK);
                        dot(32, 16, 2.2f, BONE);
                    });
                    eye(LILAC);
                }
                case WEAVER -> {
                    both(() -> stroke("M 30 27 L 22 24 L 19 16 M 28 31 L 17 31 L 13 25 M 28 34 L 17 37 L 15 43 M 29 38 L 24 43 L 23 49", 2.5f, PEARL));
                    dot(32, 37, 8.2f, INK);
                    dot(32, 37, 5.2f, LILAC);
                    fill("M 32 33 L 35 37 L 32 41 L 29 37 Z", BONE);
                    // Horned white Weaver mask-head!
                    jewel("M 26 24 L 25 18 L 29 21 L 35 21 L 39 18 L 38 24 Q 38 30 32 31 Q 26 30 26 24 Z", BONE);
                    dot(29.8f, 25.5f, 1.3f, INK);
                    dot(34.2f, 25.5f, 1.3f, INK);
                }
                case CHILD -> {
                    both(() -> {
                        jewel("M 31 36 Q 13 43 12 14 Q 24 17 31 27 L 26 28 Z", ROSE);
                        stroke("M 15 19 Q 20 28 26 33", 1.3f, INK);
                    });
                    jewel("M 32 16 L 41 29 L 32 49 L 23 29 Z", INK);
                    fill("M 32 22 L 37 30 L 32 40 L 27 30 Z", ROSE);
                    both(() -> dot(29.5f, 29, 1.4f, BONE));
                    dot(32, 35, 1.5f, GOLD);
                }
                case KING, ROYAL -> {
                    boolean king = charm == Charm.KING;
                    jewel("M 15 19 L 25 28 L 32 13 L 39 28 L 49 19 L 44 42 L 20 42 Z", king ? BONE : GOLD);
                    stroke("M 21 37 Q 32 41 43 37", 1.6f, INK);
                    stroke("M 22 47 L 42 47", 3.2f, GOLD);
                    dot(32, 32, 4.6f, INK);
                    dot(32, 32, 2.6f, king ? GOLD : LILAC);
                    dot(32, 17, 1.6f, GOLD);
                }
                case VOID -> {
                    repeat(6, () -> stroke("M 32 30 Q 22 23 29 14", 3.1f, PEARL));
                    heart(INK);
                    stroke("M 26 29 L 30 33 M 38 29 L 34 33", 2.3f, PEARL);
                    both(() -> dot(28, 30, 1.4f, BONE));
                }
                case MELODY -> {
                    stroke("M 16 37 Q 32 28 48 33", 1.4f, 0x88ffd690);
                    jewel("M 23 23 L 43 15 L 43 38 Q 41 44 34 42 Q 28 36 38 33 L 38 24 L 28 28 L 28 43 Q 22 51 16 45 Q 13 39 23 38 Z", BONE);
                    dot(17, 26, 2.4f, GOLD);
                    dot(48, 28, 2.1f, GOLD);
                    dot(34, 47, 1.6f, ROSE);
                }
            }
        }

        private void heart(int color) {
            jewel("M 32 48 C -2 26 24 10 32 25 C 40 10 66 26 32 48 Z", color);
        }

        private void eye(int color) {
            jewel("M 17 32 Q 32 15 47 32 Q 32 49 17 32 Z", BONE);
            dot(32, 32, 6.8f, INK);
            dot(32, 32, 4.2f, color);
            dot(30.5f, 30.5f, 1.8f, BONE);
        }

        private void both(Runnable half) {
            half.run();
            canvas.save();
            canvas.scale(-1, 1, 32, 32);
            half.run();
            canvas.restore();
        }

        private void repeat(int count, Runnable motif) {
            canvas.save();
            for (int i = 0; i < count; i++) {
                motif.run();
                canvas.rotate(360f / count, 32, 32);
            }
            canvas.restore();
        }

        private void jewel(String shape, int color) {
            stroke(shape, 4, color == INK ? 0xffc0bde8 : INK);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xffffffff);
            paint.setShader(ENAMELS.computeIfAbsent(color, Painter::enamel));
            canvas.drawPath(path(shape), paint);
            paint.setShader(null);
        }

        private static Shader enamel(int color) {
            int shadow = switch (color) {
                case BONE -> 0xffe69c69;
                case GOLD -> 0xffde5b29;
                case ICE -> 0xff3b92c9;
                case PEARL -> 0xff9980cf;
                case ROSE -> 0xffb61f47;
                case MINT -> 0xff30b492;
                case LILAC -> 0xff9361d9;
                case INK -> 0xff060916;
                default -> color;
            };
            int light = color == INK ? 0xff373750 : 0xfffffff6;
            return new LinearGradient(22, 14, 40, 48, new int[] {light, color, shadow},
                    null, Shader.TileMode.CLAMP);
        }

        private void fill(String shape, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawPath(path(shape), paint);
        }

        private void stroke(String shape, float width, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
            paint.setStrokeWidth(width);
            canvas.drawPath(path(shape), paint);
        }

        private void dot(float x, float y, float r, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawCircle(x, y, r, paint);
        }

        private void ring(float x, float y, float r, float width, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
            paint.setStrokeWidth(width);
            canvas.drawCircle(x, y, r, paint);
        }

        private static Path path(String data) {
            return PATHS.computeIfAbsent(data, Painter::compile);
        }

        // The drawings only need absolute moves, lines, curves and close.
        private static Path compile(String data) {
            Path path = new Path();
            StringTokenizer tokens = new StringTokenizer(data);
            while (tokens.hasMoreTokens()) {
                switch (tokens.nextToken()) {
                    case "M" -> path.moveTo(n(tokens), n(tokens));
                    case "L" -> path.lineTo(n(tokens), n(tokens));
                    case "Q" -> path.quadTo(n(tokens), n(tokens), n(tokens), n(tokens));
                    case "C" -> path.cubicTo(n(tokens), n(tokens), n(tokens), n(tokens), n(tokens), n(tokens));
                    case "Z" -> path.close();
                    default -> throw new IllegalArgumentException(data);
                }
            }
            return path;
        }

        private static float n(StringTokenizer tokens) {
            return Float.parseFloat(tokens.nextToken());
        }
    }
}
