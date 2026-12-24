package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Miniatures drawn on a 64-unit square, with the origin moved to the center. */
final class ItemInk {
    private static final int IVORY = 0xfffff5d7, GOLD = 0xffe6aa59, DARK = 0xff161a2c,
            ICE = 0xffafeffc, STEEL = 0xff8ba4c4, ROSE = 0xffff8cad, MOSS = 0xffaeda82,
            SAND = 0xffbf8153, LILAC = 0xffc09bee, WHITE = 0xfffaf8ff, VOID = 0xff191529;
    private final Canvas c;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    ItemInk(Canvas canvas) {
        c = canvas;
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    private Paint fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        return p;
    }

    private Paint pen(int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        return p;
    }

    private void stone(int face, int edge, float... xy) {
        Path path = new Path();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i+1]);
        path.close();
        if (face != 0) c.drawPath(path, fill(face));
        if (edge != 0) c.drawPath(path, pen(edge, 1.8f));
    }

    private void bead(float x, float y, float r, int color) {
        c.drawCircle(x, y, r, fill(color));
        c.drawCircle(x - r*.3f, y - r*.36f, r*.28f, fill(0xcaffffff));
    }

    private void spark(float x, float y, float r, int color) {
        stone(color, 0, x, y - r * 1.4f, x + r * .45f, y - r * .45f, x + r * 1.4f, y,
                x + r * .45f, y + r * .45f, x, y + r * 1.4f, x - r * .45f, y + r * .45f,
                x - r * 1.4f, y, x - r * .45f, y - r * .45f);
    }

    void draw(String item) {
        c.save();
        c.translate(32, 32);
        switch (item) {
            case "Pale Ore", "Crystal Heart" -> crystalCluster(item.equals("Crystal Heart"));
            case "Rancid Eggs" -> rancidEgg();
            case "Arcane Egg" -> arcaneEgg();
            case "Mask Shards" -> maskShard();
            case "Vessel Fragments" -> vesselFragment();
            case "Simple Keys", "Shopkeeper's Key", "Elegant Key", "Love Key" -> key(item);
            case "City Crest" -> cityCrest();
            case "King's Brand" -> kingsBrand();
            case "King's Idol" -> kingsIdol();
            case "Hallownest Seal" -> hallownestSeal();
            case "Hunter's Mark" -> huntersMark();
            case "Lumafly Lantern" -> lantern();
            case "Tram Pass" -> tramPass();
            case "Hunter's Journal", "Wanderer's Journal" -> journalBook(item.startsWith("Hunter"));
            case "Delicate Flower" -> delicateFlower();
            case "Salubra's Blessing" -> salubraBlessing();
            case "Map", "Collector's Map" -> foldedMap(item.startsWith("Collector"));
            case "Quill" -> quill();
            case "Mothwing Cloak", "Shade Cloak" -> cloak(item.startsWith("Shade"));
            case "Mantis Claw" -> mantisClaw();
            case "Monarch Wings" -> monarchWings();
            case "Isma's Tear" -> ismasTear();
            case "Focus" -> focus();
            case "Dreamgate" -> dreamgate();
            case "Dream Nail", "Awoken Dream Nail" -> dreamNail(item.startsWith("Awoken"));
            case "Dash Slash", "Great Slash", "Cyclone Slash" -> nailArt(item);
            case "Vengeful Spirit", "Shade Soul" -> spiritSpell(item.equals("Shade Soul"));
            case "Desolate Dive", "Descending Dark" -> diveSpell(item.equals("Descending Dark"));
            case "Howling Wraiths", "Abyss Shriek" -> wraithSpell(item.equals("Abyss Shriek"));
            default -> pin(item);
        }
        c.restore();
    }

    private void crystalCluster(boolean pink) {
        int mid = pink ? 0xffd668c5 : 0xff9db4d2;
        int deep = pink ? 0xff6f2775 : 0xff495c7c;
        int bright = pink ? 0xffffc2f4 : 0xfff0f6ff;
        // Rocky mineral base cradle.
        stone(0xff2c3046, DARK, -17, 16, -12, 8, 12, 8, 17, 16, 10, 24, -10, 24);
        stone(0x66586484, 0, -12, 10, 0, 14, 12, 10, 14, 16, -14, 16);
        // Three faceted crystals radiating upward.
        float[][] shards = {{-40, .86f, .74f}, {42, .84f, .72f}, {0, 1f, 1f}};
        for (float[] s : shards) {
            c.save();
            c.rotate(s[0], 0, 14);
            c.scale(s[1], s[2], 0, 14);
            stone(DARK, DARK, -12, 10, -10, -14, 0, -28, 10, -14, 12, 10, 0, 21);
            stone(mid, bright, -10.5f, 9.5f, -9, -13.5f, 0, -26.5f, 9, -13.5f, 10.5f, 9.5f, 0, 19.5f);
            // Bright left facet & shadowed right facet.
            stone(bright, 0, -9, -13.5f, 0, -26.5f, 1.5f, -9, -2, 18, -10.5f, 9.5f);
            stone(deep, 0, 1.5f, -9, 9, -13.5f, 10.5f, 9.5f, 0, 19.5f);
            // Crisp specular facet ridge lines.
            c.drawLine(0, -26, 1.5f, -9, pen(WHITE, 1.4f));
            c.drawLine(-8.5f, -13, 1.5f, -9, pen(WHITE, 1.2f));
            c.drawLine(1.5f, -9, 0, 18.5f, pen(0x99ffffff, 1.1f));
            c.restore();
        }
        spark(-14, -18, 3.2f, WHITE);
        spark(17, -14, 2.4f, bright);
        if (pink) bead(0, 1, 4.2f, WHITE);
    }

    private void rancidEgg() {
        Path shell = new Path();
        shell.moveTo(0, -24);
        shell.cubicTo(13, -24, 21, -2, 18, 12);
        shell.cubicTo(14, 28, -15, 28, -19, 11);
        shell.cubicTo(-21, -3, -12, -24, 0, -24);
        shell.close();
        c.drawPath(shell, pen(DARK, 4.5f));
        c.drawPath(shell, fill(0xff6b6539));
        // Shaded lower belly & sickly ochre sheen.
        c.drawOval(-16, -19, 14, 18, fill(0xff898249));
        c.drawOval(-13, -20, 7, 6, fill(0xffb4b267));
        // Organic bulbous pustules / spores on the egg surface.
        bead(-6, 11, 7.2f, 0xffa7ae63);
        c.drawCircle(-6, 11, 7.2f, pen(0xff4a4927, 1.3f));
        bead(8, 5, 5.2f, 0xffd5c872);
        c.drawCircle(8, 5, 5.2f, pen(0xff524d29, 1.2f));
        bead(-1, -7, 4.6f, 0xffc7bd69);
        c.drawCircle(-1, -7, 4.6f, pen(0xff4e4a28, 1.1f));
        c.drawCircle(-10, -1, 2.5f, fill(0xff54522d));
        c.drawCircle(7, -11, 2.2f, fill(0xff54522d));
        c.drawArc(-16, -21, 15, 22, 140, 75, false, pen(0xaafff6cf, 1.8f));
        c.drawPath(shell, pen(0xffdcd180, 2.1f));
    }

    private void arcaneEgg() {
        Path shell = new Path();
        shell.moveTo(0, -25);
        shell.cubicTo(14, -24, 21, -2, 18, 13);
        shell.cubicTo(14, 28, -14, 28, -18, 13);
        shell.cubicTo(-21, -2, -14, -24, 0, -25);
        shell.close();
        c.drawPath(shell, pen(0xff0b0c18, 4.5f));
        c.drawPath(shell, fill(0xff231d38));
        // Overlapping ancient void carapace bands.
        for (int y = -12; y <= 14; y += 8) {
            c.drawArc(-18, y - 7, 18, y + 7, 12, 156, false, pen(0xff67558e, 1.7f));
        }
        c.drawOval(-13, -18, 13, 18, pen(0x88b998ea, 1.2f));
        // Ancient glowing central void eye-diamond.
        stone(0xff120e22, LILAC, 0, -15, 9.5f, 1, 0, 17, -9.5f, 1);
        stone(0xff4a3970, 0, 0, -10, 5.5f, 1, 0, 12, -5.5f, 1);
        bead(0, 1, 3.6f, WHITE);
        c.drawPath(shell, pen(LILAC, 2.2f));
    }

    private void maskShard() {
        // Authentic quarter piece of a porcelain Mask with eye cutout and fractured inner edge.
        Path chip = new Path();
        chip.moveTo(-16, -23);
        chip.cubicTo(6, -24, 21, -13, 21, 4);
        chip.cubicTo(21, 16, 10, 24, -4, 26);
        chip.lineTo(-2, 16);
        chip.lineTo(-10, 12);
        chip.lineTo(-5, 4);
        chip.lineTo(-16, -1);
        chip.lineTo(-10, -10);
        chip.lineTo(-18, -16);
        chip.close();
        c.drawPath(chip, pen(DARK, 4.2f));
        c.drawPath(chip, fill(IVORY));
        // Subtle porcelain bevel & fractured thickness edge.
        c.drawArc(-14, -20, 18, 20, -75, 115, false, pen(WHITE, 2f));
        c.drawLine(-10, 12, -5, 4, pen(0xffb2a692, 1.6f));
        c.drawLine(-16, -1, -10, -10, pen(0xffb2a692, 1.6f));
        // Hollow curved mask eye socket.
        c.save();
        c.translate(5.5f, -3);
        c.rotate(10);
        c.drawOval(-5.6f, -8.2f, 5.6f, 8.2f, fill(DARK));
        c.drawArc(-4.2f, -6.5f, 4.2f, 6.5f, 20, 85, false, pen(0x667884a4, 1.2f));
        c.restore();
        // Cheek crease line.
        c.drawLine(7, 11, 12, 16, pen(0xff9c958a, 1.5f));
        c.drawPath(chip, pen(WHITE, 1.5f));
    }

    private void vesselFragment() {
        // Authentic curved third of a shattered Soul Vessel orb with glowing cyan rim.
        Path shard = new Path();
        shard.moveTo(-12, -23);
        shard.cubicTo(10, -24, 23, -11, 22, 6);
        shard.cubicTo(21, 17, 11, 25, -4, 25);
        shard.lineTo(1, 15);
        shard.lineTo(-8, 10);
        shard.lineTo(-2, 1);
        shard.lineTo(-12, -5);
        shard.lineTo(-7, -14);
        shard.close();
        c.drawPath(shard, pen(DARK, 4.2f));
        c.drawPath(shard, fill(0xffc9d6e8));
        // Sculpted curved dark vessel interior cavity.
        c.drawArc(-24, -18, 16, 19, -58, 126, false, pen(DARK, 6.2f));
        c.drawArc(-22, -16, 14, 17, -54, 118, false, pen(0xff526888, 2.4f));
        c.drawArc(-25, -17, 12, 16, -50, 112, false, pen(ICE, 2.4f));
        // Outer silver horn-ridge highlight.
        c.drawArc(-12, -21, 20, 21, -72, 120, false, pen(WHITE, 1.8f));
        c.drawPath(shard, pen(WHITE, 1.4f));
    }

    private void cityCrest() {
        // Bronze-gold Hallownest City Crest shield plaque with Pale King crown relief.
        stone(DARK, DARK, -22, -20, 22, -20, 22, 8, 0, 27, -22, 8);
        stone(0xff6b4137, GOLD, -20, -18, 20, -18, 20, 7.5f, 0, 24.5f, -20, 7.5f);
        stone(0xff8c5a47, 0xaaebd4a4, -16, -14.5f, 16, -14.5f, 16, 5.5f, 0, 19.5f, -16, 5.5f);
        // Corner rivets.
        for (int x : new int[]{-15, 15}) bead(x, -13, 1.6f, GOLD);
        c.save();
        c.translate(0, 1);
        c.scale(.64f, .64f);
        hallownestCrown(GOLD, IVORY);
        c.restore();
    }

    private void kingsBrand() {
        c.save();
        c.scale(1.06f, 1.06f);
        hallownestCrown(0xff9bb1ce, WHITE);
        c.restore();
    }

    private void hallownestCrown(int body, int rim) {
        // Iconic 5-pronged Hallownest Wyrm crown emblem.
        stone(DARK, DARK, -23, -17, -10, -5, -7, -21, -2, -8, 0, -25, 2, -8, 7, -21, 10, -5, 23, -17, 15, 8, 0, 22, -15, 8);
        stone(body, rim, -21.5f, -15.5f, -9.5f, -4.5f, -6.5f, -19.5f, -2, -7.5f, 0, -23.5f,
                2, -7.5f, 6.5f, -19.5f, 9.5f, -4.5f, 21.5f, -15.5f, 14, 7.5f, 0, 20.5f, -14, 7.5f);
        // Faceted inner highlight.
        stone(0x45ffffff, 0, 0, -23, 2, -7.5f, 0, 20, -14, 7.5f, -21, -15, -9.5f, -4.5f, -6.5f, -19.5f, -2, -7.5f);
        stone(DARK, rim, -6.5f, 1, 0, -9.5f, 6.5f, 1, 0, 13);
        bead(0, 1, 2.8f, WHITE);
    }

    private void kingsIdol() {
        // Carved golden Pale King statuette atop a stepped draped pedestal.
        stone(DARK, DARK, -18, 26, -13, 7, 13, 7, 18, 26);
        stone(0xffa66b3c, GOLD, -16.5f, 25, -12, 8, 12, 8, 16.5f, 25);
        stone(0xffd49652, 0, -11, 9, 0, 13, 11, 9, 13, 24, -13, 24);
        c.drawLine(-15, 21, 15, 21, pen(GOLD, 1.5f));
        c.drawLine(0, 12, 0, 23, pen(0xff6b3f20, 1.4f));
        // Pale King crowned head bust.
        c.save();
        c.translate(0, -6);
        c.scale(.78f, .78f);
        hallownestCrown(GOLD, IVORY);
        c.restore();
    }

    private void hallownestSeal() {
        c.drawCircle(0, 0, 25, fill(DARK));
        c.drawCircle(0, 0, 23.2f, fill(0xff425270));
        c.drawCircle(0, 0, 22.4f, pen(ICE, 2.2f));
        c.drawCircle(0, 0, 18.2f, pen(0x88161d30, 1.8f));
        c.drawCircle(0, 0, 17, pen(0x70d8f2ff, 1f));
        // Beaded coin rim dots.
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            c.drawCircle((float) Math.cos(a) * 20.2f, (float) Math.sin(a) * 20.2f, 1.1f, fill(IVORY));
        }
        c.save();
        c.scale(.64f, .64f);
        hallownestCrown(0xff9bb6d6, WHITE);
        c.restore();
    }

    private void huntersMark() {
        // The Hunter's jagged mossy-black spined crest with six glowing pale eyes.
        for (int i = 0; i < 8; i++) {
            c.save();
            c.rotate(i * 45);
            stone(DARK, 0, -5, -11, 0, -27.5f, 5, -11);
            stone(i % 2 == 0 ? MOSS : 0xff628c64, 0, -3.2f, -12, 0, -25.5f, 3.2f, -12);
            c.restore();
        }
        c.drawCircle(0, 0, 15.5f, fill(DARK));
        c.drawCircle(0, 0, 14.2f, pen(MOSS, 1.8f));
        // Six glowing Hunter eyes in three pairs.
        float[][] eyes = {{-5.5f, -5.5f}, {5.5f, -5.5f}, {-6.5f, .5f}, {6.5f, .5f}, {-4.2f, 6.2f}, {4.2f, 6.2f}};
        for (float[] e : eyes) {
            c.drawOval(e[0] - 2.2f, e[1] - 1.5f, e[0] + 2.2f, e[1] + 1.5f, fill(WHITE));
        }
    }

    private void lantern() {
        // Carrying handle ring.
        c.drawCircle(0, -21, 5.5f, pen(DARK, 4.8f));
        c.drawCircle(0, -21, 5.5f, pen(GOLD, 2.5f));
        // Glowing glass globe filled with warm lumafly light.
        c.drawOval(-16, -13, 16, 19, fill(DARK));
        c.drawOval(-14.2f, -11.8f, 14.2f, 17.5f, fill(0xfffde6b0));
        c.drawOval(-10.5f, -8.5f, 10.5f, 14, fill(WHITE));
        // Tiny glowing Lumaflies fluttering inside the lantern!
        c.drawOval(-6.5f, -2.5f, -.5f, 1.2f, fill(0xaa8fe6ff));
        c.drawOval(.5f, -2.5f, 6.5f, 1.2f, fill(0xaa8fe6ff));
        bead(0, 0, 3.4f, GOLD);
        bead(0, 0, 1.8f, WHITE);
        bead(-5, 7, 2f, 0xffffeb98);
        bead(6, 5, 1.8f, 0xffffeb98);
        // Wrought-brass cage ribs.
        c.drawOval(-14.5f, -12, 14.5f, 17.8f, pen(SAND, 2.4f));
        c.drawOval(-7.2f, -12.5f, 7.2f, 17.8f, pen(GOLD, 1.7f));
        // Domed brass hood & base pedestal.
        stone(DARK, DARK, -18, -10, -9, -19.5f, 9, -19.5f, 18, -10);
        stone(GOLD, IVORY, -16.5f, -10.5f, -8, -18.5f, 8, -18.5f, 16.5f, -10.5f);
        stone(DARK, DARK, -16, 16, 16, 16, 12, 24.5f, -12, 24.5f);
        stone(SAND, GOLD, -14.5f, 17, 14.5f, 17, 10.8f, 23.2f, -10.8f, 23.2f);
    }

    private void tramPass() {
        c.rotate(-20);
        c.drawRoundRect(-25, -17.5f, 25, 17.5f, 5.5f, 5.5f, fill(DARK));
        c.drawRoundRect(-23.5f, -16, 23.5f, 16, 4.5f, 4.5f, fill(0xff38596e));
        c.drawRoundRect(-23.5f, -16, 23.5f, 16, 4.5f, 4.5f, pen(GOLD, 2f));
        c.drawRoundRect(-20.5f, -13, 20.5f, 13, 3, 3, pen(0x55efd49d, 1f));
        // Left ticket stub divider & punch notch.
        c.drawLine(-11, -15, -11, 15, pen(IVORY, 1.6f));
        c.drawCircle(-17, -6, 2.1f, fill(GOLD));
        c.drawCircle(-17, 6, 2.1f, fill(GOLD));
        // Iconic Hallownest domed Tram car emblem.
        Path car = new Path();
        car.moveTo(-6, 5); car.lineTo(-6, -4);
        car.quadTo(-6, -11, 5.5f, -11);
        car.quadTo(17, -11, 17, -4);
        car.lineTo(17, 5); car.close();
        c.drawPath(car, fill(IVORY));
        c.drawPath(car, pen(DARK, 1.3f));
        // Tram windows.
        for (int x : new int[]{-3, 3, 9}) c.drawRoundRect(x, -7, x + 4.5f, -1, 1.2f, 1.2f, fill(DARK));
        // Rail line & golden script lines below.
        c.drawLine(-6, 8.5f, 17.5f, 8.5f, pen(ICE, 1.8f));
        c.drawLine(-3, 12, 14, 12, pen(GOLD, 1.3f));
    }

    private void journalBook(boolean hunter) {
        c.rotate(11);
        int cover = hunter ? 0xff466b52 : 0xff8d503a;
        int trim = hunter ? MOSS : GOLD;
        // Book drop outline & page block.
        c.drawRoundRect(-20, -24, 20, 24, 4.5f, 4.5f, fill(DARK));
        c.drawRoundRect(-17.5f, -20, 18.5f, 22.5f, 3.5f, 3.5f, fill(IVORY));
        c.drawLine(-14, 19.8f, 16, 19.8f, pen(0xffc9b796, 1.2f));
        // Leather front cover.
        c.drawRoundRect(-19, -23, 17.5f, 18.5f, 3.5f, 3.5f, fill(cover));
        c.drawRoundRect(-19, -23, 17.5f, 18.5f, 3.5f, 3.5f, pen(GOLD, 1.8f));
        // Ribbed spine.
        c.drawLine(-12.5f, -22, -12.5f, 17.5f, pen(0x88141826, 2f));
        c.drawLine(-11, -22, -11, 17.5f, pen(0x99fff5d7, 1.1f));
        for (int y : new int[]{-14, -4, 6}) c.drawLine(-18, y, -12.5f, y, pen(GOLD, 1.6f));
        // Brass corner brackets.
        c.drawLine(11, -22, 16.5f, -22, pen(IVORY, 2f));
        c.drawLine(16.5f, -22, 16.5f, -16.5f, pen(IVORY, 2f));
        c.drawLine(11, 17.5f, 16.5f, 17.5f, pen(IVORY, 2f));
        c.drawLine(16.5f, 17.5f, 16.5f, 12, pen(IVORY, 2f));
        // Cover emblem.
        if (hunter) {
            stone(DARK, trim, -7, -2, 3, -13, 13, -2, 3, 9);
            for (int y : new int[]{-5, -1, 3}) {
                c.drawCircle(0.5f, y, 1.25f, fill(WHITE));
                c.drawCircle(5.5f, y, 1.25f, fill(WHITE));
            }
        } else {
            stone(DARK, GOLD, -6.5f, -2, 3, -12.5f, 12.5f, -2, 3, 8.5f);
            bead(3, -2, 3.6f, IVORY);
        }
    }

    private void delicateFlower() {
        // Subtle green-silver sepals peeking behind petals.
        for (int i = 0; i < 6; i++) {
            c.save();
            c.rotate(i * 60 + 30);
            stone(0xff5b8572, DARK, -2.5f, -5, 0, -21, 2.5f, -5);
            c.restore();
        }
        // Six delicate translucent pearlescent white pointed petals.
        for (int i = 0; i < 6; i++) {
            c.save();
            c.rotate(i * 60);
            Path petal = new Path();
            petal.moveTo(0, -2);
            petal.cubicTo(8.5f, -6, 9, -18, 0, -26.5f);
            petal.cubicTo(-9, -18, -8.5f, -6, 0, -2);
            petal.close();
            c.drawPath(petal, pen(DARK, 2.8f));
            c.drawPath(petal, fill(0xffeaf2ff));
            c.drawPath(petal, pen(WHITE, 1.2f));
            c.drawLine(0, -19.5f, 0, -4.5f, pen(0xff9bb6d8, 1.3f));
            c.restore();
        }
        c.drawCircle(0, 0, 7.5f, fill(0x66ffe8a8));
        bead(0, 0, 5.4f, GOLD);
        bead(0, 0, 2.6f, WHITE);
    }

    private void salubraBlessing() {
        // Radiant ethereal pink-lilac Salubra blessing bloom.
        c.drawCircle(0, 0, 24, fill(0x33ff8cad));
        for (int i = 0; i < 6; i++) {
            c.save();
            c.rotate(i * 60);
            c.drawOval(-7.8f, -25.5f, 7.8f, -2, fill(DARK));
            c.drawOval(-6.8f, -24.5f, 6.8f, -2.5f, fill(ROSE));
            c.drawOval(-4.4f, -21, 4.4f, -4.5f, fill(0xffffbad0));
            c.drawLine(0, -17, 0, -4, pen(WHITE, 1.3f));
            c.restore();
        }
        c.drawCircle(0, 0, 9.2f, fill(DARK));
        bead(0, 0, 7.5f, LILAC);
        bead(0, 0, 3.8f, WHITE);
        spark(-19, -18, 2.8f, WHITE);
        spark(20, 17, 2.5f, IVORY);
    }

    private void foldedMap(boolean collector) {
        stone(DARK, DARK, -26, -15, -8, -24, 8, -16, 26, -23, 26, 16, 8, 24, -8, 16, -26, 23);
        stone(0xffc99667, IVORY, -24, -14, -8, -22, 8, -15, 24, -21, 24, 15, 8, 22, -8, 15, -24, 21);
        stone(0xfff1d49d, 0, -8, -21, 8, -14.5f, 8, 21.5f, -8, 14.5f);
        stone(0xffe0b57d, 0, 8, -14.5f, 23.5f, -20.5f, 23.5f, 14.5f, 8, 21.5f);
        // Inked cavern corridors on Cornifer's parchment.
        c.drawLine(-19, 8, -10, 2, pen(0xff7e4c2e, 2.2f));
        c.drawLine(-10, 2, -4, -7, pen(0xff7e4c2e, 2.2f));
        c.drawLine(-4, -7, 11, -1, pen(0xff7e4c2e, 2.2f));
        c.drawLine(-15, -9, -10, -4, pen(0x887e4c2e, 1.4f));
        c.drawLine(0, 6, 7, 10, pen(0x887e4c2e, 1.4f));
        if (collector) {
            // Miniature glowing Grub-in-jar badge.
            c.drawCircle(12, 1, 8.2f, fill(DARK));
            c.drawCircle(12, 1, 6.8f, fill(0xff2c5d4c));
            c.drawCircle(12, 1, 6.8f, pen(ICE, 1.3f));
            bead(12, 2, 4.2f, MOSS);
            c.drawCircle(10.6f, .8f, 1, fill(DARK));
            c.drawCircle(13.4f, .8f, 1, fill(DARK));
        } else {
            c.drawCircle(12, 0, 6.8f, fill(DARK));
            bead(12, 0, 5.4f, 0xffd24e5d);
        }
    }

    private void quill() {
        // Curved Iselda's feather plume with delicate barb notches and ink-dipped nib.
        Path plume = new Path();
        plume.moveTo(-13, 10);
        plume.cubicTo(-13, -3, -6, -15, 22, -25);
        plume.cubicTo(20, -10, 12, 3, -4, 11);
        plume.close();
        c.drawPath(plume, pen(DARK, 4f));
        c.drawPath(plume, fill(IVORY));
        // Subtle warm shading on lower vane.
        Path shade = new Path();
        shade.moveTo(-11, 9);
        shade.quadTo(6, -5, 20, -23);
        shade.cubicTo(17, -9, 10, 3, -4, 10);
        shade.close();
        c.drawPath(shade, fill(0xffdfd2b8));
        // Feather barb notch cutouts.
        c.drawLine(-4, -8, -1, -2, pen(DARK, 1.8f));
        c.drawLine(8, -2, 14, -3, pen(DARK, 1.8f));
        c.drawLine(3, -15, 7, -10, pen(0x88b8aa90, 1.3f));
        // Curved rachis shaft & ink-dipped pointed nib.
        Path shaft = new Path();
        shaft.moveTo(-22, 24);
        shaft.quadTo(-4, 4, 15, -18);
        c.drawPath(shaft, pen(DARK, 4.4f));
        c.drawPath(shaft, pen(SAND, 2.4f));
        stone(DARK, ICE, -24, 26, -18, 17, -14, 21);
        c.drawPath(plume, pen(WHITE, 1.2f));
    }

    private void cloak(boolean shade) {
        int outer = shade ? 0xff1f1933 : 0xff3b73a3;
        int mid = shade ? 0xff3c305e : 0xff5ca2cf;
        int rim = shade ? LILAC : ICE;
        // Outer tattered moth-wing cloak silhouette.
        Path cape = new Path();
        cape.moveTo(0, -19);
        cape.quadTo(12, -14, 18, -2);
        cape.lineTo(25, 20);
        cape.lineTo(14, 15);
        cape.lineTo(10, 22);
        cape.lineTo(2, 14);
        cape.lineTo(0, 23);
        cape.lineTo(-2, 14);
        cape.lineTo(-10, 22);
        cape.lineTo(-14, 15);
        cape.lineTo(-25, 20);
        cape.lineTo(-18, -2);
        cape.quadTo(-12, -14, 0, -19);
        cape.close();
        c.drawPath(cape, pen(DARK, 4f));
        c.drawPath(cape, fill(outer));
        // Layered upper shoulder pleats.
        stone(mid, 0, -11, -11, 11, -11, 18, 13, 8, 9, 0, 16, -8, 9, -18, 13);
        c.drawLine(-4, -7, -13, 12, pen(rim, 1.8f));
        c.drawLine(4, -7, 13, 12, pen(rim, 1.8f));
        c.drawPath(cape, pen(rim, 1.6f));
        // Hollow collar opening & antique clasp.
        c.drawOval(-12, -22, 12, -6, fill(DARK));
        c.drawOval(-12, -22, 12, -6, pen(rim, 2.4f));
        bead(0, -6.5f, 3.8f, shade ? WHITE : GOLD);
        if (shade) {
            // Void smoke wisps curling upward from the Shade Cloak.
            c.drawCircle(-20, -8, 2.4f, fill(VOID));
            c.drawCircle(-20, -8, 2.4f, pen(LILAC, 1.1f));
            c.drawCircle(21, -5, 2.1f, fill(VOID));
            c.drawCircle(21, -5, 2.1f, pen(LILAC, 1.1f));
            c.drawCircle(17, -16, 1.6f, fill(WHITE));
        }
    }

    private void mantisClaw() {
        // Three curved ivory mantis scythe talons from a chitinous green-slate gauntlet mount.
        for (int i = 2; i >= 0; i--) {
            c.save();
            c.translate(i * 4.5f - 4, i * 4.2f - 4);
            c.scale(1 - i * .13f, 1 - i * .13f);
            Path talon = new Path();
            talon.moveTo(-18, 20);
            talon.cubicTo(-10, -4, 4, -19, 23, -24);
            talon.cubicTo(10, -11, -2, 3, -7, 22);
            talon.close();
            c.drawPath(talon, pen(DARK, 3.6f));
            c.drawPath(talon, fill(i == 0 ? IVORY : i == 1 ? 0xffcfdce8 : STEEL));
            // Beveled inner shadow & crisp white edge glint.
            Path edge = new Path();
            edge.moveTo(-15, 16);
            edge.quadTo(-4, -9, 20, -22);
            c.drawPath(edge, pen(WHITE, 1.5f));
            c.restore();
        }
        // Chitinous mantis wrist cuff anchoring the claws.
        stone(DARK, DARK, -23, 14, -9, 6, 4, 18, -10, 26);
        stone(0xff4c6b66, MOSS, -21, 14.5f, -9.5f, 7.8f, 2, 18, -9.5f, 24.5f);
        c.drawLine(-15, 13, -4, 21, pen(0x88ffffff, 1.4f));
    }

    private void monarchWings() {
        // Translucent ethereal double Monarch Wings with delicate pale veins.
        for (int side = 0; side < 2; side++) {
            c.scale(-1, 1);
            // Lower hindwing.
            Path lower = new Path();
            lower.moveTo(2, 3);
            lower.cubicTo(14, 1, 25, 7, 23, 16);
            lower.cubicTo(19, 23, 9, 20, 2, 9);
            lower.close();
            c.drawPath(lower, pen(DARK, 3.2f));
            c.drawPath(lower, fill(0xff9ccde6));
            c.drawPath(lower, pen(WHITE, 1.3f));
            c.drawLine(5, 7, 17, 13, pen(WHITE, 1.1f));
            // Sweeping upper forewing.
            Path upper = new Path();
            upper.moveTo(2, 2);
            upper.cubicTo(4, -14, 16, -25, 27, -21);
            upper.cubicTo(27, -8, 17, 2, 2, 5);
            upper.close();
            c.drawPath(upper, pen(DARK, 3.4f));
            c.drawPath(upper, fill(0xffeaf6ff));
            // Translucent ice-blue wing panel & veins.
            Path pane = new Path();
            pane.moveTo(6, -1);
            pane.cubicTo(9, -11, 17, -18, 24, -17);
            pane.cubicTo(22, -9, 15, -2, 6, 1);
            pane.close();
            c.drawPath(pane, fill(ICE));
            c.drawLine(4, 1, 21, -15, pen(WHITE, 1.4f));
            c.drawLine(6, 0, 21, -7, pen(WHITE, 1.1f));
            c.drawPath(upper, pen(WHITE, 1.4f));
        }
        c.drawCircle(0, 3, 5.5f, fill(DARK));
        bead(0, 3, 4.2f, WHITE);
    }

    private void ismasTear() {
        // Mossy vine ring cradling the glowing emerald acid-ward tear.
        c.drawCircle(0, 1, 22, pen(0xff3d6644, 4.5f));
        c.drawCircle(0, 1, 22, pen(MOSS, 2.2f));
        // Little sprouting leaves on the vine ring.
        for (int a : new int[]{-40, 45, 145, -135}) {
            c.save();
            c.rotate(a);
            c.drawOval(-3.5f, -26, 3.5f, -18, fill(MOSS));
            c.drawOval(-3.5f, -26, 3.5f, -18, pen(DARK, 1.2f));
            c.restore();
        }
        // Luminous emerald teardrop.
        Path drop = new Path();
        drop.moveTo(0, -17);
        drop.cubicTo(11, -3, 14, 7, 10, 14);
        drop.cubicTo(5, 20, -5, 20, -10, 14);
        drop.cubicTo(-14, 7, -11, -3, 0, -17);
        drop.close();
        c.drawPath(drop, pen(DARK, 3.8f));
        c.drawPath(drop, fill(0xff59b86c));
        c.drawOval(-8, 0, 8, 15, fill(MOSS));
        bead(-3.2f, 5.5f, 3.8f, IVORY);
        c.drawPath(drop, pen(WHITE, 1.5f));
    }

    private void focus() {
        // Concentrating Soul orb with focusing rings and flaring soul beams.
        c.drawCircle(0, 0, 21, fill(0x28afeffc));
        c.drawCircle(0, 0, 19, pen(ICE, 2f));
        c.drawCircle(0, 0, 14, pen(0x99ffffff, 1.2f));
        for (int i = 0; i < 8; i++) {
            c.save();
            c.rotate(i * 45);
            c.drawLine(0, -21, 0, i % 2 == 0 ? -27.5f : -24.5f, pen(WHITE, i % 2 == 0 ? 2.2f : 1.5f));
            c.restore();
        }
        Path core = new Path();
        core.moveTo(0, -13);
        core.cubicTo(9, -3, 11, 5, 7, 11);
        core.cubicTo(3, 15, -3, 15, -7, 11);
        core.cubicTo(-11, 5, -9, -3, 0, -13);
        core.close();
        c.drawPath(core, pen(DARK, 3.2f));
        c.drawPath(core, fill(ICE));
        bead(-2, 3, 4.2f, WHITE);
        c.drawPath(core, pen(WHITE, 1.6f));
    }

    private void dreamgate() {
        // Ornate glowing Dreamgate archway with concentric essence runes & threshold base.
        c.drawOval(-20, -22, 20, 20, fill(0x26c09bee));
        c.drawOval(-20, -22, 20, 20, pen(LILAC, 2.4f));
        c.drawOval(-12, -20, 12, 20, pen(IVORY, 2.4f));
        c.drawOval(-6, -13, 6, 13, pen(0x99ffd28a, 1.4f));
        c.drawLine(-24, 22, 24, 22, pen(DARK, 5f));
        c.drawLine(-23, 22, 23, 22, pen(LILAC, 2.6f));
        c.drawLine(-15, 22, 15, 22, pen(WHITE, 1.2f));
        spark(0, 0, 6.2f, GOLD);
        bead(0, 0, 2.5f, WHITE);
    }

    private void dreamNail(boolean awoken) {
        int glow = awoken ? ROSE : LILAC;
        int bright = awoken ? 0xffffd8e8 : 0xffeadaff;
        // Swirling Dream-essence rings behind the blade.
        c.drawCircle(0, -2, awoken ? 22 : 18, fill(awoken ? 0x2cff8cad : 0x24c09bee));
        c.drawOval(-20, -10, 20, 6, pen(glow, 2f));
        if (awoken) {
            c.drawOval(-16, -20, 16, 12, pen(0x99ffffff, 1.4f));
            spark(-18, -16, 3.2f, WHITE);
            spark(19, 8, 2.8f, GOLD);
        } else {
            spark(-16, -15, 2.4f, bright);
        }
        c.save();
        c.rotate(38);
        // Hilt & dream-scroll crossguard.
        c.drawLine(0, 6, 0, 26, pen(DARK, 6.5f));
        c.drawLine(0, 6, 0, 25, pen(GOLD, 3.8f));
        c.drawArc(-11, 2, 11, 14, 190, 160, false, pen(GOLD, 2.6f));
        // Ethereal forked luminous Dream Nail blade.
        Path blade = new Path();
        blade.moveTo(0, -28);
        blade.lineTo(8.5f, 3);
        blade.lineTo(0, 11);
        blade.lineTo(-8.5f, 3);
        blade.close();
        c.drawPath(blade, pen(DARK, 3.4f));
        c.drawPath(blade, fill(glow));
        stone(bright, 0, 0, -25, 3.5f, 2, 0, 8, -3.5f, 2);
        c.drawPath(blade, pen(WHITE, 1.5f));
        c.drawLine(0, -16, 0, 6, pen(DARK, 1.5f));
        bead(0, 11, 3.6f, GOLD);
        c.restore();
    }

    private void nailArt(String item) {
        if (item.equals("Cyclone Slash")) {
            // Double swirling steel-wind vortex around upright Nail.
            c.drawOval(-26, -12, 26, 12, pen(0x88afeffc, 4.5f));
            c.drawOval(-25, -11, 25, 11, pen(WHITE, 2.2f));
            c.drawArc(-22, -7, 22, 15, 10, 160, false, pen(ICE, 2f));
        } else if (item.equals("Great Slash")) {
            // Wide sweeping crescent slash wave.
            Path arc = new Path();
            arc.moveTo(-16, -24);
            arc.cubicTo(14, -27, 29, -6, 22, 18);
            arc.cubicTo(22, -2, 9, -18, -16, -24);
            arc.close();
            c.drawPath(arc, fill(0xaaedf6ff));
            c.drawPath(arc, pen(WHITE, 1.8f));
            c.drawArc(-22, -22, 22, 22, -80, 110, false, pen(ICE, 2f));
        } else {
            // Dash Slash speed lines streaking horizontally.
            c.drawLine(-26, -10, -4, -10, pen(ICE, 2.4f));
            c.drawLine(-28, 0, -8, 0, pen(WHITE, 3f));
            c.drawLine(-25, 10, -4, 10, pen(STEEL, 2.4f));
        }
        c.save();
        c.rotate(item.equals("Dash Slash") ? 90 : 38);
        c.drawLine(0, 6, 0, 26, pen(DARK, 6f));
        c.drawLine(0, 6, 0, 25, pen(GOLD, 3.4f));
        stone(DARK, DARK, -8, 5, 0, -29, 8, 5, 0, 13);
        stone(ICE, WHITE, -6.5f, 4, 0, -27, 6.5f, 4, 0, 11);
        stone(WHITE, 0, -5.5f, 3.5f, 0, -26, 0, 10);
        c.drawLine(0, -18, 0, 7, pen(0xff425270, 1.5f));
        bead(0, 11.5f, 3.2f, GOLD);
        c.restore();
    }

    private void spiritSpell(boolean shade) {
        // Vengeful Spirit (radiant Soul comet) / Shade Soul (void shadow blast).
        int body = shade ? VOID : 0xffe0f6ff;
        int mid = shade ? 0xff4c3668 : 0xff9de4ff;
        int rim = shade ? LILAC : WHITE;
        // Outer energy glow.
        c.drawOval(-24, -18, 26, 18, fill(shade ? 0x38885ec4 : 0x359de4ff));
        // Streaming horned wraith body + flowing tendrils.
        Path spirit = new Path();
        spirit.moveTo(25, 0);
        spirit.cubicTo(25, -12, 12, -17, -1, -15);
        spirit.quadTo(-14, -14, -25, -18);
        spirit.quadTo(-16, -9, -15, -5);
        spirit.lineTo(-26, -4);
        spirit.quadTo(-17, 0, -26, 4);
        spirit.lineTo(-15, 5);
        spirit.quadTo(-16, 9, -25, 18);
        spirit.quadTo(-14, 14, -1, 15);
        spirit.cubicTo(12, 17, 25, 12, 25, 0);
        spirit.close();
        c.drawPath(spirit, pen(shade ? 0xff090712 : DARK, 4f));
        c.drawPath(spirit, fill(body));
        // Layered inner glow / void fire core.
        c.drawOval(-4, -12.5f, 22, 12.5f, fill(shade ? 0xff281c3e : WHITE));
        c.drawArc(-8, -11, 21, 11, -75, 150, false, pen(mid, 2.2f));
        c.drawPath(spirit, pen(rim, 1.8f));
        // Fierce sweeping ghostly eyes.
        for (int sign : new int[]{-1, 1}) {
            Path eye = new Path();
            eye.moveTo(6, sign * 3.5f);
            eye.quadTo(12, sign * 9.5f, 18.5f, sign * 5.2f);
            eye.quadTo(13, sign * 1.5f, 6, sign * 3.5f);
            eye.close();
            c.drawPath(eye, fill(shade ? WHITE : DARK));
        }
        // Trailing Soul / Void wisps.
        c.drawCircle(-22, -11, 2f, fill(rim));
        c.drawCircle(-20, 12, 1.6f, fill(mid));
    }

    private void diveSpell(boolean dark) {
        // Desolate Dive / Descending Dark: plunging comet figure with impact shockwave rings below.
        int body = dark ? VOID : 0xffe4f7ff;
        int rim = dark ? LILAC : WHITE;
        int aura = dark ? 0xff5a3f80 : 0xff9be4ff;
        // Impact shockwave crescent below.
        c.drawArc(-25, 11, 25, 25, 8, 164, false, pen(aura, 3.6f));
        c.drawArc(-21, 14, 21, 24, 18, 144, false, pen(rim, 1.8f));
        // Plunging teardrop wake & crowned diving figure.
        Path dive = new Path();
        dive.moveTo(0, 20);
        dive.cubicTo(12, 15, 16, 4, 14, -8);
        dive.lineTo(18, -22);
        dive.lineTo(8, -13);
        dive.lineTo(0, -25);
        dive.lineTo(-8, -13);
        dive.lineTo(-18, -22);
        dive.lineTo(-14, -8);
        dive.cubicTo(-16, 4, -12, 15, 0, 20);
        dive.close();
        c.drawPath(dive, pen(dark ? 0xff090712 : DARK, 3.8f));
        c.drawPath(dive, fill(body));
        c.drawOval(-10, -8, 10, 16, fill(dark ? 0xff2c1f44 : WHITE));
        c.drawPath(dive, pen(rim, 1.7f));
        // Downward-gazing eyes.
        for (int sign : new int[]{-1, 1}) {
            c.drawOval(sign * 4.5f - 2.4f, 2, sign * 4.5f + 2.4f, 10, fill(dark ? WHITE : DARK));
        }
        // Upward speed lines beside the plunge.
        c.drawLine(-20, -10, -20, 4, pen(aura, 1.7f));
        c.drawLine(20, -10, 20, 4, pen(aura, 1.7f));
    }

    private void wraithSpell(boolean shriek) {
        // Howling Wraiths / Abyss Shriek: three ascending shrieking spirit faces!
        int body = shriek ? VOID : 0xffe4f7ff;
        int rim = shriek ? LILAC : WHITE;
        int glow = shriek ? 0xff62458c : 0xff98e2ff;
        // Upward radiant eruption cone behind the wraiths.
        c.drawOval(-24, -22, 24, 20, fill(shriek ? 0x357c56b8 : 0x3098e2ff));
        // Two flanking smaller rising spirits.
        for (int sign : new int[]{-1, 1}) {
            Path side = new Path();
            side.moveTo(sign * 17, -14);
            side.cubicTo(sign * 25, -10, sign * 26, 6, sign * 22, 18);
            side.lineTo(sign * 14, 11);
            side.lineTo(sign * 9, 17);
            side.cubicTo(sign * 9, 4, sign * 10, -11, sign * 17, -14);
            side.close();
            c.drawPath(side, pen(DARK, 2.8f));
            c.drawPath(side, fill(shriek ? 0xff2f2248 : 0xffbceeff));
            c.drawPath(side, pen(shriek ? 0xffa67ee0 : glow, 1.5f));
            c.drawCircle(sign * 17, -4, 2.2f, fill(shriek ? WHITE : DARK));
        }
        // Central towering shrieking wraith.
        Path main = new Path();
        main.moveTo(0, -26);
        main.cubicTo(11, -26, 15, -14, 14, 2);
        main.lineTo(16, 22);
        main.lineTo(7, 13);
        main.lineTo(0, 24);
        main.lineTo(-7, 13);
        main.lineTo(-16, 22);
        main.lineTo(-14, 2);
        main.cubicTo(-15, -14, -11, -26, 0, -26);
        main.close();
        c.drawPath(main, pen(shriek ? 0xff090712 : DARK, 3.8f));
        c.drawPath(main, fill(body));
        c.drawOval(-10, -21, 10, 4, fill(shriek ? 0xff2b1e42 : WHITE));
        c.drawPath(main, pen(rim, 1.7f));
        // Blazing eyes and howling open mouth!
        for (int sign : new int[]{-1, 1}) {
            c.drawOval(sign * 4.8f - 2.3f, -17.5f, sign * 4.8f + 2.3f, -10.5f, fill(shriek ? WHITE : DARK));
        }
        c.drawOval(-3.4f, -8.5f, 3.4f, 1.5f, fill(shriek ? LILAC : DARK));
        if (shriek) c.drawOval(-1.8f, -6.5f, 1.8f, -.5f, fill(WHITE));
    }

    private void key(String name) {
        int metal = switch (name) {
            case "Shopkeeper's Key" -> GOLD;
            case "Elegant Key" -> WHITE;
            case "Love Key" -> ROSE;
            default -> STEEL;
        };
        int edge = name.equals("Simple Keys") ? ICE : IVORY;
        c.rotate(36);
        // Key shaft & collar rings with dark outline.
        c.drawLine(0, -7, 0, 26, pen(DARK, 7.6f));
        c.drawLine(0, 23, 11, 23, pen(DARK, 7f));
        c.drawLine(0, 15, 7.5f, 15, pen(DARK, 6.2f));
        c.drawLine(0, -7, 0, 25.5f, pen(metal, 4.4f));
        c.drawLine(-1, -5, -1, 24, pen(0x88ffffff, 1.1f));
        c.drawLine(0, 23, 10.5f, 23, pen(metal, 4f));
        c.drawLine(0, 15, 7, 15, pen(metal, 3.4f));
        c.drawLine(-4.2f, -3, 4.2f, -3, pen(DARK, 4.5f));
        c.drawLine(-3.5f, -3, 3.5f, -3, pen(edge, 2.2f));
        if (name.equals("Love Key")) {
            Path heart = new Path();
            heart.moveTo(0, -3);
            heart.cubicTo(-16, -11, -15, -26, -6, -26);
            heart.cubicTo(-2, -26, 0, -21, 0, -19);
            heart.cubicTo(0, -21, 2, -26, 6, -26);
            heart.cubicTo(15, -26, 16, -11, 0, -3);
            heart.close();
            c.drawPath(heart, pen(DARK, 3.8f));
            c.drawPath(heart, fill(ROSE));
            c.drawPath(heart, pen(IVORY, 1.4f));
            bead(0, -14, 3.4f, 0xff5a1834);
            bead(-5, -20, 2.2f, WHITE);
        } else if (name.equals("Elegant Key")) {
            for (int x : new int[]{-8, 8}) {
                c.drawCircle(x, -13, 6.5f, pen(DARK, 5.2f));
                c.drawCircle(x, -13, 6.5f, pen(IVORY, 2.6f));
            }
            c.drawCircle(0, -21, 6.8f, pen(DARK, 5.2f));
            c.drawCircle(0, -21, 6.8f, pen(WHITE, 2.8f));
            bead(0, -13, 3.2f, GOLD);
        } else if (name.startsWith("Shop")) {
            stone(DARK, DARK, -14, -14, 0, -28, 14, -14, 0, 0);
            stone(0xff423426, GOLD, -12, -14, 0, -26, 12, -14, 0, -2);
            stone(DARK, IVORY, -6.5f, -14, 0, -20.5f, 6.5f, -14, 0, -7.5f);
            bead(0, -14, 3.2f, GOLD);
        } else {
            c.drawCircle(0, -15, 10.5f, pen(DARK, 7.6f));
            c.drawCircle(0, -15, 10.5f, pen(STEEL, 4.4f));
            c.drawCircle(0, -15, 10.5f, pen(ICE, 1.3f));
            c.drawCircle(0, -25.5f, 2.2f, fill(IVORY));
        }
    }

    private void pin(String name) {
        int color = switch (name) {
            case "Shell", "Vendor" -> 0xffe87b7a;
            case "Scarab", "Whispering Root" -> MOSS;
            case "Token", "Stag Station" -> GOLD;
            case "Gleaming", "Bench" -> WHITE;
            case "Lifeblood Cocoon", "Hot Spring" -> ICE;
            case "Warrior's Grave", "Dreamers" -> LILAC;
            case "Black Egg" -> STEEL;
            default -> SAND;
        };
        // Sculpted teardrop map pin silhouette with subtle metallic bevel.
        stone(DARK, DARK, -8, 4, 0, 27.5f, 8, 4);
        stone(color, IVORY, -6.2f, 5, 0, 25.5f, 6.2f, 5);
        c.translate(0, -7);
        c.drawCircle(0, 0, 19.6f, fill(DARK));
        c.drawCircle(0, 0, 18, fill(0xff14192a));
        c.drawCircle(0, 0, 18, pen(color, 2.8f));
        c.drawArc(-15, -15, 15, 15, 200, 75, false, pen(0x88ffffff, 1.3f));
        switch (name) {
            case "Bench" -> {
                // Iconic Hallownest iron bench with curved backrest & armrests.
                c.drawArc(-10, -10, 10, 0, 180, 180, false, pen(color, 2f));
                c.drawLine(-12, 1, 12, 1, pen(color, 3.4f));
                for (float x : new float[]{-8.5f, 8.5f}) {
                    c.drawLine(x, -5, x, 9, pen(color, 2.2f));
                    c.drawCircle(x, -5.5f, 1.7f, fill(color));
                }
                c.drawLine(-4, -8, -4, 1, pen(color, 1.4f));
                c.drawLine(4, -8, 4, 1, pen(color, 1.4f));
            }
            case "Vendor" -> {
                // Shopkeeper satchel & awning emblem.
                c.drawRoundRect(-8.5f, -4.5f, 8.5f, 9, 3.5f, 3.5f, pen(color, 2.4f));
                c.drawArc(-4.5f, -10.5f, 4.5f, -1.5f, 180, 180, false, pen(color, 2.2f));
                c.drawLine(-8, 1, 8, 1, pen(color, 1.6f));
                bead(0, 2.5f, 2, IVORY);
            }
            case "Stag Station" -> {
                // Horned Stag beetle head silhouette with curving mandibles.
                c.drawOval(-6.2f, -2, 6.2f, 10.5f, fill(color));
                for (int s : new int[]{-1, 1}) {
                    Path horn = new Path();
                    horn.moveTo(s * 3.5f, -1);
                    horn.quadTo(s * 11, -3, s * 9.5f, -10.5f);
                    c.drawPath(horn, pen(color, 2.6f));
                    c.drawLine(s * 8, -5.5f, s * 11.5f, -7, pen(color, 1.8f));
                    c.drawCircle(s * 2.8f, 3.2f, 1.4f, fill(DARK));
                }
                c.drawLine(0, -1.5f, 0, 2.5f, pen(DARK, 1.3f));
            }
            case "Whispering Root" -> {
                // Branching Essence tree with glowing buds.
                c.drawLine(0, 11, 0, -2, pen(color, 2.6f));
                c.drawLine(0, 1, -9, -7, pen(color, 2.2f));
                c.drawLine(0, 1, 9, -7, pen(color, 2.2f));
                c.drawLine(0, -2, 0, -10, pen(color, 2f));
                bead(-9, -8, 2.4f, IVORY);
                bead(9, -8, 2.4f, IVORY);
                bead(0, -11, 2.6f, IVORY);
            }
            case "Tram" -> {
                c.drawRoundRect(-9, -8, 9, 5, 3, 3, pen(color, 2.4f));
                c.drawRect(-5.5f, -4.5f, -1, 0, fill(color));
                c.drawRect(1, -4.5f, 5.5f, 0, fill(color));
                c.drawLine(-10, 9.5f, 10, 9.5f, pen(color, 1.8f));
                for (int x : new int[]{-5, 5}) c.drawCircle(x, 7.5f, 2, fill(color));
            }
            case "Hot Spring" -> {
                // Steaming basin & rising wavy steam wisps.
                for (int x : new int[]{-6, 0, 6}) {
                    Path steam = new Path();
                    steam.moveTo(x, 4);
                    steam.quadTo(x - 2.5f, -1, x + 1, -5);
                    steam.quadTo(x + 2.5f, -8, x, -10);
                    c.drawPath(steam, pen(color, 1.9f));
                }
                c.drawArc(-10.5f, 4, 10.5f, 12, 0, 180, false, pen(color, 2.4f));
                c.drawLine(-10.5f, 8, 10.5f, 8, pen(color, 1.8f));
            }
            case "Warrior's Grave" -> {
                // Dream warrior sword-marker & essence halo.
                c.drawCircle(0, -4, 7.5f, pen(0x88c09bee, 1.3f));
                c.drawLine(0, -11, 0, 11, pen(color, 2.6f));
                c.drawLine(-6.5f, -4, 6.5f, -4, pen(color, 2.4f));
                bead(0, -4, 2.2f, WHITE);
            }
            case "Black Egg" -> {
                c.drawOval(-7.5f, -10.5f, 7.5f, 10.5f, fill(0xff2a3248));
                c.drawOval(-7.5f, -10.5f, 7.5f, 10.5f, pen(color, 2.5f));
                c.drawLine(0, -10, 0, 10, pen(DARK, 1.8f));
                c.drawLine(-5, -2, 5, 2, pen(ICE, 1.3f));
            }
            case "Lifeblood Cocoon" -> {
                c.drawLine(0, -13, 0, -9, pen(color, 2f));
                c.drawOval(-6.8f, -9, 6.8f, 10, fill(0xff23689c));
                c.drawOval(-6.8f, -9, 6.8f, 10, pen(color, 2.4f));
                bead(-2, -2, 2.6f, WHITE);
            }
            case "Dreamers" -> {
                // Three miniature distinct Dreamer masks!
                for (int i = -1; i <= 1; i++) {
                    float mx = i * 7.2f;
                    c.drawOval(mx - 2.8f, -6.5f, mx + 2.8f, 6.5f, fill(color));
                    c.drawCircle(mx, i == 0 ? -2 : 0, 1.1f, fill(DARK));
                    if (i != -1) c.drawCircle(mx, 2.5f, 1.0f, fill(DARK));
                }
            }
            case "Shell" -> {
                c.drawArc(-10, -10, 10, 10, 15, 285, false, pen(color, 3.2f));
                c.drawArc(-5.5f, -5.5f, 5.5f, 5.5f, 40, 230, false, pen(IVORY, 2f));
            }
            case "Scarab" -> {
                c.drawOval(-7.5f, -8.5f, 7.5f, 10, fill(color));
                c.drawLine(0, -8, 0, 10, pen(DARK, 1.6f));
                c.drawLine(-4, -8, -7, -12, pen(color, 1.8f));
                c.drawLine(4, -8, 7, -12, pen(color, 1.8f));
            }
            case "Token" -> {
                stone(color, IVORY, -10, 0, 0, -11, 10, 0, 0, 11);
                stone(DARK, 0, -4.5f, 0, 0, -5, 4.5f, 0, 0, 5);
            }
            case "Gleaming" -> {
                spark(0, 0, 8.5f, WHITE);
                c.drawCircle(0, 0, 3, fill(ICE));
            }
        }
    }
}
