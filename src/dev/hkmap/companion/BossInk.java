package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Original miniature portraits. A transparent 64-unit square, with light falling from above. */
final class BossInk {
    private static final int BLACK = 0xff0a0c17, INK = 0xff212337, SLATE = 0xff505571, STEEL = 0xff8892aa,
            BONE = 0xffeef0ec, ICE = 0xffbacedd, WHITE = 0xffffffff, GOLD = 0xffffce71, HONEY = 0xffd88432,
            FLAME = 0xffff763d, BLOOD = 0xff9f2944, RED = 0xffef455c, ROSE = 0xffffb195, SKY = 0xff71cfe2,
            SEA = 0xff347e9b, LILAC = 0xffc3adf7, PLUM = 0xff725392, MINT = 0xffa0ebc9;
    private interface Portrait { void build(BossInk pen); }
    private record Layer(int pigment, Path path) {}
    private static final Map<String, List<Layer>> CACHE = new HashMap<>();
    private final List<Layer> layers = new ArrayList<>();
    private final Matrix reflection = new Matrix();
    private Path path;

    private BossInk() {
        reflection.setScale(-1, 1, 32, 32);
    }

    static boolean draw(Canvas canvas, String name) {
        List<Layer> art = artwork(name);
        if (art == null) return false;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (Layer layer : art) {
            paint.setColor(layer.pigment);
            canvas.drawPath(layer.path, paint);
        }
        return true;
    }

    // Only known, revealed portraits occupy cache space. Paths are immutable after construction.
    private static synchronized List<Layer> artwork(String name) {
        List<Layer> art = CACHE.get(name);
        if (art != null) return art;
        Portrait portrait = portrait(name);
        if (portrait == null) return null;
        BossInk pen = new BossInk();
        portrait.build(pen);
        CACHE.put(name, pen.layers);
        return pen.layers;
    }

    static boolean supports(String name) {
        return portrait(name) != null;
    }

    private static Portrait portrait(String name) {
        if (name == null) return null;
        return switch (name) {
            case "Absolute Radiance" -> p -> p.sun(true);
            case "Broken Vessel" -> p -> p.broken(false);
            case "Brooding Mawlek" -> BossInk::mawlek;
            case "Brothers Oro & Mato" -> BossInk::brothers;
            case "The Collector" -> BossInk::collector;
            case "Crystal Guardian" -> p -> p.crystal(false);
            case "Dung Defender" -> p -> p.defender(false);
            case "Elder Hu" -> BossInk::elder;
            case "Enraged Guardian" -> p -> p.crystal(true);
            case "Failed Champion" -> p -> p.armour(true);
            case "False Knight" -> p -> p.armour(false);
            case "Flukemarm" -> BossInk::fluke;
            case "Galien" -> BossInk::galien;
            case "God Tamer" -> BossInk::tamer;
            case "Gorb" -> BossInk::gorb;
            case "Great Nailsage Sly" -> BossInk::sage;
            case "Grey Prince Zote" -> p -> p.zote(true);
            case "Gruz Mother" -> BossInk::gruz;
            case "Hive Knight" -> BossInk::hive;
            case "The Hollow Knight" -> p -> p.vessel(false);
            case "Hornet Protector" -> p -> p.hornet(false);
            case "Hornet Sentinel" -> p -> p.hornet(true);
            case "Lost Kin" -> p -> p.broken(true);
            case "Mantis Lords" -> p -> p.mantis(false);
            case "Markoth" -> BossInk::markoth;
            case "Marmu" -> BossInk::marmu;
            case "Massive Moss Charger" -> BossInk::moss;
            case "Nightmare King Grimm" -> p -> p.grimm(true);
            case "No Eyes" -> BossInk::blind;
            case "Nosk" -> p -> p.nosk(false);
            case "Oblobbles" -> BossInk::pair;
            case "Paintmaster Sheo" -> BossInk::painter;
            case "Pure Vessel" -> p -> p.vessel(true);
            case "The Radiance" -> p -> p.sun(false);
            case "Sisters of Battle" -> p -> p.mantis(true);
            case "Soul Master" -> p -> p.scholar(false);
            case "Soul Tyrant" -> p -> p.scholar(true);
            case "Soul Warrior" -> BossInk::warrior;
            case "Traitor Lord" -> BossInk::traitor;
            case "Troupe Master Grimm" -> p -> p.grimm(false);
            case "Uumuu" -> BossInk::jelly;
            case "Vengefly King" -> BossInk::fly;
            case "Watcher Knights" -> BossInk::watcher;
            case "White Defender" -> p -> p.defender(true);
            case "Winged Nosk" -> p -> p.nosk(true);
            case "Xero" -> BossInk::xero;
            case "Zote the Mighty" -> p -> p.zote(false);
            default -> null;
        };
    }

