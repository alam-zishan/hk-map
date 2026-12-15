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
        private static final Shader RIM = new LinearGradient(18, 7, 42, 58,
                new int[] {0xfffffff4, 0xffeac890, 0xff896655, 0xffe9cfac, 0xff947465},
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
            stroke(shape, 7, 0xff090b15);
            paint.setStrokeWidth(5);
            paint.setColor(0xffffffff);
            paint.setShader(RIM);
            canvas.drawPath(path(shape), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(GLAZES.computeIfAbsent(charm.gem, gem ->
                    new RadialGradient(26, 24, 34, new int[] {gem.light, gem.body, INK},
                            new float[] {0, .61f, 1}, Shader.TileMode.CLAMP)));
            canvas.drawPath(path(shape), paint);
            paint.setShader(null);
            stroke(shape, 1.2f, 0x70060918);
            stroke("M 15 22 Q 19 14 27 14", 2.5f, 0x48ffffff);
            emblem(charm);
            dot(20, 14, 1.4f, 0xbaffffed);
            dot(44, 50, 1.25f, charm.gem.light);
        }

        private void emblem(Charm charm) {
            switch (charm) {
                case SWARM -> {
                    both(() -> {
                        jewel("M 32 33 C 2 32 14 7 27 22 L 32 33 Z", BONE);
                        dot(21, 25, 2.5f, GOLD);
                    });
                    jewel("M 32 24 C 42 24 42 40 32 48 C 22 40 22 24 32 24 Z", GOLD);
                    stroke("M 26 32 L 38 32 M 27 38 L 37 38", 3, INK);
                    dot(19, 39, 2.5f, BONE);
                    dot(44, 42, 2, GOLD);
                }
                case COMPASS -> {
                    ring(32, 32, 15, 2.5f, GOLD);
                    stroke("M 12 32 L 52 32 M 32 12 L 32 52", 1.6f, BONE);
                    jewel("M 44 15 L 38 36 L 20 49 L 26 28 Z", BONE);
                    fill("M 44 15 L 38 36 L 26 28 Z", ROSE);
                    dot(32, 32, 3.4f, INK);
                }
                case GRUB -> {
                    jewel("M 26 40 C 14 28 23 17 31 20 Q 43 23 36 35 Q 36 41 46 35 C 44 49 31 49 26 40 Z", MINT);
                    stroke("M 26 20 L 23 16 M 31 20 L 34 15 M 24 34 Q 29 37 36 33 M 29 42 L 36 38", 2.1f, INK);
                    dot(26, 27, 2, INK);
                    dot(33, 27, 2, INK);
                    stroke("M 41 21 Q 45 23 44 28 M 45 18 Q 50 21 49 29", 2, BONE);
                }
                case STALWART -> {
                    jewel("M 32 14 L 47 21 Q 48 39 32 49 Q 16 39 17 21 Z", PEARL);
                    fill("M 32 16 L 45 22 Q 46 37 32 47 Z", 0xff889bd5);
                    stroke("M 22 26 L 32 31 L 42 26 M 22 33 L 32 38 L 42 33", 3.2f, INK);
                }
                case BALDUR -> {
                    dot(32, 32, 17, INK);
                    stroke("M 19 40 C 6 14 47 8 46 32 C 45 49 23 50 23 35 C 23 25 37 23 37 33 Q 37 38 32 36", 5, ICE);
                    dot(24, 21, 2, BONE);
                }
                case FURY, TROUPE -> {
                    jewel("M 32 49 C 20 48 12 39 22 24 L 25 33 Q 32 25 30 13 Q 42 20 39 31 L 45 25 Q 53 46 32 49 Z",
                            charm == Charm.FURY ? GOLD : ROSE);
                    fill("M 32 47 Q 22 43 33 29 Q 43 43 32 47 Z", BONE);
                }
                case QUICK -> {
                    jewel("M 36 12 L 18 34 L 29 34 L 24 52 L 46 27 L 35 27 Z", BONE);
                    stroke("M 16 25 L 21 25 M 40 38 L 47 38", 2.7f, GOLD);
                }
                case LIFE -> {
                    heart(ICE);
                    fill("M 32 25 Q 21 38 32 40 Q 43 38 32 25 Z", 0xff246bb9);
                    dot(30, 34, 2, BONE);
                }
                case CORE -> {
                    repeat(6, () -> jewel("M 32 12 Q 43 26 32 30 Q 21 26 32 12 Z", ICE));
                    dot(32, 32, 8, INK);
                    dot(32, 32, 5.5f, BONE);
                }
                case CREST -> {
                    both(() -> {
                        jewel("M 32 26 Q 18 20 18 15 Q 12 31 27 34 L 32 26 Z", GOLD);
                        stroke("M 16 36 Q 21 44 29 45", 2.6f, BONE);
                    });
                    jewel("M 32 19 Q 51 32 32 48 Q 13 32 32 19 Z", BONE);
                    stroke("M 32 30 L 32 46 M 24 28 L 40 28", 2.4f, INK);
                }
                case FLUKE -> {
                    repeat(3, () -> {
                        jewel("M 31 34 C 8 25 32 3 38 21 Q 39 29 31 34 Z", ROSE);
                        dot(31, 22, 4, INK);
                        dot(30, 21, 1.6f, BONE);
                    });
                }
                case THORNS -> {
                    repeat(5, () -> jewel("M 28 28 Q 27 21 33 12 L 35 23 L 42 20 L 35 31 Z", MINT));
                    dot(32, 32, 8, INK);
                    dot(32, 32, 5, ROSE);
                }
                case PRIDE -> {
                    both(() -> jewel("M 29 45 Q 12 39 15 16 L 28 30 L 20 27 Q 22 36 29 45 Z", LILAC));
                    jewel("M 32 14 L 38 27 L 32 50 L 26 27 Z", BONE);
                }
                case STEADY -> {
                    ring(32, 21, 5, 6.5f, INK);
                    ring(32, 21, 5, 3.5f, GOLD);
                    stroke("M 32 27 L 32 47 M 23 30 L 41 30 M 17 35 Q 32 58 47 35", 7, INK);
                    stroke("M 32 27 L 32 47 M 23 30 L 41 30 M 17 35 Q 32 58 47 35", 4, BONE);
                    both(() -> fill("M 15 31 L 25 35 L 17 41 Z", GOLD));
                }
                case BLOW -> {
                    jewel("M 18 24 L 32 14 L 46 24 L 46 34 L 32 45 L 18 34 Z", GOLD);
                    stroke("M 18 24 L 32 35 L 46 24 M 32 35 L 32 45", 3.4f, INK);
                    stroke("M 22 47 L 42 47", 3.4f, BONE);
                }
                case SHADOW -> {
                    jewel("M 49 15 Q 38 36 50 40 Q 26 51 14 30 L 27 33 Q 24 24 49 15 Z", INK);
                    stroke("M 15 38 Q 28 56 47 45 M 20 23 L 31 19", 2.3f, LILAC);
                    fill("M 29 31 L 40 25 L 36 32 Z", BONE);
                }
                case SHROOM -> {
                    jewel("M 29 29 Q 29 40 24 45 Q 32 50 40 45 Q 35 38 36 29 Z", BONE);
                    jewel("M 15 31 C 20 9 44 9 49 31 Q 48 36 32 33 Q 17 36 15 31 Z", 0xffff8b55);
                    dot(28, 23, 3.7f, BONE);
                    dot(39, 27, 2.7f, GOLD);
                    dot(19, 40, 2.3f, BONE);
                    dot(45, 38, 1.9f, BONE);
                }
                case LONG -> {
                    jewel("M 17 45 L 22 33 L 48 16 L 31 42 Z", ICE);
                    stroke("M 22 42 L 39 26", 2.2f, BONE);
                    stroke("M 16 31 L 25 22 M 33 48 L 42 39", 2.4f, BONE);
                }
                case STONE -> {
                    jewel("M 32 14 Q 40 25 49 31 Q 40 44 32 49 Q 21 42 15 31 Q 25 25 32 14 Z", GOLD);
                    eye(ROSE);
                }
                case CATCHER -> {
                    both(() -> jewel("M 31 48 Q 13 42 16 20 L 23 31 Q 24 37 32 38 Z", ICE));
                    jewel("M 32 13 Q 49 31 32 34 Q 15 31 32 13 Z", BONE);
                }
                case EATER -> {
                    jewel("M 15 22 Q 21 16 32 24 Q 43 16 49 22 Q 46 42 32 49 Q 18 42 15 22 Z", PEARL);
                    fill("M 18 26 L 24 34 L 27 28 L 32 39 L 37 28 L 40 34 L 46 26 Q 44 40 32 45 Q 20 40 18 26 Z", INK);
                    dot(32, 17, 4, ICE);
                }
                case WOMB -> {
                    jewel("M 32 14 C 54 33 46 48 32 48 C 18 48 10 33 32 14 Z", GOLD);
                    dot(32, 34, 8, INK);
                    dot(29, 32, 3.6f, BONE);
                    dot(35, 36, 2.8f, BONE);
                    dot(16, 26, 2.4f, BONE);
                    dot(48, 26, 2.4f, BONE);
                }
                case HEART, GREED, STRENGTH, ETERNAL_HEART, ETERNAL_GREED, ETERNAL_STRENGTH -> {
                    boolean eternal = charm.setting == Setting.CROWN;
                    int enamel = eternal ? GOLD : BONE;
                    switch (charm) {
                        case HEART, ETERNAL_HEART -> heart(enamel);
                        case GREED, ETERNAL_GREED -> {
                            dot(32, 32, 17, INK);
                            dot(32, 32, 14.5f, enamel);
                            ring(32, 32, 10.5f, 1.6f, 0xffad691d);
                            fill("M 32 24 L 39 32 L 32 40 L 25 32 Z", 0xffaa5220);
                        }
                        default -> jewel("M 16 25 L 24 18 L 32 29 L 40 18 L 48 25 L 32 48 Z", enamel);
                    }
                    if (eternal) {
                        stroke("M 25 41 L 32 46 L 39 41", 2.7f, BONE);
                        dot(32, 16, 2.7f, BONE);
                    } else stroke("M 36 20 L 29 30 L 36 34 L 30 44", 2.6f, INK);
                }
                case GLORY -> {
                    repeat(8, () -> stroke("M 32 14 L 32 20", 2.6f, GOLD));
                    jewel("M 16 32 L 28 28 L 32 15 L 36 28 L 48 32 L 36 36 L 32 50 L 28 36 Z", BONE);
                    dot(32, 32, 3, GOLD);
                }
                case JONI -> {
                    both(() -> jewel("M 31 39 Q 10 36 14 14 Q 29 19 31 39 Z", ICE));
                    jewel("M 32 25 Q 49 46 32 48 Q 15 46 32 25 Z", 0xff529ff8);
                    dot(30, 40, 3.4f, BONE);
                }
                case UNN -> {
                    jewel("M 13 39 Q 26 39 27 28 C 30 13 47 17 43 31 L 50 39 Q 33 51 13 39 Z", MINT);
                    stroke("M 31 23 L 28 16 M 37 22 L 40 15", 2.8f, INK);
                    dot(36, 28, 2.5f, INK);
                    stroke("M 16 43 Q 28 51 44 45", 2.3f, ICE);
                }
                case HIVE -> {
                    repeat(3, () -> {
                        jewel("M 24 18 L 32 13 L 40 18 L 40 27 L 32 32 L 24 27 Z", GOLD);
                        stroke("M 28 20 L 32 18 L 36 20", 2.7f, BONE);
                    });
                }
                case DREAM -> {
                    jewel("M 39 15 C 24 13 13 28 21 41 C 29 53 45 47 49 33 C 39 47 19 26 39 15 Z", BONE);
                    fill("M 40 17 L 42 24 L 49 26 L 42 28 L 40 35 L 38 28 L 31 26 L 38 24 Z", GOLD);
                    dot(27, 23, 2.1f, LILAC);
                }
                case DASH -> {
                    jewel("M 14 19 L 24 19 L 36 32 L 24 45 L 14 45 L 26 32 Z", ICE);
                    jewel("M 29 19 L 39 19 L 51 32 L 39 45 L 29 45 L 41 32 Z", BONE);
                }
                case SLASH -> {
                    jewel("M 14 43 Q 20 23 44 14 Z", BONE);
                    jewel("M 21 49 Q 30 29 51 20 Z", GOLD);
                    fill("M 33 48 Q 40 38 49 33 Z", BONE);
                }
                case TWISTER -> {
                    repeat(3, () -> jewel("M 32 31 Q 25 9 47 19 Q 33 19 38 32 Z", LILAC));
                    dot(32, 32, 6, BONE);
                }
                case DEEP -> {
                    jewel("M 32 12 L 44 27 L 41 42 L 32 52 L 23 42 L 20 27 Z", LILAC);
                    fill("M 32 13 L 36 29 L 32 49 L 26 29 Z", PEARL);
                    stroke("M 21 27 L 32 32 L 43 27", 2.2f, INK);
                    dot(16, 32, 2, BONE);
                    dot(48, 32, 2, BONE);
                }
                case ELEGY -> {
                    both(() -> {
                        jewel("M 31 33 Q 18 34 19 45 Q 25 52 32 37 Z", GOLD);
                        jewel("M 31 35 Q 12 35 13 15 Q 30 15 31 35 Z", MINT);
                        dot(21, 23, 3, 0xff227f77);
                    });
                    stroke("M 32 25 L 32 44", 4, INK);
                    dot(32, 22, 3, BONE);
                }
                case FRAGMENT -> {
                    jewel("M 34 15 L 29 27 L 36 32 L 29 39 L 34 49 Q 18 45 18 31 Q 18 19 34 15 Z", BONE);
                    stroke("M 40 18 Q 54 31 39 45", 2.2f, PEARL);
                }
                case SPRINT -> {
                    jewel("M 13 17 L 36 23 L 46 43 L 31 38 Q 16 38 15 30 L 25 31 Q 14 26 13 17 Z", BONE);
                    stroke("M 19 43 L 30 43 M 25 48 L 39 48", 2.6f, GOLD);
                }
                case SHIELD -> {
                    ring(32, 32, 16.5f, 3.5f, INK);
                    ring(32, 32, 15, 2.2f, GOLD);
                    repeat(4, () -> dot(32, 16, 3.1f, BONE));
                    eye(LILAC);
                }
                case WEAVER -> {
                    both(() -> stroke("M 30 27 L 23 25 L 20 17 M 28 31 L 18 31 L 14 26 M 28 34 L 18 37 L 16 42 M 29 38 L 24 42 L 23 48", 2.6f, PEARL));
                    dot(32, 26, 6, INK);
                    dot(32, 36, 8, INK);
                    dot(32, 36, 4.8f, LILAC);
                    dot(30, 25, 1.5f, BONE);
                    dot(34, 25, 1.5f, BONE);
                }
                case CHILD -> {
                    both(() -> jewel("M 31 36 Q 14 43 13 15 Q 24 17 31 27 L 26 28 Z", ROSE));
                    jewel("M 32 18 L 41 30 L 32 48 L 23 30 Z", INK);
                    fill("M 32 23 L 36 31 L 32 39 L 28 31 Z", ROSE);
                    dot(32, 30, 2.2f, BONE);
                }
                case KING, ROYAL -> {
                    jewel("M 16 20 L 26 29 L 32 15 L 38 29 L 48 20 L 43 41 L 21 41 Z", charm == Charm.KING ? BONE : GOLD);
                    stroke("M 23 46 L 41 46", 3, GOLD);
                    dot(32, 33, 4, INK);
                    dot(32, 33, 2.1f, charm == Charm.KING ? GOLD : LILAC);
                }
                case VOID -> {
                    repeat(6, () -> stroke("M 32 30 Q 23 24 29 15", 3.2f, PEARL));
                    heart(INK);
                    stroke("M 26 30 L 30 33 M 38 30 L 34 33", 2.4f, PEARL);
                }
                case MELODY -> {
                    jewel("M 23 23 L 43 15 L 43 38 Q 41 44 34 42 Q 28 36 38 33 L 38 24 L 28 28 L 28 43 Q 22 51 16 45 Q 13 39 23 38 Z", BONE);
                    dot(18, 28, 2.5f, GOLD);
                    dot(48, 29, 2, GOLD);
                }
            }
        }

        private void heart(int color) {
            jewel("M 32 48 C -2 26 24 10 32 25 C 40 10 66 26 32 48 Z", color);
        }

        private void eye(int color) {
            jewel("M 18 32 Q 32 16 46 32 Q 32 48 18 32 Z", BONE);
            dot(32, 32, 6.5f, INK);
            dot(32, 32, 4, color);
            dot(30.5f, 30.5f, 1.7f, BONE);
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

        private static int n(StringTokenizer tokens) {
            return Integer.parseInt(tokens.nextToken());
        }
    }
}
