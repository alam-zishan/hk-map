package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.Set;

/** Original busts for confirmed residents, tailored to each character's in-game silhouette. */
final class ResidentInk {
    private static final int BLACK = 0xff101423, CREAM = 0xffffedc6, WHITE = 0xfff8f7ff,
            GOLD = 0xffe5b060, SAGE = 0xff8abb8a, SILVER = 0xffc6d4e4, ROSE = 0xffda8c9d,
            BLUE = 0xff6b96bd, INK = 0xff444869, SLATE = 0xff2b3048, WINE = 0xffa83e5a,
            RED = 0xffd94158, TEAL = 0xff4e9297, PURPLE = 0xff9473ba, OCHRE = 0xffba7344,
            MOSS = 0xff5a8a5e, BURLAP = 0xffc89b6d, MUSH = 0xffb8494c;

    private static final Set<String> NAMES = Set.of(
            "Elderbug", "Iselda", "Sly", "Bretta", "Confessor Jiji", "Steel Soul Jinn", "Nymm",
            "Cornifer", "The Last Stag", "Quirrel", "Cloth", "Zote", "Tiso", "Mister Mushroom",
            "Salubra", "Leg Eater", "Millibelle", "Relic Seeker Lemm", "Tuk", "Little Fool",
            "Nailsmith", "Nailmaster Mato", "Nailmaster Sheo", "Nailmaster Oro", "Snail Shaman",
            "The Hunter", "Seer", "Grubfather", "Myla", "Willoh", "Eternal Emilitia",
            "Grey Mourner", "Mask Maker", "Midwife", "Bardoon", "White Lady",
            "Grimm", "Brumm", "Divine");

    static boolean supports(String name) { return name != null && NAMES.contains(name); }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private Canvas c;