    // Filled contours. 'both' reflects the last contour across the centre of the mask.
    private BossInk shape(int pigment, float x, float y) {
        path = new Path();
        layers.add(new Layer(pigment, path));
        path.moveTo(x, y);
        return this;
    }

    private BossInk line(float x, float y) {
        path.lineTo(x, y);
        return this;
    }

    private BossInk q(float a, float b, float x, float y) {
        path.quadTo(a, b, x, y);
        return this;
    }

    private void both() {
        Path copy = new Path();
        path.transform(reflection, copy);
        layers.add(new Layer(layers.get(layers.size() - 1).pigment, copy));
    }

    private BossInk oval(int pigment, float x, float y, float rx, float ry) {
        path = new Path();
        path.addOval(x - rx, y - ry, x + rx, y + ry, Path.Direction.CW);
        layers.add(new Layer(pigment, path));
        return this;
    }

    private void jewel(int pigment, int x, int y, int w, int h) {
        shape(pigment, x, y - h).line(x + w, y).line(x, y + h).line(x - w, y);
    }

    private void eyes(int pigment, int x, int y, int w, int h) {
        oval(pigment, x, y, w, h).both();
        oval(pigment == BLACK ? STEEL : WHITE, x, y - h * .4f, w * .45f, h * .26f).both();
    }

    private void glare(int pigment, int y) {
        shape(pigment, 36, y + 3).q(36, y - 1, 48, y - 6).q(47, y + 6, 36, y + 3).both();
    }

    private void mantle(int deep, int bright) {
        shape(deep, 32, 34).q(48, 35, 55, 57).line(44, 54).line(47, 61).q(38, 60, 32, 56).both();
        shape(bright, 32, 39).q(45, 40, 51, 54).q(38, 49, 32, 52).both();
    }

    private void wings(int edge, int centre) {
        shape(edge, 35, 37).q(42, 18, 61, 11).q(61, 32, 48, 40).line(60, 37)
                .q(54, 54, 37, 50).both();
        shape(centre, 40, 35).q(45, 23, 57, 17).q(55, 28, 40, 35).both();
        shape(centre, 40, 45).line(55, 40).q(49, 47, 40, 45).both();
    }

    private void sun(boolean absolute) {
        int rays = absolute ? BONE : GOLD;
        oval(absolute ? HONEY : 0xff88573d, 32, 32, 24, 24);
        oval(GOLD, 32, 32, 21, 21);
        if (absolute) {
            oval(WHITE, 32, 31, 18, 18);
            shape(GOLD, 40, 18).line(60, 4).line(51, 24).both();
            shape(GOLD, 43, 40).line(61, 55).line(42, 51).both();
        }
        wings(rays, absolute ? GOLD : HONEY);
        jewel(rays, 32, 29, 7, 28);
        shape(rays, 33, 23).line(45, 4).line(41, 27).both();
        shape(BONE, 32, 59).q(42, 54, 48, 39).line(40, 43).line(45, 28).line(32, 20).both();
        oval(INK, 32, 33, 13, 12);
        shape(INK, 31, 31).line(21, 12).line(32, 24).line(43, 12).line(36, 32);
        eyes(absolute ? WHITE : GOLD, 39, 34, 4, 6);
        jewel(absolute ? GOLD : WHITE, 32, 22, 3, 6);
    }

