package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Original busts for confirmed residents. Silhouette, eyes and costume are chosen separately. */
final class ResidentInk {
    private static final int BLACK = 0xff101423, CREAM = 0xffffedc6, GOLD = 0xffe1aa5e, SAGE = 0xff8abb8a,
            SILVER = 0xffc6d4e4, ROSE = 0xffda8c9d, BLUE = 0xff6b96bd, INK = 0xff55597d,
            WINE = 0xffac4762, TEAL = 0xff4e9297, PURPLE = 0xff9c7cbe, OCHRE = 0xffba7042;
    private enum Head { ANTENNA, TUFT, HOOD, CAP, HORNS, PLUME, CROWN, EARS }
    private enum Face { SPECTACLES, SMILE, WHISKERS, VEIL, SCARF, BEARD, LASHES }
    private record Design(int shell, int coat, Head head, Face face) {}
    private static Design design(String name) {
        return switch (name) {
            case "Elderbug" -> new Design(SILVER, INK, Head.HORNS, Face.BEARD);
            case "Iselda" -> new Design(CREAM, WINE, Head.PLUME, Face.LASHES);
            case "Sly" -> new Design(SILVER, OCHRE, Head.EARS, Face.SPECTACLES);
            case "Bretta" -> new Design(ROSE, PURPLE, Head.TUFT, Face.SMILE);
            case "Confessor Jiji" -> new Design(INK, PURPLE, Head.HOOD, Face.VEIL);
            case "Steel Soul Jinn" -> new Design(SILVER, BLUE, Head.CROWN, Face.VEIL);
            case "Nymm" -> new Design(CREAM, OCHRE, Head.CAP, Face.SMILE);
            case "Cornifer" -> new Design(CREAM, OCHRE, Head.ANTENNA, Face.SPECTACLES);
            case "The Last Stag" -> new Design(TEAL, INK, Head.HORNS, Face.WHISKERS);
            case "Quirrel" -> new Design(INK, BLUE, Head.CAP, Face.SCARF);
            case "Cloth" -> new Design(OCHRE, SAGE, Head.HOOD, Face.SMILE);
            case "Zote" -> new Design(CREAM, INK, Head.HORNS, Face.WHISKERS);
            case "Tiso" -> new Design(INK, TEAL, Head.HOOD, Face.SCARF);
            case "Mister Mushroom" -> new Design(CREAM, WINE, Head.CAP, Face.WHISKERS);
            case "Salubra" -> new Design(ROSE, SAGE, Head.ANTENNA, Face.LASHES);
            case "Leg Eater" -> new Design(SAGE, OCHRE, Head.TUFT, Face.WHISKERS);
            case "Millibelle" -> new Design(SILVER, GOLD, Head.HOOD, Face.SPECTACLES);
            case "Relic Seeker Lemm" -> new Design(BLUE, OCHRE, Head.TUFT, Face.BEARD);
            case "Tuk" -> new Design(SAGE, TEAL, Head.EARS, Face.SMILE);
            case "Little Fool" -> new Design(INK, ROSE, Head.PLUME, Face.SMILE);
            case "Nailsmith" -> new Design(SILVER, OCHRE, Head.TUFT, Face.WHISKERS);
            case "Nailmaster Mato" -> new Design(CREAM, TEAL, Head.HORNS, Face.BEARD);
            case "Nailmaster Sheo" -> new Design(CREAM, ROSE, Head.CAP, Face.BEARD);
            case "Nailmaster Oro" -> new Design(CREAM, WINE, Head.TUFT, Face.BEARD);
            case "Snail Shaman" -> new Design(INK, TEAL, Head.ANTENNA, Face.BEARD);
            case "The Hunter" -> new Design(INK, SAGE, Head.TUFT, Face.SCARF);
            case "Seer" -> new Design(PURPLE, ROSE, Head.EARS, Face.VEIL);
            case "Grubfather" -> new Design(SAGE, TEAL, Head.ANTENNA, Face.WHISKERS);
            case "Myla" -> new Design(ROSE, GOLD, Head.CAP, Face.SMILE);
            case "Willoh" -> new Design(ROSE, WINE, Head.ANTENNA, Face.SCARF);
            case "Eternal Emilitia" -> new Design(CREAM, PURPLE, Head.CROWN, Face.LASHES);
            case "Grey Mourner" -> new Design(SILVER, INK, Head.EARS, Face.VEIL);
            case "Mask Maker" -> new Design(CREAM, OCHRE, Head.PLUME, Face.SPECTACLES);
            case "Midwife" -> new Design(PURPLE, WINE, Head.HOOD, Face.SMILE);
            case "Bardoon" -> new Design(TEAL, BLUE, Head.TUFT, Face.SPECTACLES);
            case "White Lady" -> new Design(CREAM, SAGE, Head.CROWN, Face.VEIL);
            case "Grimm" -> new Design(INK, WINE, Head.HORNS, Face.SCARF);
            case "Brumm" -> new Design(SILVER, WINE, Head.EARS, Face.SCARF);
            case "Divine" -> new Design(ROSE, WINE, Head.PLUME, Face.LASHES);
            default -> null;
        };
    }