    private Paint fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        return p;
    }

    private Paint pen(int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        return p;
    }

    private void cloak(int coat, int trim) {
        path.rewind();
        path.moveTo(-24, 21);
        path.cubicTo(-19, 1, 19, 1, 24, 21);
        path.quadTo(0, 32, -24, 21);
        path.close();
        c.drawPath(path, fill(coat));
        c.drawPath(path, pen(BLACK, 2.2f));
        for (int s : new int[]{-1, 1}) {
            c.drawLine(s * 14, 15, s * 5, 23, pen(0x66101423, 2.4f));
        }
        if (trim != 0) {
            c.drawArc(-19, 4, 19, 20, 18, 144, false, pen(trim, 2.2f));
        }
    }

    private void headOval(float rx, float ry, int shell) {
        c.drawOval(-rx, -ry - 2, rx, ry - 2, fill(shell));
        c.drawOval(-rx, -ry - 2, rx, ry - 2, pen(BLACK, 2.2f));
        c.drawArc(-rx + 3, -ry + 1, rx - 3, ry - 6, 205, 80, false, pen(0x66ffffff, 1.8f));
    }

    private void eyes(float x, float y, float rx, float ry, int color) {
        for (int s : new int[]{-1, 1}) {
            c.drawOval(s * x - rx, y - ry, s * x + rx, y + ry, fill(color));
            if (color == BLACK || color == SLATE) {
                c.drawCircle(s * x - rx * .25f, y - ry * .3f, Math.max(1f, rx * .3f), fill(0x99ffffff));
            }
        }
    }

    private void bothHorns(float x0, float y0, float cx, float cy, float x1, float y1, int color) {
        for (int i = 0; i < 2; i++) {
            c.scale(-1, 1);
            path.rewind();
            path.moveTo(x0, y0);
            path.quadTo(cx, cy, x1, y1);
            path.quadTo(cx + 5, cy + 8, x0 + 6, y0 + 10);
            path.close();
            c.drawPath(path, fill(color));
            c.drawPath(path, pen(BLACK, 2f));
        }
    }

    private void beard(int color, float topY, float tipY) {
        path.rewind();
        path.moveTo(-15, topY);
        path.quadTo(0, topY + 6, 15, topY);
        path.quadTo(11, tipY - 5, 0, tipY);
        path.quadTo(-11, tipY - 5, -15, topY);
        path.close();
        c.drawPath(path, fill(color));
        c.drawPath(path, pen(BLACK, 1.8f));
        c.drawLine(-5, topY + 4, -3, tipY - 5, pen(0x55757e96, 1.4f));
        c.drawLine(5, topY + 4, 3, tipY - 5, pen(0x55757e96, 1.4f));
        c.drawLine(0, topY + 5, 0, tipY - 3, pen(0x55757e96, 1.4f));
    }

    private void glasses(float x, float y, float r) {
        for (int s : new int[]{-1, 1}) {
            c.drawCircle(s * x, y, r, fill(0x40e8f4ff));
            c.drawCircle(s * x, y, r, pen(BLACK, 2.2f));
            c.drawArc(s * x - r + 2, y - r + 2, s * x + r - 2, y + r - 2, 200, 65, false, pen(WHITE, 1.2f));
        }
        c.drawLine(-x + r, y, x - r, y, pen(BLACK, 2.1f));
    }

    void draw(Canvas canvas, String name) {
        if (!supports(name)) return;
        this.c = canvas;
        c.save();
        c.translate(32, 32);
        switch (name) {
            case "Elderbug" -> {
                cloak(INK, 0xff707898);
                bothHorns(5, -13, 18, -14, 21, -27, SILVER);
                headOval(16, 16, SILVER);
                // Ruffled elder collar & gentle sunken eyes + forehead worry lines.
                c.drawArc(-18, 6, 18, 22, 15, 150, false, pen(SLATE, 6));
                c.drawArc(-18, 6, 18, 22, 15, 150, false, pen(0x77b0bcd8, 1.4f));
                eyes(6.5f, -1, 3.2f, 4.4f, BLACK);
                c.drawLine(-5, -9, 5, -9, pen(0x77545c76, 1.4f));
                c.drawLine(-3, -12, 3, -12, pen(0x66545c76, 1.2f));
                c.drawArc(-4, 6, 4, 10, 200, 140, false, pen(BLACK, 1.5f));
            }
            case "Iselda" -> {
                cloak(WINE, ROSE);
                // Tall graceful curved sweeping horns/antennae.
                bothHorns(4, -14, 17, -28, 25, -21, CREAM);
                headOval(14.5f, 17, CREAM);
                eyes(6, -1, 3f, 4.2f, BLACK);
                // Expressive half-lids & lashes.
                for (int s : new int[]{-1, 1}) {
                    c.drawLine(s * 2.5f, -4.5f, s * 10.5f, -3, pen(BLACK, 1.9f));
                    c.drawLine(s * 9.5f, -3.5f, s * 12.5f, -6.5f, pen(BLACK, 1.6f));
                }
                c.drawArc(-4, 7, 4, 11, 20, 140, false, pen(BLACK, 1.5f));
            }
            case "Sly" -> {
                cloak(OCHRE, GOLD);
                // Delicate curled-back antennae & iconic wide tiny head with huge shiny eyes!
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 6, -14);
                    path.quadTo(s * 14, -27, s * 22, -22);
                    c.drawPath(path, pen(BLACK, 3.4f));
                    c.drawPath(path, pen(SILVER, 1.6f));
                }
                headOval(20, 14.5f, SILVER);
                eyes(9.2f, -1.5f, 5.8f, 6.4f, BLACK);
                c.drawArc(-3, 5, 3, 9, 18, 144, false, pen(BLACK, 1.5f));
            }
            case "Bretta" -> {
                cloak(PURPLE, ROSE);
                // Cute twin notched beetle horn-crest.
                bothHorns(6, -12, 16, -24, 20, -19, ROSE);
                headOval(16.5f, 15, ROSE);
                eyes(6.5f, -1, 3.2f, 4f, BLACK);
                for (int s : new int[]{-1, 1}) c.drawOval(s * 10 - 2.5f, 2, s * 10 + 2.5f, 5, fill(0xaaef5c7a));
                c.drawArc(-4, 5, 4, 9.5f, 20, 140, false, pen(BLACK, 1.6f));
            }
            case "Confessor Jiji" -> {
                cloak(PURPLE, GOLD);
                // Deep hooded indigo cowl concealing shadowed face with glowing pale eyes.
                c.drawOval(-22, -21, 22, 18, fill(PURPLE));
                c.drawOval(-22, -21, 22, 18, pen(BLACK, 2.2f));
                c.drawOval(-15, -14, 15, 13, fill(SLATE));
                c.drawOval(-15, -14, 15, 13, pen(0xff5b4782, 1.8f));
                eyes(5.5f, -1, 2.8f, 3.8f, CREAM);
                // Dangling brass incense beads.
                for (int x : new int[]{-7, 0, 7}) c.drawCircle(x, 15, 2.5f, fill(GOLD));
            }
            case "Steel Soul Jinn" -> {
                cloak(BLUE, SILVER);
                // Metallic armored steel ovoid head with vertical central fin-crest.
                path.rewind();
                path.moveTo(-4, -15); path.lineTo(0, -28); path.lineTo(4, -15); path.close();
                c.drawPath(path, fill(SILVER)); c.drawPath(path, pen(BLACK, 2f));
                bothHorns(8, -12, 19, -22, 17, -11, 0xff8ea6c2);
                headOval(16.5f, 16, SILVER);
                c.drawLine(0, -17, 0, 12, pen(0x6640526c, 1.5f));
                eyes(6.5f, -1, 3.5f, 2.2f, BLACK);
                eyes(6.5f, -1, 1.6f, 1.2f, 0xff9ee8ff);
                c.drawArc(-17, 6, 17, 19, 20, 140, false, pen(BLUE, 5));
                c.drawCircle(0, 14, 2.6f, fill(GOLD));
            }
            case "Nymm" -> {
                cloak(OCHRE, GOLD);
                headOval(16.5f, 15, CREAM);
                // Troupe-style brimmed musician cap.
                c.drawArc(-19, -25, 19, -2, 180, 180, true, fill(WINE));
                c.drawArc(-19, -25, 19, -2, 180, 180, true, pen(BLACK, 2f));
                c.drawRoundRect(-23, -13, 23, -7, 3, 3, fill(OCHRE));
                c.drawRoundRect(-23, -13, 23, -7, 3, 3, pen(BLACK, 1.8f));
                c.drawCircle(0, -16, 3.2f, fill(GOLD));
                eyes(6, 0, 2.7f, 3.5f, BLACK);
                c.drawArc(-5, 4, 5, 10, 18, 144, false, pen(BLACK, 1.7f));
            }
            case "Cornifer" -> {
                cloak(OCHRE, CREAM);
                // Iconic Cornifer antennae, round spectacles & long curved proboscis!
                for (int s : new int[]{-1, 1}) {
                    c.drawLine(s * 6, -15, s * 13, -25, pen(BLACK, 3.2f));
                    c.drawLine(s * 6, -15, s * 13, -25, pen(CREAM, 1.5f));
                    c.drawCircle(s * 13, -25, 2.8f, fill(OCHRE));
                    c.drawCircle(s * 13, -25, 2.8f, pen(BLACK, 1.3f));
                }
                headOval(17, 15.5f, CREAM);
                eyes(7, -3, 2.5f, 3.2f, BLACK);
                glasses(7, -3, 6.2f);
                // Long curved cartographer proboscis snout.
                path.rewind();
                path.moveTo(-3.5f, 4);
                path.quadTo(0, 18, 4.5f, 21);
                path.quadTo(2, 11, 3.5f, 4);
                path.close();
                c.drawPath(path, fill(CREAM));
                c.drawPath(path, pen(BLACK, 1.8f));
            }
            case "The Last Stag" -> {
                cloak(SLATE, OCHRE);
                // Massive branching curved Stag beetle horns!
                for (int i = 0; i < 2; i++) {
                    c.scale(-1, 1);
                    path.rewind();
                    path.moveTo(6, -12);
                    path.cubicTo(20, -14, 24, -22, 19, -28);
                    path.lineTo(15, -22);
                    path.lineTo(24, -18);
                    path.quadTo(22, -6, 12, -2);
                    path.close();
                    c.drawPath(path, fill(TEAL));
                    c.drawPath(path, pen(BLACK, 2f));
                }
                headOval(17, 15.5f, TEAL);
                // Armored forehead plates & weary gentle glowing eyes.
                c.drawArc(-14, -15, 14, -4, 200, 140, false, pen(0x88101423, 2f));
                eyes(6.8f, -1, 3.2f, 3.8f, CREAM);
                c.drawArc(-13, 6, 13, 18, 200, 140, false, pen(CREAM, 2.4f));
            }
            case "Quirrel" -> {
                cloak(BLUE, 0xff9ec0dc);
                headOval(16, 15, INK);
                // Iconic Monomon's pale 4-eyed mask perched atop Quirrel's head!
                c.drawOval(-14.5f, -26.5f, 14.5f, -8.5f, fill(WHITE));
                c.drawOval(-14.5f, -26.5f, 14.5f, -8.5f, pen(BLACK, 2f));
                for (float mx : new float[]{-4.2f, 4.2f}) {
                    c.drawOval(mx - 1.6f, -23, mx + 1.6f, -18.5f, fill(BLACK));
                    c.drawOval(mx - 1.5f, -16.8f, mx + 1.5f, -12.5f, fill(BLACK));
                }
                // Friendly dark face & wrapped traveler scarf underneath.
                eyes(6.2f, 0, 2.8f, 3.6f, CREAM);
                c.drawArc(-18, 3, 18, 18, 15, 150, false, pen(BLUE, 6.5f));
                c.drawArc(-18, 3, 18, 18, 15, 150, false, pen(0x88dceeff, 1.4f));
            }
            case "Cloth" -> {
                cloak(SAGE, BURLAP);
                // Iconic tattered tan burlap sack-hood with stitched top horn-knots!
                bothHorns(6, -14, 15, -26, 20, -24, BURLAP);
                c.drawOval(-19, -19, 19, 16, fill(BURLAP));
                c.drawOval(-19, -19, 19, 16, pen(BLACK, 2.2f));
                // Stitched sack seam & dark cut eye-holes.
                c.drawLine(0, -18, 0, -9, pen(0xff6b4b32, 1.5f));
                c.drawLine(-3, -14, 3, -14, pen(0xff6b4b32, 1.3f));
                eyes(6.8f, -1.5f, 3.6f, 4.2f, BLACK);
                c.drawArc(-14, 7, 14, 17, 15, 150, false, pen(0xff6b4b32, 1.8f));
            }
            case "Zote" -> {
                cloak(INK, 0xff7b84a4);
                // Jagged asymmetric Zote crown horns & fiercely scowling mask!
                path.rewind();
                path.moveTo(-16, -2); path.lineTo(-22, -25); path.lineTo(-10, -16);
                path.lineTo(-6, -24); path.lineTo(0, -15);
                path.lineTo(8, -26); path.lineTo(13, -15); path.lineTo(22, -22);
                path.lineTo(16, -2);
                path.cubicTo(17, 12, 10, 17, 0, 17);
                path.cubicTo(-10, 17, -17, 12, -16, -2);
                path.close();
                c.drawPath(path, fill(CREAM));
                c.drawPath(path, pen(BLACK, 2.2f));
                // Angry squinting eyes & permanent grumpy frown.
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 3, -2); path.lineTo(s * 12, -6); path.lineTo(s * 11, 2); path.close();
                    c.drawPath(path, fill(BLACK));
                }
                c.drawArc(-8, 6, 8, 14, 200, 140, false, pen(BLACK, 2.4f));
            }
            case "Tiso" -> {
                cloak(TEAL, 0xff92d2d6);
                // Deep blue-teal hooded cowl with proud glaring eyes.
                c.drawOval(-22, -22, 22, 17, fill(TEAL));
                c.drawOval(-22, -22, 22, 17, pen(BLACK, 2.2f));
                c.drawOval(-15, -13, 15, 13, fill(SLATE));
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 2.5f, -1); path.lineTo(s * 11, -5); path.lineTo(s * 9.5f, 3); path.close();
                    c.drawPath(path, fill(WHITE));
                }
                c.drawArc(-18, 4, 18, 18, 15, 150, false, pen(TEAL, 6));
                c.drawCircle(0, 14, 2.8f, fill(GOLD));
            }
            case "Mister Mushroom" -> {
                cloak(MUSH, CREAM);
                // Plump pale stalk face beneath tall spotted crimson mushroom cap!
                headOval(13.5f, 13, CREAM);
                path.rewind();
                path.moveTo(-24, -6);
                path.cubicTo(-24, -27, 24, -27, 24, -6);
                path.quadTo(0, -1, -24, -6);
                path.close();
                c.drawPath(path, fill(MUSH));
                c.drawPath(path, pen(BLACK, 2.2f));
                c.drawCircle(-10, -16, 3.6f, fill(CREAM));
                c.drawCircle(8, -18, 3f, fill(CREAM));
                c.drawCircle(15, -11, 2.4f, fill(GOLD));
                eyes(5.5f, 1, 2.1f, 2.5f, BLACK);
                c.drawArc(-6, 6, 6, 12, 200, 140, false, pen(BLACK, 1.8f));
            }
            case "Salubra" -> {
                cloak(SAGE, ROSE);
                // Plump rosy charm-slug with long drooping antennae & joyful lashes!
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 6, -15);
                    path.quadTo(s * 16, -27, s * 22, -16);
                    c.drawPath(path, pen(BLACK, 3.4f));
                    c.drawPath(path, pen(ROSE, 1.8f));
                    c.drawCircle(s * 22, -16, 2.8f, fill(ROSE));
                }
                headOval(18, 16, ROSE);
                eyes(6.8f, -2, 3f, 3.8f, BLACK);
                for (int s : new int[]{-1, 1}) c.drawLine(s * 9, -4, s * 13, -7, pen(BLACK, 1.8f));
                c.drawArc(-7, 3, 7, 11, 15, 150, false, pen(BLACK, 2f));
            }
            case "Leg Eater" -> {
                cloak(OCHRE, SAGE);
                // Twitching jagged mantis-termite antennae & biting mandibles.
                for (int s : new int[]{-1, 1}) {
                    c.drawLine(s * 6, -15, s * 14, -25, pen(BLACK, 2.8f));
                    c.drawLine(s * 14, -25, s * 21, -20, pen(SAGE, 1.6f));
                }
                headOval(16, 15, SAGE);
                // Squinting sneaky eyes & curved biting pincers.
                for (int s : new int[]{-1, 1}) {
                    c.drawLine(s * 3, -3, s * 10, -1, pen(BLACK, 2.4f));
                    path.rewind();
                    path.moveTo(s * 11, 6); path.quadTo(s * 9, 14, s * 3, 12);
                    c.drawPath(path, pen(BLACK, 3.4f));
                    c.drawPath(path, pen(CREAM, 1.6f));
                }
            }
            case "Millibelle" -> {
                cloak(GOLD, CREAM);
                // Curled golden-rimmed banker carapace hood + prim spectacles.
                c.drawOval(-21, -20, 21, 16, fill(GOLD));
                c.drawOval(-21, -20, 21, 16, pen(BLACK, 2.2f));
                headOval(15.5f, 14.5f, SILVER);
                eyes(6.5f, -1.5f, 2.5f, 3.2f, BLACK);
                glasses(6.5f, -1.5f, 5.8f);
                c.drawArc(-4, 6, 4, 10, 20, 140, false, pen(BLACK, 1.5f));
            }
            case "Relic Seeker Lemm" -> {
                cloak(OCHRE, BLUE);
                // Tall gaunt scholar horns & elongated tapered beak-chin.
                bothHorns(4, -14, 16, -22, 17, -27, BLUE);
                path.rewind();
                path.moveTo(-15, -5);
                path.cubicTo(-15, -18, 15, -18, 15, -5);
                path.cubicTo(15, 8, 6, 16, 0, 19);
                path.cubicTo(-6, 16, -15, 8, -15, -5);
                path.close();
                c.drawPath(path, fill(BLUE));
                c.drawPath(path, pen(BLACK, 2.2f));
                eyes(5.8f, -2, 2.8f, 3.6f, BLACK);
                c.drawLine(0, 5, 0, 16, pen(0x77101423, 1.6f));
            }
            case "Tuk" -> {
                cloak(TEAL, SAGE);
                bothHorns(6, -13, 21, -24, 19, -9, SAGE);
                headOval(16, 14.5f, SAGE);
                eyes(6.2f, -1.5f, 3.2f, 3.8f, BLACK);
                c.drawArc(-6, 4, 6, 10, 15, 150, false, pen(BLACK, 1.8f));
            }
            case "Little Fool" -> {
                cloak(ROSE, GOLD);
                // Twin drooping Colosseum jester cap lobes with gold bells!
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 3, -14);
                    path.cubicTo(s * 12, -28, s * 26, -24, s * 22, -9);
                    path.quadTo(s * 16, -13, s * 10, -10);
                    path.close();
                    c.drawPath(path, fill(WINE));
                    c.drawPath(path, pen(BLACK, 2f));
                    c.drawCircle(s * 22, -9, 3, fill(GOLD));
                    c.drawCircle(s * 22, -9, 3, pen(BLACK, 1.2f));
                }
                headOval(15.5f, 15, INK);
                eyes(5.8f, -1.5f, 2.8f, 3.8f, CREAM);
                c.drawArc(-5, 5, 5, 10, 20, 140, false, pen(CREAM, 1.6f));
            }
            case "Nailsmith" -> {
                cloak(OCHRE, SILVER);
                // Heavy outward-sweeping beetle horns & bushy silver smith mustache.
                bothHorns(7, -11, 22, -14, 21, -26, SILVER);
                headOval(17, 15.5f, SILVER);
                eyes(6.5f, -4.5f, 3f, 3.6f, BLACK);
                // Heavy braided mustache/mandibles.
                path.rewind();
                path.moveTo(-15, 6.5f);
                path.quadTo(0, .5f, 15, 6.5f);
                path.quadTo(8, 15, 0, 10.5f);
                path.quadTo(-8, 15, -15, 6.5f);
                path.close();
                c.drawPath(path, fill(WHITE));
                c.drawPath(path, pen(BLACK, 1.8f));
            }
            case "Nailmaster Mato", "Nailmaster Sheo", "Nailmaster Oro" -> {
                int coat = name.endsWith("Mato") ? TEAL : name.endsWith("Sheo") ? ROSE : WINE;
                cloak(coat, CREAM);
                if (name.endsWith("Sheo")) {
                    // Painter's brush peeking behind Sheo's shoulder!
                    c.drawLine(14, 16, 25, -19, pen(OCHRE, 3.6f));
                    c.drawCircle(25, -20, 4.2f, fill(RED));
                    c.drawCircle(-11, 17, 2.6f, fill(GOLD));
                    c.drawCircle(9, 19, 2.4f, fill(BLUE));
                }
                bothHorns(6, -13, 18, -18, 21, -28, CREAM);
                headOval(15.5f, 15.5f, CREAM);
                eyes(5.8f, -3, 2.8f, 3.8f, BLACK);
                // Iconic bushy Nailmaster white eyebrows!
                for (int s : new int[]{-1, 1}) {
                    float slant = name.endsWith("Oro") ? 3.5f : name.endsWith("Mato") ? -1.5f : 0;
                    c.drawLine(s * 2, -8 + slant, s * 13, -10 - slant, pen(WHITE, 3.6f));
                    c.drawLine(s * 2, -8 + slant, s * 13, -10 - slant, pen(BLACK, 1.2f));
                }
                beard(WHITE, 4, 24);
            }
            case "Snail Shaman" -> {
                cloak(TEAL, 0xff92e0dc);
                // Iconic giant coiled spiral snail-shell hood!
                c.drawCircle(0, -4, 22, fill(INK));
                c.drawCircle(0, -4, 22, pen(BLACK, 2.4f));
                c.drawArc(-19, -23, 19, 15, 190, 235, false, pen(0xffa6b0da, 3f));
                c.drawArc(-13, -18, 13, 8, 200, 195, false, pen(0xff7c86b4, 2.3f));
                c.drawArc(-7, -13, 7, 1, 205, 165, false, pen(0xffb4bee6, 1.6f));
                // Dark hooded recess with eerie glowing pale shaman eyes!
                c.drawOval(-13, -9, 13, 13, fill(BLACK));
                eyes(5.2f, 1, 2.9f, 3.8f, CREAM);
                c.drawArc(-18, 7, 18, 21, 18, 144, false, pen(TEAL, 5));
            }
            case "The Hunter" -> {
                // Dark leafy cavern silhouette with SIX glowing eyes peeking out!
                c.drawOval(-23, -18, 23, 24, fill(SLATE));
                c.drawOval(-23, -18, 23, 24, pen(BLACK, 2.4f));
                // Hanging green moss fronds & thorny crown.
                for (int i = -2; i <= 2; i++) {
                    c.drawOval(i * 8 - 7, -23 + Math.abs(i) * 2, i * 8 + 7, -8 + Math.abs(i) * 3, fill(MOSS));
                    c.drawOval(i * 8 - 7, -23 + Math.abs(i) * 2, i * 8 + 7, -8 + Math.abs(i) * 3, pen(BLACK, 1.6f));
                }
                c.drawOval(-17, -10, 17, 15, fill(BLACK));
                // Iconic six glowing Hunter eyes in 3 pairs!
                float[][] hex = {{-7, -4}, {7, -4}, {-9, 2}, {9, 2}, {-5, 8}, {5, 8}};
                for (float[] e : hex) {
                    c.drawOval(e[0] - 4, e[1] - 3, e[0] + 4, e[1] + 3, fill(0x40a4f0a8));
                    c.drawOval(e[0] - 2.6f, e[1] - 1.8f, e[0] + 2.6f, e[1] + 1.8f, fill(WHITE));
                }
            }
            case "Seer" -> {
                cloak(ROSE, GOLD);
                // Huge feathery moth antennae & fluffy elder moth collar!
                for (int i = 0; i < 2; i++) {
                    c.scale(-1, 1);
                    path.rewind();
                    path.moveTo(6, -13);
                    path.cubicTo(14, -28, 28, -26, 24, -10);
                    path.quadTo(18, -14, 10, -8);
                    path.close();
                    c.drawPath(path, fill(PURPLE));
                    c.drawPath(path, pen(BLACK, 1.8f));
                    c.drawLine(9, -14, 21, -20, pen(CREAM, 1.2f));
                }
                headOval(16, 15, PURPLE);
                eyes(6.5f, -1.5f, 3.6f, 4.4f, BLACK);
                // Warm fluffy cream moth mane around neck.
                for (int i = -2; i <= 2; i++) {
                    c.drawCircle(i * 6.5f, 12 + Math.abs(i) * 1.2f, 5.8f, fill(CREAM));
                }
                c.drawArc(-19, 7, 19, 20, 15, 150, false, pen(0x88705882, 1.5f));
            }
            case "Grubfather" -> {
                // Giant plump cheerful emerald Grubfather!
                c.drawOval(-24, -2, 24, 26, fill(0xff529468));
                c.drawOval(-24, -2, 24, 26, pen(BLACK, 2.2f));
                c.drawArc(-18, 9, 18, 20, 20, 140, false, pen(0xff316346, 2.2f));
                for (int s : new int[]{-1, 1}) {
                    c.drawLine(s * 6, -15, s * 13, -25, pen(BLACK, 3.4f));
                    c.drawLine(s * 6, -15, s * 13, -25, pen(SAGE, 1.8f));
                    c.drawCircle(s * 13, -25, 2.8f, fill(SAGE));
                }
                headOval(18, 15, SAGE);
                eyes(6.5f, -3, 2.8f, 3.5f, BLACK);
                // Curled happy whiskers & rosy jowls.
                c.drawArc(-13, 3, 13, 14, 200, 140, false, pen(0xff234c38, 2.5f));
                for (int s : new int[]{-1, 1}) c.drawCircle(s * 11, 2, 2.6f, fill(0xaaef788c));
            }
            case "Myla" -> {
                cloak(GOLD, OCHRE);
                headOval(15.5f, 14.5f, ROSE);
                // Golden miner's helmet with bright glowing crystal headlamp!
                c.drawArc(-19, -24, 19, -2, 180, 180, true, fill(GOLD));
                c.drawArc(-19, -24, 19, -2, 180, 180, true, pen(BLACK, 2.1f));
                c.drawRoundRect(-22, -12, 22, -7, 3, 3, fill(OCHRE));
                c.drawRoundRect(-22, -12, 22, -7, 3, 3, pen(BLACK, 1.8f));
                c.drawCircle(0, -16, 5.2f, fill(0x66fff5b0));
                c.drawCircle(0, -16, 3.6f, fill(WHITE));
                c.drawCircle(0, -16, 3.6f, pen(GOLD, 1.4f));
                eyes(5.8f, 0, 2.8f, 3.5f, BLACK);
                c.drawArc(-4.5f, 4.5f, 4.5f, 9.5f, 20, 140, false, pen(BLACK, 1.7f));
            }
            case "Willoh" -> {
                cloak(WINE, ROSE);
                // Graceful long slender giraffe-bug neck & feathered antennae!
                c.drawRoundRect(-7, 2, 7, 22, 3, 3, fill(ROSE));
                c.drawRoundRect(-7, 2, 7, 22, 3, 3, pen(BLACK, 1.8f));
                for (int s : new int[]{-1, 1}) {
                    c.drawLine(s * 5, -18, s * 13, -27, pen(BLACK, 3f));
                    c.drawLine(s * 5, -18, s * 13, -27, pen(ROSE, 1.6f));
                    c.drawCircle(s * 13, -27, 2.8f, fill(WINE));
                }
                c.save();
                c.translate(0, -4);
                headOval(13.5f, 12.5f, ROSE);
                eyes(5.5f, -2, 2.5f, 3f, BLACK);
                c.drawLine(-9, -4, -3, -4, pen(BLACK, 1.5f));
                c.drawLine(3, -4, 9, -4, pen(BLACK, 1.5f));
                c.restore();
            }
            case "Eternal Emilitia" -> {
                cloak(PURPLE, GOLD);
                // Tall ornate aristocratic gilded crown-crest!
                path.rewind();
                path.moveTo(-14, -10); path.lineTo(-17, -26); path.lineTo(-7, -17);
                path.lineTo(0, -29); path.lineTo(7, -17); path.lineTo(17, -26); path.lineTo(14, -10);
                path.close();
                c.drawPath(path, fill(GOLD));
                c.drawPath(path, pen(BLACK, 2f));
                headOval(15.5f, 15, CREAM);
                eyes(6, -1.5f, 2.8f, 3.6f, BLACK);
                for (int s : new int[]{-1, 1}) c.drawLine(s * 8.5f, -3.5f, s * 12.5f, -6.5f, pen(BLACK, 1.7f));
                c.drawArc(-5.5f, 4, 5.5f, 10, 15, 150, false, pen(BLACK, 1.8f));
            }
            case "Grey Mourner" -> {
                cloak(INK, SILVER);
                // Flowing ethereal pale-silver mourning veil draping past the shoulders!
                path.rewind();
                path.moveTo(0, -25);
                path.cubicTo(18, -25, 24, -4, 22, 22);
                path.lineTo(11, 17); path.lineTo(-11, 17); path.lineTo(-22, 22);
                path.cubicTo(-24, -4, -18, -25, 0, -25);
                path.close();
                c.drawPath(path, fill(SILVER));
                c.drawPath(path, pen(BLACK, 2.1f));
                headOval(13.5f, 15, WHITE);
                // Gentle downcast eyes & translucent veil edge.
                for (int s : new int[]{-1, 1}) {
                    c.drawArc(s * 5.5f - 3.5f, -3, s * 5.5f + 3.5f, 3, 15, 150, false, pen(BLACK, 2.1f));
                }
                c.drawArc(-14, -19, 14, -6, 195, 150, false, pen(0x88707d99, 1.6f));
            }
            case "Mask Maker" -> {
                cloak(OCHRE, CREAM);
                // Tall eccentric painted theatrical mask with painted crimson swirls!
                bothHorns(5, -14, 19, -29, 22, -16, CREAM);
                headOval(17, 17, WHITE);
                c.drawArc(-13, -12, -3, 10, 120, 130, false, pen(WINE, 2.2f));
                c.drawArc(3, -12, 13, 10, -70, 130, false, pen(WINE, 2.2f));
                eyes(6.5f, -2, 3.6f, 4.6f, BLACK);
                c.drawOval(-3, 5, 3, 10, fill(BLACK));
            }
            case "Midwife" -> {
                cloak(WINE, PURPLE);
                // Serene smiling porcelain Deepnest mask emerging from dark silk hood!
                c.drawOval(-22, -21, 22, 17, fill(WINE));
                c.drawOval(-22, -21, 22, 17, pen(BLACK, 2.2f));
                headOval(15.5f, 15, 0xffd8c6ee);
                eyes(5.8f, -2.5f, 2.6f, 3.4f, BLACK);
                c.drawArc(-7, 2, 7, 10, 15, 150, false, pen(BLACK, 1.9f));
                // Subtle hidden vertical jaw seam hints.
                c.drawLine(-4, 7, -4, 11, pen(0x66402854, 1.2f));
                c.drawLine(4, 7, 4, 11, pen(0x66402854, 1.2f));
            }
            case "Bardoon" -> {
                // Broad wise caterpillar sage with segmented neck, drooping eyes & little tusks!
                c.drawOval(-24, 4, 24, 26, fill(BLUE));
                c.drawOval(-24, 4, 24, 26, pen(BLACK, 2.2f));
                c.drawArc(-20, 11, 20, 22, 15, 150, false, pen(SLATE, 2.2f));
                bothHorns(8, -13, 17, -23, 21, -16, TEAL);
                headOval(20, 15, TEAL);
                eyes(7.5f, -2, 3.4f, 4.2f, BLACK);
                glasses(7.5f, -2, 6f);
                // Small wise ivory tusks/whiskers.
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 6, 7); path.quadTo(s * 12, 15, s * 15, 12);
                    c.drawPath(path, pen(BLACK, 3.4f));
                    c.drawPath(path, pen(CREAM, 1.8f));
                }
            }
            case "White Lady" -> {
                cloak(0xffdbe6d4, GOLD);
                // Radiant pale-white organically curved branching tree-root crown!
                for (int i = 0; i < 2; i++) {
                    c.scale(-1, 1);
                    path.rewind();
                    path.moveTo(4, -14); path.quadTo(8, -24, 15, -27);
                    c.drawPath(path, pen(WHITE, 3f));
                    path.rewind();
                    path.moveTo(8, -19); path.quadTo(16, -21, 22, -18);
                    c.drawPath(path, pen(WHITE, 2.2f));
                    path.rewind();
                    path.moveTo(10, -13); path.quadTo(18, -13, 23, -8);
                    c.drawPath(path, pen(WHITE, 2.2f));
                }
                c.drawLine(0, -15, 0, -28, pen(WHITE, 3f));
                headOval(15, 15.5f, WHITE);
                // Serene veiled luminous face.
                for (int s : new int[]{-1, 1}) {
                    c.drawArc(s * 5.5f - 3.2f, -3, s * 5.5f + 3.2f, 3, 20, 140, false, pen(0xff6b788e, 1.9f));
                }
                c.drawArc(-17, 5, 17, 19, 20, 140, false, pen(SAGE, 4.2f));
                c.drawCircle(0, 13, 2.8f, fill(GOLD));
            }
            case "Grimm" -> {
                // High-collared scarlet & black Troupe Master vampire cloak!
                cloak(SLATE, RED);
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 10, 15); path.lineTo(s * 24, 4); path.lineTo(s * 20, 22); path.close();
                    c.drawPath(path, fill(WINE)); c.drawPath(path, pen(BLACK, 1.8f));
                }
                // Tall swept-back scarlet-edged horns & pale mask with crimson eye-streaks!
                bothHorns(5, -13, 18, -19, 22, -29, SLATE);
                path.rewind();
                path.moveTo(-15, -6);
                path.cubicTo(-15, -18, 15, -18, 15, -6);
                path.cubicTo(15, 8, 7, 16, 0, 19);
                path.cubicTo(-7, 16, -15, 8, -15, -6);
                path.close();
                c.drawPath(path, fill(WHITE));
                c.drawPath(path, pen(BLACK, 2.2f));
                // Iconic vertical dark eye streaks & glowing crimson eyes.
                for (int s : new int[]{-1, 1}) {
                    path.rewind();
                    path.moveTo(s * 3.5f, -9); path.lineTo(s * 11, -13); path.lineTo(s * 9.5f, 8); path.lineTo(s * 4, 2); path.close();
                    c.drawPath(path, fill(BLACK));
                    c.drawOval(s * 7 - 2.2f, -4.5f, s * 7 + 2.2f, 1.5f, fill(RED));
                }
                c.drawCircle(0, 16, 2.5f, fill(RED));
            }
            case "Brumm" -> {
                cloak(WINE, RED);
                bothHorns(7, -12, 20, -24, 21, -12, SILVER);
                headOval(17.5f, 15, SILVER);
                eyes(6.8f, -1.5f, 3.2f, 4.6f, BLACK);
                c.drawArc(-18, 5, 18, 18, 18, 144, false, pen(WINE, 6));
                c.drawArc(-18, 5, 18, 18, 18, 144, false, pen(RED, 1.4f));
            }
            case "Divine" -> {
                cloak(WINE, ROSE);
                // Twin curled head-lobes, dramatic lashes & cheeky toothy grin!
                for (int s : new int[]{-1, 1}) {
                    c.drawOval(s * 11 - 8, -26, s * 11 + 8, -9, fill(ROSE));
                    c.drawOval(s * 11 - 8, -26, s * 11 + 8, -9, pen(BLACK, 2f));
                }
                headOval(16.5f, 15, ROSE);
                eyes(6.2f, -2.5f, 3f, 3.8f, BLACK);
                for (int s : new int[]{-1, 1}) c.drawLine(s * 8.5f, -4.5f, s * 13, -7.5f, pen(BLACK, 1.8f));
                // Wide grin with tiny teeth.
                c.drawArc(-8, 2, 8, 11, 10, 160, true, fill(BLACK));
                c.drawLine(-5, 6.5f, 5, 6.5f, pen(WHITE, 1.8f));
            }
        }
        c.restore();
    }
}