    private void broken(boolean dream) {
        mantle(dream ? PLUM : SLATE, dream ? LILAC : STEEL);
        shape(ICE, 17, 34).q(7, 19, 16, 4).q(14, 18, 24, 21).line(22, 16).line(29, 24);
        shape(BONE, 39, 25).q(47, 23, 49, 12).line(53, 18).line(50, 28).line(51, 37);
        oval(ICE, 32, 35, 18, 16);
        oval(BONE, 32, 33, 17, 15);
        shape(SLATE, 26, 23).line(35, 30).line(30, 32).line(33, 41).line(27, 31).line(31, 29);
        eyes(BLACK, 41, 37, 5, 7);
        int bright = dream ? GOLD : FLAME;
        oval(BLOOD, 34, 17, 14, 10);
        oval(bright, 30, 13, 9, 9);
        oval(bright, 40, 18, 7, 7);
        oval(ROSE, 27, 10, 3, 2);
        if (dream) {
            oval(FLAME, 41, 38, 3, 4).both();
            oval(GOLD, 55, 8, 3, 3).both();
            oval(FLAME, 57, 31, 4, 4).both();
        }
    }

    private void mawlek() {
        shape(ROSE, 46, 45).q(63, 29, 54, 9).q(67, 18, 58, 48).line(47, 55).both();
        oval(BLOOD, 32, 38, 22, 20);
        oval(FLAME, 32, 30, 17, 17);
        oval(GOLD, 32, 18, 8, 12);
        oval(HONEY, 32, 12, 5, 6);
        oval(INK, 32, 38, 18, 15);
        eyes(FLAME, 40, 33, 5, 4);
        oval(GOLD, 48, 38, 2, 3).both();
        shape(BONE, 32, 44).line(37, 50).line(46, 43).line(41, 57).line(32, 53).both();
        oval(GOLD, 18, 11, 3, 3);
    }

    private void brothers() {
        for (int i = 0; i < 2; i++) {
            int x = i == 0 ? 18 : 46, side = i == 0 ? -1 : 1;
            oval(i == 0 ? BLOOD : SEA, x, 42, 14, 15);
            shape(ICE, x, 30).line(x + side * 11, 5).line(x + side * 12, 31);
            oval(i == 0 ? ICE : BONE, x, 32, 12, 15);
            oval(BLACK, x - 5, 33, 3, 5);
            oval(BLACK, x + 5, 33, 3, 5);
            shape(i == 0 ? RED : SKY, x - 13, 40).line(x + 13, 43).line(x + 8, 52).line(x - 10, 49);
        }
        jewel(GOLD, 32, 14, 3, 8);
    }

    private void collector() {
        shape(SLATE, 44, 35).q(61, 24, 56, 9).q(71, 27, 45, 46).both();
        shape(STEEL, 47, 46).line(60, 33).q(58, 50, 41, 54).both();
        shape(ICE, 55, 17).line(50, 8).line(55, 11).line(56, 4).line(59, 13).line(62, 10).line(59, 18).both();
        oval(STEEL, 32, 33, 20, 25);
        oval(BLACK, 32, 34, 18, 24);
        eyes(WHITE, 41, 29, 5, 8);
        shape(LILAC, 19, 39).q(31, 48, 46, 37).q(32, 57, 19, 39);
        oval(WHITE, 33, 12, 5, 1);
    }

    private void crystal(boolean angry) {
        int lit = angry ? FLAME : 0xfff1a5f1, dark = angry ? BLOOD : PLUM;
        mantle(SLATE, STEEL);
        oval(dark, 32, 34, 22, 19);
        shape(lit, 32, 23).line(54, 10).line(55, 28).line(46, 40).line(32, 43).both();
        shape(dark, 35, 35).line(54, 10).line(47, 36).both();
        jewel(lit, 32, 21, 14, 19);
        shape(BONE, 32, 2).line(32, 23).line(20, 21);
        shape(INK, 10, 31).q(32, 43, 54, 31).q(46, 58, 32, 52).q(17, 54, 10, 31);
        if (angry) {
            glare(GOLD, 39);
            jewel(GOLD, 7, 22, 3, 11);
            jewel(GOLD, 57, 22, 3, 11);
        } else {
            oval(lit, 32, 40, 12, 3);
            oval(WHITE, 32, 40, 4, 3);
        }
    }

