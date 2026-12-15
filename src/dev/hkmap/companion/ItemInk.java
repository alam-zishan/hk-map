package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Miniatures drawn on a 64-unit square, with the origin moved to the center. */
final class ItemInk {
    private static final int IVORY = 0xfffff5d7, GOLD = 0xffe6aa59, DARK = 0xff1c2034,
            ICE = 0xffafeffc, STEEL = 0xff8ba4c4, ROSE = 0xffff8cad, MOSS = 0xffaeda82,
            SAND = 0xffbf8153, LILAC = 0xffc09bee, WHITE = 0xfffaf8ff;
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

    private void stone(int face, int edge, int... xy) {
        Path path = new Path();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i+1]);
        path.close();
        if (face != 0) c.drawPath(path, fill(face));
        if (edge != 0) c.drawPath(path, pen(edge, 2));
    }

    private void bead(int x, int y, int r, int color) {
        c.drawCircle(x, y, r, fill(color));
        c.drawCircle(x - r*.3f, y - r*.36f, r*.24f, fill(0xcaffffff));
    }

    void draw(String item) {
        c.translate(32,32);
        switch (item) {
            case "Pale Ore", "Crystal Heart" -> {
                int color = item.equals("Pale Ore") ? STEEL : 0xffda73c7;
                for (int turn : new int[]{-42, 45, 0}) {
                    c.save();
                    c.rotate(turn, 0, 14);
                    if (turn != 0) c.scale(.9f,.7f);
                    stone(color, WHITE, -11,10,-9,-15,0,-27,10,-14,11,8,0,21);
                    stone(0x8fffffff,0, -9,-15,0,-27,3,-9,0,21);
                    stone(0x513a1855,0, 3,-9,10,-14,11,8,0,21);
                    c.drawLine(-8,-14,2,-9,pen(WHITE,1.6f));
                    c.restore();
                }
            }
            case "Rancid Eggs", "Arcane Egg" -> {
                boolean rare = item.equals("Arcane Egg");
                int rim = rare ? LILAC : 0xffdac977;
                Path shell = new Path();
                shell.moveTo(0,-24);
                shell.cubicTo(11,-24,21,1,18,12);
                shell.cubicTo(12,30,-17,27,-19,9);
                shell.cubicTo(-20,-3,-10,-24,0,-24);
                c.drawPath(shell,fill(rare ? 0xff453660 : 0xff837745));
                c.drawPath(shell,pen(rim,3));
                if (rare) {
                    stone(0xff292040,rim, 0,-18,10,1,0,19,-10,1);
                    bead(0,1,4,IVORY);
                } else {
                    bead(-4,11,8,0xffa8ae65); bead(9,6,5,rim); bead(0,-6,5,rim);
                    c.drawArc(-18,-22,16,25,125,74,false,pen(IVORY,2));
                }
            }
            case "Mask Shards", "Vessel Fragments" -> {
                boolean mask = item.equals("Mask Shards");
                Path chip = new Path();
                chip.moveTo(-16,-23); chip.quadTo(12,-22,20,-12);
                chip.quadTo(20,16,-6,25);
                chip.lineTo(-4,13); chip.lineTo(-16,8); chip.lineTo(-11,0); chip.close();
                c.drawPath(chip,fill(mask ? IVORY : STEEL));
                c.drawPath(chip,pen(WHITE,2));
                if (mask) c.drawOval(-4,-11,9,6,fill(DARK));
                else {
                    c.drawArc(-32,-23,20,19,300,135,false,pen(DARK,4));
                    c.drawArc(-33,-19,14,12,307,137,false,pen(ICE,3));
                }
            }
            case "Simple Keys", "Shopkeeper's Key", "Elegant Key", "Love Key" -> key(item);
            case "City Crest", "King's Brand", "King's Idol", "Hallownest Seal", "Hunter's Mark" -> {
                int metal = switch (item) {
                    case "City Crest" -> SAND;
                    case "King's Idol" -> GOLD;
                    case "Hunter's Mark" -> MOSS;
                    default -> STEEL;
                };
                if (item.equals("Hallownest Seal")) {
                    c.drawCircle(0,0,23,fill(0xff495675));
                    c.drawCircle(0,0,22,pen(ICE,3));
                    c.drawCircle(0,0,17,pen(DARK,2));
                    c.scale(.7f,.7f);
                } else if (item.equals("King's Idol")) {
                    stone(SAND,IVORY,-16,25,-11,8,11,8,16,25);
                    c.translate(0,-4); c.scale(.8f,.8f);
                } else if (item.equals("Hunter's Mark")) {
                    for (int i=0;i<6;i++) {
                        c.rotate(60);
                        stone(MOSS,0, -3,-14,0,-28,3,-14);
                    }
                    c.scale(.65f,.65f);
                } else if (item.equals("City Crest")) {
                    stone(0xff794b40,GOLD, -20,-18,20,-18,20,9,0,25,-20,9);
                    c.scale(.74f,.74f);
                }
                stone(metal,IVORY,-22,-17,-9,-6,0,-24,9,-6,22,-17,15,7,0,21,-15,7);
                stone(DARK,IVORY, -7,1,0,-9,7,1,0,14);
                bead(0,1,3,IVORY);
            }
            case "Lumafly Lantern" -> {
                c.drawCircle(0,-19,7,pen(GOLD,3));
                c.drawOval(-14,-13,14,18,fill(IVORY));
                c.drawOval(-15,-14,15,19,pen(SAND,3));
                c.drawOval(-7,-15,7,18,pen(GOLD,2));
                stone(GOLD,IVORY, -17,-11,-8,-19,8,-19,17,-11);
                stone(SAND,GOLD, -15,17,15,17,11,23,-11,23);
                bead(1,0,5,WHITE);
            }
            case "Tram Pass" -> {
                c.rotate(-23);
                c.drawRoundRect(-23,-16,23,16,5,5,fill(0xff436378));
                c.drawRoundRect(-23,-16,23,16,5,5,pen(GOLD,2));
                c.drawLine(-11,-15,-11,15,pen(IVORY,2));
                c.drawRoundRect(-5,-10,16,6,4,4,fill(IVORY));
                for (int i : new int[]{-1,7}) c.drawRect(i,-6,i+5,0,fill(DARK));
                c.drawLine(-5,11,16,11,pen(ICE,2));
            }
            case "Hunter's Journal", "Wanderer's Journal" -> {
                c.rotate(13);
                int leather = item.startsWith("Hunter") ? 0xff53765e : 0xff9d5b42;
                c.drawRoundRect(-18,-19,18,23,4,4,fill(IVORY));
                c.drawRoundRect(-19,-23,17,18,4,4,fill(leather));
                c.drawRoundRect(-19,-23,17,18,4,4,pen(GOLD,2));
                c.drawLine(-12,-22,-12,18,pen(IVORY,2));
                stone(DARK,GOLD, -7,-2,3,-13,13,-2,3,9);
                bead(3,-2,4,IVORY);
            }
            case "Delicate Flower", "Salubra's Blessing" -> {
                boolean flower = item.startsWith("Delicate");
                for (int i=0;i<6;i++) {
                    c.rotate(60);
                    c.drawOval(-8,-25,8,-1,fill(flower ? WHITE : ROSE));
                    c.drawOval(-8,-25,8,-1,pen(flower ? STEEL : 0xffa55283,1.5f));
                    c.drawLine(0,-16,0,-3,pen(flower ? STEEL : IVORY,2));
                }
                bead(0,0,8,flower ? GOLD : LILAC);
            }
            case "Map", "Collector's Map" -> {
                stone(0xffcb986a,IVORY, -24,-14,-8,-22,8,-15,24,-21,24,15,8,22,-8,15,-24,21);
                stone(0xfff4d8a3,0, -8,-21,8,-14,8,21,-8,14);
                c.drawLine(-17,10,-4,-6,pen(SAND,3));
                c.drawLine(-4,-6,12,1,pen(SAND,3));
                bead(12,1,6,item.startsWith("Collector") ? MOSS : 0xffaf4355);
            }
            case "Quill" -> {
                stone(IVORY,WHITE,-14,10,-9,-12,-4,-7,-4,-16,22,-25,18,-5,8,-3,13,0,1,8);
                c.drawLine(-22,24,14,-17,pen(SAND,3));
            }
            case "Mothwing Cloak", "Shade Cloak" -> {
                int cloth = item.startsWith("Moth") ? 0xff4f93bd : 0xff473a65;
                stone(cloth,ICE, 0,-19,11,-12,25,20,8,12,1,22,-7,11,-25,19,-12,-11);
                c.drawLine(-3,-7,-11,10,pen(ICE,2)); c.drawLine(4,-6,12,12,pen(ICE,2));
                c.drawOval(-12,-22,12,-6,fill(DARK)); c.drawOval(-12,-22,12,-6,pen(ICE,3));
                bead(1,-7,4,GOLD);
            }
            case "Mantis Claw" -> {
                for (int i=0;i<3;i++) {
                    Path claw = new Path();
                    claw.moveTo(-20,21); claw.quadTo(-6,-16,22,-23);
                    claw.quadTo(-1,-7,-10,24); claw.close();
                    c.drawPath(claw,fill(i==0 ? IVORY : STEEL)); c.drawPath(claw,pen(WHITE,1));
                    c.translate(5,5); c.scale(.8f,.8f);
                }
            }
            case "Monarch Wings" -> {
                for (int side=0;side<2;side++) {
                    c.scale(-1,1);
                    c.save();
                    for (int i=0;i<3;i++) {
                        c.rotate(25);
                        c.drawOval(-6,-28,6,4,fill(i==0 ? WHITE : ICE));
                        c.drawOval(-6,-28,6,4,pen(STEEL,1.4f));
                    }
                    c.restore();
                    c.drawLine(1,0,12,18,pen(WHITE,3));
                }
                bead(0,0,4,IVORY);
            }
            case "Isma's Tear", "Focus", "Dreamgate" -> {
                int color = item.equals("Focus") ? ICE : item.equals("Dreamgate") ? LILAC : MOSS;
                c.drawOval(-18,-18,18,21,pen(color,2));
                if (item.equals("Dreamgate")) {
                    c.drawOval(-10,-19,10,22,pen(IVORY,3));
                    c.drawLine(-22,22,22,22,pen(LILAC,3));
                    bead(0,0,5,GOLD);
                } else {
                    stone(color,WHITE,-11,6,0,-15,11,6,6,14,-6,14);
                    bead(-3,6,4,IVORY);
                    if (item.equals("Focus")) for (int i=0;i<8;i++) {
                        c.rotate(45); c.drawLine(0,-22,0,-26,pen(WHITE,2));
                    }
                }
            }
            case "Dream Nail", "Awoken Dream Nail", "Dash Slash", "Great Slash", "Cyclone Slash" -> {
                int color = item.startsWith("Awoken") ? ROSE : item.startsWith("Dream") ? LILAC : ICE;
                if (item.equals("Cyclone Slash")) c.drawOval(-25,-11,25,11,pen(WHITE,3));
                if (item.equals("Great Slash")) c.drawArc(-23,-25,28,25,-90,120,false,pen(IVORY,4));
                if (item.equals("Dash Slash")) for (int i=0;i<3;i++) c.drawLine(-24,-8+i*6,-7,-8+i*6,pen(STEEL,3));
                c.rotate(item.equals("Dash Slash") ? 90 : 39);
                c.drawLine(0,5,0,26,pen(GOLD,5));
                stone(color,WHITE, -7,4,0,-29,7,4,0,12);
                c.drawLine(0,-17,0,6,pen(DARK,2));
                bead(0,13,4,GOLD);
                if (item.contains("Dream")) c.drawOval(-13,-14,13,0,pen(color,2));
            }
            case "Vengeful Spirit", "Shade Soul", "Descending Dark", "Desolate Dive", "Howling Wraiths", "Abyss Shriek" -> {
                int spirit = switch(item) {
                    case "Shade Soul", "Descending Dark", "Abyss Shriek" -> 0xff715580;
                    default -> 0xffccf4ff;
                };
                if (item.equals("Descending Dark") || item.equals("Desolate Dive")) c.rotate(90);
                if (item.equals("Howling Wraiths") || item.equals("Abyss Shriek")) c.rotate(-90);
                stone(spirit,WHITE, -26,-15,5,-14,20,-8,25,0,20,8,5,14,-26,15,-14,5,-24,0,-14,-5);
                c.drawOval(-5,-14,24,14,fill(spirit));
                for (int y : new int[]{-6,6}) c.drawOval(7,y-3,18,y+2,fill(spirit==0xff715580 ? WHITE : DARK));
            }
            default -> pin(item);
        }
    }

    private void key(String name) {
        int metal = switch (name) {
            case "Shopkeeper's Key" -> GOLD;
            case "Elegant Key" -> WHITE;
            case "Love Key" -> ROSE;
            default -> STEEL;
        };
        c.rotate(36);
        c.drawLine(0,-8,0,26,pen(metal,5));
        c.drawLine(0,23,10,23,pen(metal,5));
        c.drawLine(0,15,6,15,pen(metal,4));
        if (name.equals("Love Key")) {
            bead(-6,-18,8,metal); bead(6,-18,8,metal);
            stone(metal,0,-13,-14,13,-14,0,-1);
        } else if (name.equals("Elegant Key")) {
            for (int x : new int[]{-7,7}) c.drawCircle(x,-14,6,pen(IVORY,3));
            c.drawCircle(0,-21,6,pen(WHITE,3));
        } else if (name.startsWith("Shop")) {
            stone(DARK,metal, -12,-14,0,-26,12,-14,0,-2);
            bead(0,-14,5,metal);
        } else c.drawCircle(0,-15,10,pen(metal,5));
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
        stone(color,IVORY,-6,6,0,26,6,6);
        c.translate(0,-7);
        c.drawCircle(0,0,18,fill(DARK));
        c.drawCircle(0,0,18,pen(color,3));
        switch (name) {
            case "Bench" -> {
                c.drawLine(-11,1,11,1,pen(color,4));
                for(int x : new int[]{-7,7}) c.drawLine(x,-7,x,8,pen(color,2));
            }
            case "Vendor" -> c.drawRoundRect(-8,-6,8,8,4,4,pen(color,3));
            case "Stag Station", "Whispering Root" -> {
                for(int x : new int[]{-10,10}) c.drawLine(x,-9,0,2,pen(color,3));
                c.drawLine(0,2,0,10,pen(color,3));
            }
            case "Tram" -> {
                c.drawRect(-8,-8,8,5,pen(color,3));
                for(int x : new int[]{-5,5}) c.drawCircle(x,9,2,fill(color));
            }
            case "Hot Spring" -> {
                for(int x : new int[]{-6,0,6}) c.drawLine(x,-5,x,3,pen(color,2));
                c.drawLine(-10,8,10,8,pen(color,2));
            }
            case "Warrior's Grave" -> {
                c.drawLine(0,-10,0,10,pen(color,3)); c.drawLine(-6,-4,6,-4,pen(color,3));
            }
            case "Black Egg", "Lifeblood Cocoon" -> c.drawOval(-6,-10,6,10,pen(color,3));
            case "Dreamers" -> {
                for (int x : new int[]{-7,0,7}) c.drawOval(x-2,-6,x+2,6,fill(color));
            }
            case "Shell" -> c.drawArc(-10,-10,10,10,20,270,false,pen(color,4));
            case "Scarab" -> c.drawOval(-8,-10,8,10,fill(color));
            case "Token" -> stone(color,0, -10,0,0,-11,10,0,0,11);
            case "Gleaming" -> {
                for(int i=0;i<4;i++){ c.rotate(45); c.drawLine(-10,0,10,0,pen(color,2)); }
            }
        }
    }
}