    static boolean supports(String name) { return design(name) != null; }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Paint fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        return p;
    }
    private Paint pen(int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(color);
        return p;
    }

    void draw(Canvas c, String name) {
        Design d = design(name);
        if (d == null) return;
        c.translate(32, 32);
        int eyes = d.shell == INK || d.shell == TEAL ? CREAM : BLACK;
        Path shoulders = new Path();
        shoulders.moveTo(-23, 20);
        shoulders.cubicTo(-18,0, 18,0, 23,20);
        shoulders.quadTo(0,35,-23,20);
        c.drawPath(shoulders,fill(d.coat));
        c.drawPath(shoulders,pen(BLACK,2));
        for (int side = 0; side < 2; side++) {
            c.scale(-1,1);
            c.drawLine(14,15,4,22,pen(0x80242a46,3));
            Path tip = new Path();
            tip.moveTo(5,-12);
            switch (d.head) {
                case EARS -> tip.quadTo(30,-40,20,-5);
                case CROWN -> tip.lineTo(16,-25);
                case PLUME -> tip.cubicTo(0,-31,25,-30,20,-18);
                case TUFT -> { tip.lineTo(8,-24); tip.lineTo(13,-16); tip.lineTo(19,-21); }
                case HORNS -> tip.quadTo(20,-13,22,-28);
                case ANTENNA -> {
                    c.drawLine(7,-14,14,-25,pen(d.shell,2));
                    c.drawCircle(14,-25,3,fill(d.coat));
                }
                case HOOD -> c.drawOval(-23,-21,23,17,fill(d.coat));
                default -> {}
            }
            if (d.head != Head.HOOD && d.head != Head.CAP && d.head != Head.ANTENNA) {
                tip.quadTo(25,-12,16,2);
                tip.close();
                c.drawPath(tip,fill(d.head == Head.CROWN ? GOLD : d.shell));
                c.drawPath(tip,pen(0x64edf2ff,1.4f));
            }
        }
        c.drawOval(-19,-17,19,17,fill(d.shell));
        c.drawOval(-19,-17,19,17,pen(0x99080d20,2));
        c.drawArc(-16,-15,16,12,205,90,false,pen(0x77ffffff,2));
        if (d.head == Head.CAP) {
            c.drawArc(-21,-22,21,9,180,180,true,fill(d.coat));
            c.drawRoundRect(-24,-11,24,-6,3,3,fill(d.coat));
            c.drawCircle(0,-13,4,fill(CREAM));
        } else if (d.head == Head.CROWN) {
            c.drawOval(-4,-28,4,-11,fill(GOLD));
            c.drawCircle(0,-14,3,fill(d.coat));
        }
        for (int side=0; side<2; side++) {
            c.scale(-1,1);
            c.drawOval(5,-4,11,5,fill(eyes));
            c.drawCircle(7,-2,1.3f,fill(0xaaffffff));
            if (d.face == Face.SPECTACLES) c.drawCircle(8,0,7,pen(BLACK,2));
            if (d.face == Face.LASHES) c.drawLine(9,-2,13,-5,pen(BLACK,2));
        }
        switch (d.face) {
            case SPECTACLES -> c.drawLine(-2,0,2,0,pen(BLACK,2));
            case WHISKERS -> c.drawArc(-14,6,14,21,200,140,false,pen(eyes,3));
            case SMILE, LASHES -> c.drawArc(-5,5,5,11,20,140,false,pen(BLACK,1.7f));
            case BEARD -> {
                Path beard = new Path();
                beard.moveTo(-13,6); beard.quadTo(0,14,13,6);
                beard.quadTo(8,18,0,23); beard.quadTo(-8,18,-13,6);
                c.drawPath(beard,fill(CREAM));
                c.drawLine(0,11,0,17,pen(0x50925d54,2));
            }
            case SCARF, VEIL -> {
                c.drawArc(-20,-5,20,14,19,142,false,pen(d.coat,8));
                c.drawArc(-20,-5,20,14,19,142,false,pen(0x77ffffff,1.5f));
                c.drawCircle(0,13,3,fill(GOLD));
            }
        }
    }
}