    private void defender(boolean dream) {
        int light = dream ? BONE : 0xffdb9162, dark = dream ? ICE : 0xff814438;
        oval(dark, 32, 39, 26, 20);
        oval(light, 32, 35, 23, 20);
        shape(light, 26, 22).line(25, 6).line(32, 11).line(39, 6).line(38, 22);
        shape(dark, 33, 18).q(51, 20, 53, 33).line(34, 30).both();
        oval(INK, 32, 38, 17, 10);
        eyes(dream ? SKY : GOLD, 41, 36, 5, 4);
        shape(dark, 32, 45).q(42, 46, 55, 38).q(47, 54, 32, 51).both();
        shape(light, 32, 45).q(40, 47, 50, 42).q(45, 49, 32, 49).both();
        oval(dream ? WHITE : GOLD, 51, 34, 2, 2).both();
        jewel(dream ? GOLD : ROSE, 32, 29, 5, 10);
        if (dream) {
            jewel(GOLD, 9, 15, 4, 9);
            jewel(GOLD, 55, 15, 4, 9);
        }
    }

    private void elder() {
        mantle(PLUM, LILAC);
        oval(GOLD, 32, 17, 28, 12);
        oval(INK, 32, 17, 25, 9);
        oval(ICE, 32, 32, 17, 19);
        oval(INK, 32, 34, 14, 13);
        shape(GOLD, 32, 27).q(53, 27, 59, 18).q(50, 33, 32, 32).both();
        eyes(MINT, 39, 36, 4, 3);
        shape(BONE, 32, 39).q(41, 44, 53, 40).q(47, 49, 36, 47).line(32, 59).both();
        jewel(PLUM, 32, 22, 4, 7);
    }

    private void armour(boolean dream) {
        int edge = dream ? GOLD : ICE, plate = dream ? PLUM : SLATE;
        mantle(plate, dream ? LILAC : STEEL);
        shape(edge, 42, 25).q(54, 15, 52, 4).q(65, 21, 49, 37).both();
        oval(plate, 32, 32, 22, 22);
        oval(edge, 32, 30, 20, 21);
        oval(plate, 32, 33, 19, 18);
        shape(BLACK, 14, 29).q(32, 34, 50, 29).line(46, 42).line(18, 42);
        if (dream) glare(FLAME, 36);
        else eyes(GOLD, 41, 36, 4, 4);
        shape(edge, 28, 10).line(36, 10).line(32, 39);
        oval(edge, 39, 46, 2, 2).both();
        if (dream) jewel(BONE, 32, 11, 6, 9);
    }

    private void fluke() {
        oval(0xff806589, 32, 33, 20, 27);
        oval(0xffc792a6, 32, 30, 17, 24);
        for (int y = 18; y <= 46; y += 14) {
            int x = y == 32 ? 48 : 43;
            oval(ROSE, x, y, 8, 8).both();
            oval(BLOOD, x, y, 5, 5).both();
            oval(BLACK, x, y, 3, 4).both();
        }
        oval(ROSE, 32, 31, 9, 13);
        oval(BLACK, 32, 31, 6, 10);
        shape(BONE, 26, 26).line(30, 33).line(32, 22).line(35, 31).line(38, 25);
    }

    private void galien() {
        shape(ICE, 12, 50).q(-2, 16, 30, 5).q(55, 0, 60, 32).q(43, 5, 22, 22).q(15, 32, 12, 50);
        mantle(SEA, SKY);
        oval(STEEL, 33, 35, 18, 18);
        oval(INK, 33, 37, 15, 14);
        eyes(MINT, 40, 38, 4, 5);
        shape(ICE, 16, 37).line(18, 17).line(31, 26).line(50, 18).line(49, 35).line(34, 30);
        shape(SEA, 18, 21).line(29, 28).line(20, 30);
        shape(SEA, 47, 22).line(36, 28).line(46, 30);
        jewel(GOLD, 32, 29, 3, 7);
    }

    private void tamer() {
        shape(RED, 16, 32).q(2, 12, 31, 4).q(54, 6, 60, 25).q(37, 15, 30, 32);
        shape(GOLD, 14, 21).q(25, 3, 44, 12).q(26, 10, 14, 21);
        mantle(BLOOD, RED);
        oval(HONEY, 30, 34, 18, 19);
        oval(GOLD, 30, 31, 17, 17);
        shape(INK, 13, 29).line(48, 25).line(44, 40).line(31, 50).line(17, 40);
        glare(WHITE, 35);
        jewel(ROSE, 30, 26, 4, 6);
    }

