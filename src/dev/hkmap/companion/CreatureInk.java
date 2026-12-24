package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Field-guide symbols tailored to Hallownest's wildlife species. */
final class CreatureInk {
    private static final int INK = 0xff111429, SLATE = 0xff363b5a, BONE = 0xfff0effe,
            MOSS = 0xff8ece92, LEAF = 0xff497e58, ORE = 0xffed9ce0, CRYSTAL = 0xffaa4d9e,
            HONEY = 0xffffb86b, ORANGE = 0xffe8743b, STEEL = 0xffa6b8dc, BLUE = 0xff8ad4eb,
            TEAL = 0xff3b7d94, LILAC = 0xffbfa2e8, PLUM = 0xff6b4f94, ROSE = 0xffdf8ea6;
    private final Canvas c;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();

    static void draw(Canvas canvas, String name) {
        new CreatureInk(canvas).bug(name);
    }

    private CreatureInk(Canvas canvas) {
        c = canvas;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    private Paint ink(int color, float stroke) {
        p.setStyle(stroke == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(stroke);
        return p;
    }

    private void oval(float x, float y, float w, float h, int color) {
        c.drawOval(x - w, y - h, x + w, y + h, ink(color, 0));
        c.drawOval(x - w, y - h, x + w, y + h, ink(INK, 1.7f));
    }

    private void spike(float x, float y, float u, float v, float size, int color) {
        shape.rewind();
        shape.moveTo(x - size, y);
        shape.lineTo(u, v);
        shape.lineTo(x + size, y);
        shape.close();
        c.drawPath(shape, ink(color, 0));
        c.drawPath(shape, ink(INK, 1.5f));
    }

    private void wings(float y, int outer, int inner, float spread) {
        for (int i = 0; i < 2; i++) {
            c.scale(-1, 1);
            c.save();
            c.translate(7, y);
            c.rotate(spread);
            oval(5, -14, 6.5f, 13, outer);
            oval(12, -8, 4.2f, 10, inner);
            c.restore();
        }
    }

    private void legs(int count, int color, boolean spider) {
        for (int i = 0; i < 2; i++) {
            c.scale(-1, 1);
            for (int leg = 0; leg < count; leg++) {
                float x = 7 + leg * 4.8f;
                float y = 22 - leg * 4.5f;
                if (spider) {
                    c.drawLine(x - 2, 2 + leg * 2, x + 9, -4 + leg * 6, ink(color, 2.2f));
                    c.drawLine(x + 9, -4 + leg * 6, x + 6, 14 + leg * 4, ink(color, 1.8f));
                } else {
                    c.drawLine(x - 3, 8, x + 3, y, ink(color, 2.2f));
                    c.drawLine(x + 3, y, x + 6, y - 2, ink(color, 1.3f));
                }
            }
        }
    }

    private void eyes(float x, float y, float rx, float ry, int color) {
        for (int s : new int[]{-1, 1}) {
            oval(s * x, y, rx, ry, color);
        }
    }

    private void bug(String name) {
        c.save();
        c.translate(32, 32);
        switch (name) {
            case "Crawlid", "Tiktik", "Shadow Creeper" -> {
                boolean dark = name.equals("Shadow Creeper");
                boolean tiktik = name.equals("Tiktik");
                int shell = dark ? SLATE : tiktik ? 0xff7082a4 : STEEL;
                int spine = dark ? BONE : tiktik ? BONE : STEEL;
                legs(3, dark ? STEEL : BONE, false);
                for (int i = -2; i <= 2; i++) {
                    spike(i * 6.5f, -4, i * 10, -24 + Math.abs(i) * 4, 4.8f, spine);
                }
                oval(0, 5, 19, 13, shell);
                oval(0, 6, 12, 9, INK);
                eyes(5, 5, 3.2f, 3.8f, dark ? 0xffc6d8ff : BONE);
                if (tiktik) c.drawArc(-12, -3, 12, 5, 200, 140, false, ink(BONE, 1.6f));
            }
            case "Vengefly" -> {
                wings(-4, 0xffd0e6f4, STEEL, 38);
                oval(0, 4, 15, 14, SLATE);
                // Pale horned mask & snapping jaws!
                for (int s : new int[]{-1, 1}) spike(s * 6, -5, s * 14, -22, 4.5f, BONE);
                oval(0, 1, 12, 10, BONE);
                eyes(4.8f, 0, 3f, 3.8f, INK);
                spike(-5, 10, -8, 19, 3.2f, BONE);
                spike(5, 10, 8, 19, 3.2f, BONE);
            }
            case "Lifeseed" -> {
                // Glowing cyan Lifeblood scuttler!
                legs(2, BLUE, false);
                c.drawCircle(0, -1, 20, ink(0x3576dfff, 0));
                oval(0, 0, 14, 16, 0xff2f95dc);
                oval(0, -4, 10.5f, 11.5f, BLUE);
                c.drawCircle(-4, -9, 3.4f, ink(BONE, 0));
                eyes(4.5f, 4, 2.5f, 3.2f, INK);
            }
            case "Gruzzer" -> {
                wings(-6, 0xffd0e6f4, STEEL, 46);
                oval(0, 4, 19, 17, 0xff62708e);
                oval(0, 6, 15, 13, STEEL);
                oval(0, 5, 12, 9, INK);
                eyes(5, 4, 3.4f, 4f, BONE);
                for (int s : new int[]{-1, 1}) c.drawLine(s * 4, -13, s * 9, -21, ink(STEEL, 2f));
            }
            case "Aspid Hunter", "Primal Aspid" -> {
                boolean primal = name.equals("Primal Aspid");
                wings(-4, primal ? 0xfff5d8b2 : 0xffcde4f0, primal ? HONEY : STEEL, primal ? 44 : 36);
                // Glowing infected orange abdomen!
                oval(0, 8, primal ? 17 : 14, 15, ORANGE);
                oval(0, 10, primal ? 12 : 9, 10, HONEY);
                // Dark armored upper carapace & horns on Primal Aspid.
                oval(0, -4, 14, 11, SLATE);
                if (primal) {
                    for (int s : new int[]{-1, 1}) {
                        spike(s * 8, -8, s * 16, -24, 4.5f, BONE);
                        spike(s * 7, 6, s * 14, 16, 3.2f, BONE);
                    }
                    spike(0, -10, 0, -26, 4.5f, HONEY);
                }
                oval(0, -2, 11, 8, INK);
                eyes(4.8f, -2, 3f, 3.4f, primal ? HONEY : BONE);
            }
            case "Mosscreep", "Moss Charger", "Mossfly" -> {
                if (name.equals("Mossfly")) wings(-6, 0xffd8f0d8, MOSS, 40);
                else legs(3, LEAF, false);
                oval(0, 7, 17, 12, LEAF);
                for (int i = -2; i <= 2; i++) {
                    oval(i * 7.5f, Math.abs(i) * 3.5f - 8, 8.5f, 9.5f, i % 2 == 0 ? MOSS : LEAF);
                }
                if (name.equals("Moss Charger")) spike(0, -10, 3, -27, 6.5f, BONE);
                oval(0, 6, 12, 8.5f, INK);
                eyes(4.8f, 6, 2.9f, 3.5f, name.equals("Moss Charger") ? HONEY : BONE);
            }
            case "Fool Eater" -> {
                // Leafy snapping venus-trap jaws with sharp ivory teeth!
                oval(0, 14, 18, 9, LEAF);
                for (int s : new int[]{-1, 1}) {
                    shape.rewind();
                    shape.moveTo(0, 12);
                    shape.quadTo(s * 22, 6, s * 18, -22);
                    shape.quadTo(s * 6, -12, 0, 4);
                    shape.close();
                    c.drawPath(shape, ink(MOSS, 0));
                    c.drawPath(shape, ink(INK, 1.8f));
                    spike(s * 10, -8, s * 3, -12, 3.2f, BONE);
                    spike(s * 11, 0, s * 4, -2, 3f, BONE);
                }
                eyes(4.5f, 11, 2.2f, 2.6f, HONEY);
            }
            case "Squit" -> {
                // Sleek mossy mosquito with long needle proboscis!
                wings(-4, 0xffd6f0da, MOSS, 44);
                oval(0, 0, 14, 11, LEAF);
                oval(0, -2, 11, 8, MOSS);
                // Long sharp proboscis pointing down.
                spike(0, 6, 0, 26, 3.4f, BONE);
                oval(0, 0, 9.5f, 7, INK);
                eyes(4, -1, 2.8f, 3.4f, BONE);
            }
            case "Ooma", "Uoma" -> {
                boolean big = name.equals("Ooma");
                // Translucent Fog Canyon jellyfish with glowing orange core & trailing tentacles!
                for (int i = -2; i <= 2; i++) {
                    shape.rewind();
                    shape.moveTo(i * 5.5f, 6);
                    shape.quadTo(i * 7 - 3, 15, i * 6 + 2, 24 - Math.abs(i) * 2);
                    c.drawPath(shape, ink(LILAC, big ? 2.6f : 2f));
                }
                oval(0, -5, big ? 22 : 17, big ? 17 : 14, PLUM);
                oval(0, -7, big ? 19 : 14.5f, big ? 14 : 11.5f, LILAC);
                oval(0, -6, big ? 11 : 7.5f, big ? 9 : 6.5f, big ? ORANGE : BLUE);
                oval(0, -6, big ? 6 : 4, big ? 5 : 3.5f, big ? HONEY : BONE);
                c.drawArc(-14, -17, 10, 0, 200, 75, false, ink(BONE, 1.8f));
            }
            case "Fungoon", "Shrumal Warrior" -> {
                boolean warrior = name.equals("Shrumal Warrior");
                if (warrior) {
                    legs(2, BONE, false);
                    oval(0, 10, 13, 11, BONE);
                    // Wide mushroom-warrior cap + glaring eyes beneath.
                    oval(0, -8, 22, 12, PLUM);
                    oval(0, -10, 19, 9.5f, LILAC);
                    oval(-8, -12, 4, 2.5f, BONE);
                    oval(9, -10, 3, 2, BONE);
                    oval(0, 5, 11, 7.5f, INK);
                    eyes(4.5f, 5, 2.8f, 3.2f, HONEY);
                } else {
                    // Floating balloon Fungoon with spore vents underneath!
                    oval(0, -4, 20, 18, PLUM);
                    oval(0, -6, 17.5f, 15, LILAC);
                    oval(-6, -13, 4.5f, 3, BONE);
                    oval(7, -9, 3.2f, 2.2f, BONE);
                    oval(0, 11, 9, 7, SLATE);
                    eyes(4.5f, 1, 2.6f, 3.2f, INK);
                    for (int x : new int[]{-5, 0, 5}) c.drawCircle(x, 22, 2.1f, ink(HONEY, 0));
                }
            }
            case "Mantis Youth", "Mantis Petra" -> {
                boolean petra = name.equals("Mantis Petra");
                wings(-4, petra ? MOSS : 0xffc6d6e8, petra ? LEAF : STEEL, petra ? 46 : 36);
                // Sleek mantis scythe forelegs & elongated triangular mantis mask!
                for (int s : new int[]{-1, 1}) {
                    spike(s * 12, 10, s * 22, -4, 4, petra ? MOSS : BONE);
                    spike(s * 5, -10, s * 10, -26, 3.5f, petra ? MOSS : STEEL);
                }
                oval(0, 6, 11, 13, petra ? LEAF : SLATE);
                shape.rewind();
                shape.moveTo(0, 12); shape.lineTo(13, -6); shape.lineTo(0, -16); shape.lineTo(-13, -6); shape.close();
                c.drawPath(shape, ink(BONE, 0)); c.drawPath(shape, ink(INK, 1.8f));
                eyes(5, -4, 2.8f, 3.6f, INK);
            }
            case "Husk Guard", "Husk Sentry", "Husk Dandy", "Lance Sentry", "Winged Sentry",
                 "Soul Twister", "Husk Miner", "Entombed Husk", "Leaping Husk", "Husk Hornhead", "Spiny Husk" -> {
                boolean winged = name.equals("Lance Sentry") || name.equals("Winged Sentry");
                if (winged) wings(-4, 0xffd0e4f6, STEEL, 40);
                else legs(2, STEEL, false);
                int cloak = switch (name) {
                    case "Soul Twister" -> PLUM;
                    case "Husk Miner" -> CRYSTAL;
                    case "Spiny Husk" -> LEAF;
                    case "Husk Dandy" -> 0xff625884;
                    default -> SLATE;
                };
                oval(0, 9, name.equals("Husk Guard") ? 20 : 15, 13, cloak);
                if (name.equals("Husk Guard")) {
                    // Giant club on the left & horned heavy guard helm!
                    oval(-18, 4, 7, 17, 0xff75829c);
                    for (int s : new int[]{-1, 1}) spike(s * 8, -11, s * 14, -25, 4.5f, STEEL);
                } else if (name.equals("Lance Sentry")) {
                    spike(17, 14, 21, -24, 3.2f, BONE);
                } else if (name.equals("Winged Sentry") || name.equals("Husk Sentry")) {
                    spike(0, -12, 0, -27, 5, STEEL);
                    // Gleaming City of Tears nail-sword held at the side.
                    spike(17, 13, 21, -16, 3.2f, BONE);
                    c.drawLine(13, 13, 21, 13, ink(STEEL, 2.2f));
                } else if (name.equals("Husk Hornhead")) {
                    spike(2, -11, 9, -28, 6.2f, BONE);
                } else if (name.equals("Spiny Husk")) {
                    for (int i = -2; i <= 2; i++) spike(i * 6, -8, i * 11, -25 + Math.abs(i) * 4, 4, MOSS);
                } else if (name.equals("Soul Twister")) {
                    // Tall pointed Sanctum cowl & glowing Soul orb!
                    spike(0, -10, 0, -28, 12, PLUM);
                    oval(17, 10, 6, 6, BLUE);
                    c.drawCircle(17, 10, 3, ink(BONE, 0));
                }
                int helm = name.equals("Soul Twister") ? LILAC : name.equals("Husk Miner") ? ORE
                        : name.equals("Spiny Husk") ? MOSS : name.equals("Entombed Husk") ? BONE : STEEL;
                oval(0, -6, 15.5f, 11.5f, helm);
                if (name.equals("Husk Miner")) {
                    // Glowing golden miner's helmet lamp!
                    oval(0, -14, 6.5f, 5.5f, HONEY);
                    c.drawCircle(0, -14, 2.8f, ink(BONE, 0));
                } else if (name.equals("Entombed Husk")) {
                    // Mummy bandage wraps across the head.
                    c.drawLine(-13, -10, 13, -6, ink(INK, 1.6f));
                    c.drawLine(-14, -4, 14, -8, ink(INK, 1.6f));
                } else if (name.equals("Husk Dandy")) {
                    // Aristocratic curled hat crest.
                    oval(-9, -15, 7, 5, BONE);
                    oval(9, -15, 7, 5, BONE);
                    oval(0, -17, 8, 6, BONE);
                }
                oval(0, 1, 11.5f, 8.5f, INK);
                int eyeColor = name.equals("Soul Twister") ? BLUE
                        : (name.equals("Entombed Husk") || name.equals("Leaping Husk")) ? HONEY : BONE;
                eyes(4.8f, 1, 3f, 3.6f, eyeColor);
            }
            case "Pilflip" -> {
                legs(3, BLUE, false);
                oval(0, 2, 18, 13, TEAL);
                oval(0, -5, 16, 10, BLUE);
                c.drawLine(-15, -2, 15, -2, ink(INK, 2f));
                oval(0, 6, 11, 7.5f, INK);
                eyes(4.5f, 6, 2.8f, 3.2f, BONE);
            }
            case "Hwurmp" -> {
                // Spiky inflated round Waterways puffer!
                for (int i = 0; i < 8; i++) {
                    c.save(); c.rotate(i * 45);
                    spike(0, -16, 0, -25, 4, BLUE);
                    c.restore();
                }
                oval(0, 0, 18, 18, TEAL);
                oval(0, -2, 15, 14, BLUE);
                oval(0, 2, 9, 7, INK);
                eyes(3.6f, 2, 2.2f, 2.6f, BONE);
            }
            case "Flukemon", "Flukefey" -> {
                boolean fey = name.equals("Flukefey");
                if (fey) wings(-4, 0xffd0e6f4, BLUE, 42);
                else legs(2, TEAL, false);
                oval(0, 2, fey ? 14 : 16, 17, TEAL);
                oval(0, 0, fey ? 11 : 13, 14, ROSE);
                // Vertical toothy fluke maw!
                oval(0, 2, 5.5f, 10.5f, INK);
                for (int y : new int[]{-3, 2, 7}) {
                    c.drawCircle(-3, y, 1.4f, ink(BONE, 0));
                    c.drawCircle(3, y, 1.4f, ink(BONE, 0));
                }
            }
            case "Glimback", "Crystal Crawler", "Crystal Hunter", "Shardmite" -> {
                boolean hunter = name.equals("Crystal Hunter");
                boolean mite = name.equals("Shardmite");
                if (hunter) wings(-2, ORE, CRYSTAL, 44);
                else legs(3, STEEL, false);
                if (mite) {
                    // Bristling fan of five thin pink Crystal Peak needles around curved shell!
                    for (int i = -2; i <= 2; i++) {
                        spike(i * 6.2f, -2, i * 11, -24 + Math.abs(i) * 4, 3.4f, i % 2 == 0 ? ORE : CRYSTAL);
                    }
                    oval(0, 7, 16, 11, 0xff4c4668);
                } else {
                    // Jagged broad pink Crystal Peak crystals sprouting from shell!
                    for (int i = -1; i <= 1; i++) {
                        spike(i * 9, -4, i * 16, -27 + Math.abs(i) * 7, 7, i == 0 ? ORE : CRYSTAL);
                        c.drawLine(i * 9, -6, i * 14, -20 + Math.abs(i) * 5, ink(BONE, 1.4f));
                    }
                    oval(0, 7, hunter ? 13 : 18, 12, SLATE);
                    if (name.equals("Crystal Crawler")) {
                        // Glowing laser beacon glint!
                        c.drawCircle(0, -19, 3.6f, ink(BONE, 0));
                    }
                }
                oval(0, 7, 11, 8, INK);
                eyes(4.6f, 7, 2.8f, 3.4f, ORE);
            }
            case "Belfly", "Boofly" -> {
                boolean bel = name.equals("Belfly");
                wings(-6, bel ? 0xff464c6e : 0xffe4e8f4, bel ? ORANGE : STEEL, bel ? 48 : 34);
                oval(0, 4, bel ? 14 : 20, bel ? 16 : 16, bel ? SLATE : 0xff706a78);
                oval(0, bel ? 9 : 4, bel ? 11 : 16, bel ? 10 : 12, HONEY);
                oval(0, bel ? -3 : 4, 10, 8, INK);
                eyes(4.4f, bel ? -3 : 4, 2.8f, 3.4f, bel ? ORANGE : BONE);
            }
            case "Dirtcarver" -> {
                // Segmented Deepnest burrowing centipede jaws!
                for (int i = 2; i >= 0; i--) {
                    oval(0, 14 - i * 9, 15 - i * 1.5f, 8, i % 2 == 0 ? STEEL : BONE);
                }
                spike(-7, -10, -14, -25, 4.2f, BONE);
                spike(7, -10, 14, -25, 4.2f, BONE);
                oval(0, -5, 11, 8, INK);
                eyes(4.5f, -5, 2.6f, 3.2f, HONEY);
            }
            case "Deepling", "Deephunter", "Stalking Devout" -> {
                legs(3, BONE, true);
                if (name.equals("Stalking Devout")) {
                    // Iconic huge split ivory armored face-mask with glowing eyes & hidden maw!
                    oval(0, 2, 18, 19, SLATE);
                    for (int s : new int[]{-1, 1}) {
                        shape.rewind();
                        shape.moveTo(s * 2, -16);
                        shape.cubicTo(s * 19, -16, s * 20, 14, s * 3, 20);
                        shape.lineTo(s * 2, -16);
                        shape.close();
                        c.drawPath(shape, ink(BONE, 0)); c.drawPath(shape, ink(INK, 1.8f));
                    }
                    c.drawLine(0, -16, 0, 20, ink(INK, 2.8f));
                    eyes(8, -2, 3.2f, 4.2f, HONEY);
                } else {
                    boolean hunter = name.equals("Deephunter");
                    oval(0, 4, hunter ? 16 : 13, hunter ? 15 : 12, SLATE);
                    oval(0, 0, hunter ? 13 : 10, hunter ? 11 : 9, INK);
                    eyes(4.6f, -1, 2.6f, 3.2f, hunter ? HONEY : BONE);
                    if (hunter) eyes(7.5f, -6, 1.8f, 2f, HONEY);
                }
            }
            case "Mawlurk", "Lesser Mawlek" -> {
                boolean lesser = name.equals("Lesser Mawlek");
                if (lesser) {
                    for (int s : new int[]{-1, 1}) spike(s * 16, 8, s * 24, -18, 5, ROSE);
                } else {
                    // Arching orange infection droplets sprayed upward by the Mawlurk turret!
                    oval(-10, -17, 3.2f, 3.2f, HONEY);
                    oval(0, -21, 4f, 4f, ORANGE);
                    oval(10, -17, 3.2f, 3.2f, HONEY);
                }
                oval(0, 6, 20, 16, ORANGE);
                oval(0, 2, 16, 13, HONEY);
                oval(0, 4, 13, 10, INK);
                eyes(5.5f, 0, 2.8f, 3.2f, HONEY);
                // Fangs along the jaw!
                for (int x : new int[]{-6, 0, 6}) spike(x, 12, x, 6, 2.4f, BONE);
            }
            case "Hopper", "Great Hopper", "Loodle" -> {
                boolean great = name.equals("Great Hopper");
                boolean loodle = name.equals("Loodle");
                int body = loodle ? MOSS : great ? STEEL : 0xff808ea8;
                // Tall bent springy hind legs!
                for (int s : new int[]{-1, 1}) {
                    c.drawLine(s * 8, 8, s * 22, -8, ink(body, 3.2f));
                    c.drawLine(s * 22, -8, s * 18, 22, ink(body, 2.6f));
                }
                if (great) {
                    for (int i = -1; i <= 1; i++) spike(i * 7, -8, i * 10, -25, 4.5f, BONE);
                } else if (loodle) {
                    for (int s : new int[]{-1, 1}) c.drawArc(s * 10 - 6, -24, s * 10 + 6, -10, 0, 220, false, ink(BONE, 2.4f));
                } else {
                    for (int s : new int[]{-1, 1}) c.drawLine(s * 5, -9, s * 11, -24, ink(BONE, 2f));
                }
                oval(0, 3, great ? 16 : 13, great ? 15 : 13, body);
                oval(0, 4, 10, 8, INK);
                eyes(4.2f, 4, 2.6f, 3.2f, BONE);
            }
            default -> {
                legs(3, STEEL, false);
                oval(0, 4, 16, 14, SLATE);
                oval(0, 2, 11, 8, INK);
                eyes(4.6f, 2, 3f, 3.6f, BONE);
            }
        }
        c.restore();
    }
}