    private void gorb() {
        oval(SEA, 32, 52, 20, 6);
        oval(INK, 32, 52, 15, 3);
        for (int i = 0; i < 4; i++) {
            oval(SEA, 32, 42 - i * 10, 21 - i * 4, 10);
            oval(i % 2 == 0 ? SKY : MINT, 32, 40 - i * 10, 20 - i * 4, 8);
        }
        eyes(BLACK, 41, 36, 4, 6);
        jewel(WHITE, 32, 17, 3, 7);
    }

    private void sage() {
        mantle(BLOOD, RED);
        shape(ICE, 36, 20).q(43, 1, 56, 6).q(44, 8, 42, 23).both();
        oval(BONE, 32, 30, 23, 18);
        oval(STEEL, 47, 30, 11, 13).both();
        oval(BLACK, 46, 30, 9, 11).both();
        oval(ICE, 44, 26, 3, 4).both();
        shape(ICE, 29, 35).line(35, 35).line(32, 49);
        jewel(GOLD, 32, 53, 4, 5);
    }

    private void zote(boolean prince) {
        if (prince) {
            oval(GOLD, 32, 31, 27, 27);
            oval(PLUM, 32, 31, 24, 24);
        }
        mantle(prince ? LILAC : SLATE, prince ? GOLD : STEEL);
        shape(BONE, 32, 51).q(52, 49, 49, 30).line(55, 13).line(43, 19)
                .line(41, 7).line(34, 19).line(32, 18).both();
        shape(ICE, 32, 45).q(46, 42, 49, 34).q(46, 50, 32, 51).both();
        glare(BLACK, 31);
        shape(BLACK, 22, 40).q(32, 36, 42, 40).q(35, 50, 22, 40);
        shape(WHITE, 26, 39).line(32, 39).line(30, 43).line(27, 42);
        if (prince) {
            jewel(GOLD, 32, 13, 6, 11);
            oval(ROSE, 47, 37, 3, 2).both();
        } else {
            shape(STEEL, 16, 25).line(25, 12).line(19, 27);
        }
    }

    private void gruz() {
        wings(ICE, STEEL);
        oval(SLATE, 32, 35, 24, 23);
        oval(STEEL, 32, 32, 22, 21);
        oval(ICE, 32, 30, 18, 17);
        oval(BLACK, 32, 29, 13, 12);
        oval(GOLD, 32, 29, 8, 9);
        oval(INK, 32, 29, 4, 7);
        oval(WHITE, 28, 24, 3, 3);
        oval(ICE, 40, 49, 3, 2).both();
    }

    private void hive() {
        wings(GOLD, BONE);
        shape(HONEY, 32, 59).line(44, 48).line(54, 36).line(49, 17).line(32, 7).both();
        shape(GOLD, 33, 28).line(44, 7).line(43, 18).line(54, 12).line(49, 33).both();
        oval(INK, 32, 35, 16, 15);
        glare(GOLD, 34);
        shape(HONEY, 24, 44).line(40, 44).line(32, 57);
        shape(BLACK, 26, 48).line(38, 48).line(32, 52);
        jewel(BONE, 32, 19, 5, 12);
    }

    private void vessel(boolean pure) {
        mantle(pure ? STEEL : 0xff71454d, pure ? BONE : HONEY);
        shape(ICE, 32, 55).q(53, 42, 47, 27).q(54, 12, 42, 2)
                .q(46, 20, 36, 23).line(32, 22).both();
        shape(BONE, 32, 48).q(49, 39, 46, 24).q(39, 28, 32, 24).both();
        shape(BLACK, 35, 43).q(34, 32, 46, 28).q(43, 42, 35, 43).both();
        if (pure) {
            jewel(GOLD, 32, 16, 3, 12);
            jewel(BONE, 9, 29, 4, 9);
            jewel(BONE, 55, 29, 4, 9);
        } else {
            shape(BLACK, 34, 22).line(31, 27).line(36, 33).line(24, 43).line(32, 32).line(28, 26);
            oval(FLAME, 40, 36, 3, 5);
            oval(GOLD, 41, 36, 1, 3);
        }
    }

    private void hornet(boolean sentinel) {
        mantle(BLOOD, RED);
        if (sentinel) {
            jewel(ROSE, 8, 31, 5, 10);
            jewel(ROSE, 56, 31, 5, 10);
            shape(RED, 32, 51).q(42, 35, 62, 40).line(57, 44).line(61, 50).line(41, 51);
        }
        shape(ICE, 32, 50).q(56, 42, 48, 22).line(44, 19).line(32, 24).both();
        shape(WHITE, 32, 46).q(54, 40, 47, 24).line(53, 3).q(40, 22, 32, 23).both();
        if (sentinel) {
            shape(BLACK, 36, 39).q(34, 30, 47, 27).q(46, 39, 36, 39).both();
            jewel(GOLD, 32, 49, 4, 6);
        } else {
            shape(BLACK, 37, 38).q(34, 27, 43, 26).q(48, 35, 37, 38).both();
            shape(ROSE, 20, 48).q(32, 54, 45, 47).q(36, 57, 20, 48);
        }
    }

    private void mantis(boolean sisters) {
        int green = sisters ? MINT : 0xffb0b0cf;
        shape(green, 39, 45).q(53, 33, 60, 14).q(62, 42, 43, 53).both();
        shape(INK, 44, 45).line(58, 25).line(51, 44).both();
        if (sisters) {
            shape(GOLD, 43, 22).line(46, 5).line(55, 25).line(48, 37).both();
            oval(BLACK, 48, 23, 3, 5).both();
        }
        mantle(sisters ? SEA : PLUM, green);
        shape(green, 32, 52).line(46, 27).line(46, 7).line(37, 20).line(32, 14).both();
        shape(BONE, 32, 46).line(41, 24).line(32, 22).both();
        shape(INK, 35, 39).q(33, 28, 45, 24).q(44, 33, 35, 39).both();
        oval(sisters ? GOLD : MINT, 39, 30, 1.5f, 2).both();
        jewel(sisters ? GOLD : PLUM, 32, 18, 3, 15);
    }

    private void markoth() {
        wings(0xff8a7aa8, LILAC);
        oval(GOLD, 32, 31, 22, 24);
        oval(PLUM, 32, 31, 19, 21);
        shape(BONE, 32, 52).q(46, 44, 46, 23).line(32, 16).both();
        shape(LILAC, 35, 23).line(44, 3).line(45, 25).both();
        eyes(BLACK, 39, 32, 4, 7);
        jewel(GOLD, 32, 42, 3, 9);
        oval(GOLD, 50, 47, 10, 11);
        oval(PLUM, 50, 47, 7, 8);
        jewel(BONE, 50, 47, 4, 7);
    }

    private void marmu() {
        oval(0xff326c64, 32, 34, 24, 25);
        oval(MINT, 32, 32, 23, 23);
        oval(SEA, 32, 35, 18, 17);
        oval(INK, 32, 33, 16, 14);
        shape(MINT, 32, 23).q(48, 14, 44, 3).q(57, 14, 40, 25).both();
        eyes(BONE, 40, 32, 4, 6);
        shape(ROSE, 27, 39).line(37, 39).q(32, 46, 27, 39);
        oval(BONE, 49, 45, 3, 3).both();
        oval(BONE, 39, 52, 3, 2).both();
    }

    private void moss() {
        int leaf = 0xff9bc568, fern = 0xff407961;
        oval(fern, 32, 37, 26, 19);
        oval(leaf, 15, 35, 12, 12).both();
        oval(fern, 20, 23, 11, 11).both();
        oval(leaf, 33, 22, 12, 14);
        oval(fern, 32, 36, 25, 15);
        oval(INK, 32, 40, 20, 12);
        eyes(GOLD, 39, 40, 4, 5);
        oval(MINT, 48, 41, 2, 3).both();
        shape(leaf, 18, 26).q(34, 15, 48, 27).line(39, 26).line(37, 33).line(30, 28).line(20, 34);
        shape(MINT, 32, 17).q(32, 4, 46, 5).q(42, 15, 32, 17);
    }

    private void grimm(boolean king) {
        int light = king ? RED : BONE;
        mantle(king ? RED : BLOOD, king ? BLOOD : RED);
        shape(RED, 38, 36).line(61, 20).line(51, 48).line(42, 52).both();
        shape(BLACK, 32, 60).line(45, 39).line(55, 31).line(51, 48).line(46, 47).line(44, 54).both();
        shape(light, 32, 49).q(50, 37, 46, 22).line(54, 4).line(36, 15).line(32, 8).both();
        shape(BLACK, 32, 45).q(34, 25, 48, 12).line(44, 31).line(40, 29).line(32, 44).both();
        shape(king ? GOLD : RED, 36, 33).q(37, 25, 43, 21).q(44, 28, 36, 33).both();
        jewel(king ? GOLD : RED, 32, 51, 4, 7);
        if (king) jewel(ROSE, 32, 14, 5, 12);
    }

    private void blind() {
        shape(SEA, 35, 21).q(61, 16, 55, 44).line(61, 56).line(49, 52).line(46, 59).line(32, 48).both();
        shape(ICE, 32, 56).q(47, 49, 50, 23).q(49, 10, 32, 7).both();
        shape(BONE, 32, 46).q(46, 35, 47, 22).q(44, 10, 32, 9).both();
        shape(INK, 36, 22).q(43, 21, 46, 26).line(41, 40).line(40, 30).line(36, 34).both();
        shape(MINT, 39, 34).line(43, 29).line(41, 46).both();
        oval(INK, 32, 41, 3, 5);
    }

    private void nosk(boolean winged) {
        if (winged) wings(RED, BLOOD);
        else {
            shape(STEEL, 40, 28).line(56, 9).line(61, 36).line(54, 23).line(46, 40).both();
            shape(ICE, 43, 39).line(55, 30).line(60, 55).line(52, 42).line(42, 49).both();
        }
        oval(BLOOD, 32, 34, 19, 20);
        oval(FLAME, 32, 32, 14, 18);
        oval(GOLD, 41, 42, 4, 5).both();
        shape(BLACK, 25, 40).line(32, 48).line(39, 40).line(32, 59);
        int tip = winged ? 51 : 44;
        shape(BONE, 32, 37).q(45, 35, 44, 20).line(tip, 4).q(38, 18, 32, 16).both();
        eyes(BLACK, 38, 26, 4, 5);
        if (winged) jewel(RED, 32, 16, 4, 7);
    }

    private void pair() {
        for (int i = 0; i < 2; i++) {
            int x = 20 + i * 24, y = 24 + i * 16, shade = i == 0 ? LILAC : ROSE;
            oval(INK, x, y, 18, 20);
            oval(shade, x, y, 16, 18);
            oval(i == 0 ? PLUM : BLOOD, x, y, 12, 14);
            oval(BLACK, x, y, 8, 10);
            oval(GOLD, x, y, 5, 7);
            oval(WHITE, x - 2, y - 3, 2, 3);
            oval(INK, x + 12, y + 4, 2, 3);
            oval(INK, x - 12, y, 2, 3);
        }
    }

    private void painter() {
        mantle(SEA, SKY);
        shape(HONEY, 8, 58).line(47, 17).line(52, 21).line(13, 59);
        shape(RED, 45, 18).q(45, 6, 60, 4).q(58, 22, 51, 21);
        oval(ICE, 29, 31, 18, 19);
        shape(BONE, 12, 30).line(5, 8).line(21, 17).line(36, 7).line(46, 25).line(32, 29);
        oval(BLACK, 21, 31, 5, 6);
        oval(BLACK, 36, 29, 5, 6);
        shape(RED, 10, 38).line(48, 32).line(41, 49).line(29, 48);
        shape(GOLD, 13, 43).line(44, 40).line(34, 46);
        oval(SKY, 21, 19, 4, 3);
    }

    private void scholar(boolean dream) {
        if (dream) {
            oval(LILAC, 32, 29, 26, 25);
            oval(PLUM, 32, 29, 23, 22);
            oval(BONE, 53, 13, 5, 5).both();
        }
        mantle(dream ? PLUM : SLATE, dream ? LILAC : ICE);
        shape(ICE, 32, 56).q(52, 46, 51, 25).q(48, 11, 32, 11).both();
        shape(BONE, 32, 50).q(47, 40, 49, 23).q(46, 11, 32, 10).both();
        shape(INK, 32, 46).line(44, 30).line(47, 21).line(32, 27).both();
        eyes(dream ? LILAC : SKY, 39, 30, 4, 4);
        jewel(dream ? GOLD : SLATE, 32, 17, 6, 14);
        shape(STEEL, 27, 43).line(32, 54).line(37, 43).line(32, 59);
    }

    private void warrior() {
        mantle(SEA, SKY);
        shape(ICE, 32, 49).line(51, 27).line(48, 6).line(39, 18).line(32, 13).both();
        shape(INK, 32, 42).line(49, 24).line(32, 26).both();
        eyes(MINT, 40, 29, 3, 4);
        shape(WHITE, 26, 11).line(32, 3).line(38, 11).line(32, 41);
        jewel(BONE, 32, 51, 4, 7);
    }

    private void traitor() {
        shape(STEEL, 32, 59).q(65, 55, 58, 31).line(51, 41).line(42, 24).line(32, 20).both();
        shape(ICE, 32, 50).line(52, 29).line(52, 5).line(38, 16).line(32, 10).both();
        shape(SLATE, 32, 49).line(48, 25).line(32, 30).both();
        glare(FLAME, 31);
        oval(GOLD, 42, 30, 2, 2).both();
        jewel(INK, 32, 18, 6, 15);
        oval(FLAME, 47, 45, 5, 6).both();
        oval(GOLD, 53, 39, 3, 4).both();
    }

    private void jelly() {
        shape(SKY, 37, 36).q(52, 44, 40, 54).line(46, 61).q(32, 58, 40, 48).both();
        shape(MINT, 43, 35).q(62, 38, 52, 54).line(51, 42).both();
        oval(SKY, 32, 26, 27, 21);
        oval(SEA, 32, 28, 24, 18);
        oval(INK, 32, 29, 17, 15);
        oval(FLAME, 32, 30, 12, 11);
        oval(GOLD, 32, 29, 7, 7);
        oval(WHITE, 29, 26, 3, 3);
        shape(BONE, 11, 25).q(16, 6, 38, 10).q(21, 11, 11, 25);
        oval(MINT, 52, 26, 3, 5);
    }

    private void fly() {
        wings(MINT, SEA);
        oval(SLATE, 32, 35, 18, 21);
        shape(ICE, 32, 51).line(48, 34).line(49, 14).line(39, 22).line(32, 14).both();
        shape(GOLD, 24, 19).line(19, 5).line(29, 12).line(32, 3).line(36, 12).line(45, 5).line(40, 19);
        eyes(BLACK, 42, 31, 6, 9);
        shape(BONE, 32, 37).line(45, 45).line(39, 56).line(32, 44).both();
        jewel(INK, 32, 47, 4, 9);
    }

    private void watcher() {
        oval(SLATE, 32, 35, 26, 24);
        oval(STEEL, 32, 32, 24, 23);
        oval(INK, 32, 34, 22, 19);
        shape(ICE, 32, 34).q(49, 27, 55, 9).line(46, 13).line(40, 5).line(32, 11).both();
        shape(SLATE, 32, 31).line(53, 16).line(52, 28).line(32, 34).both();
        glare(FLAME, 37);
        oval(GOLD, 42, 36, 2, 2).both();
        shape(STEEL, 32, 53).line(50, 42).line(43, 55).line(32, 58).both();
        jewel(BONE, 32, 17, 4, 12);
    }

    private void xero() {
        jewel(ICE, 9, 29, 5, 23);
        jewel(ICE, 55, 29, 5, 23);
        mantle(PLUM, LILAC);
        oval(STEEL, 32, 33, 16, 20);
        oval(INK, 32, 34, 14, 16);
        shape(BONE, 32, 29).line(47, 21).line(45, 8).line(36, 15).line(32, 4).both();
        shape(ICE, 32, 31).line(46, 24).line(39, 34).line(32, 47).both();
        eyes(SKY, 40, 35, 3, 4);
        jewel(GOLD, 32, 20, 3, 10);
    }
}
