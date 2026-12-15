package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Field-guide symbols. Shared silhouettes identify related types of wildlife. */
final class CreatureInk {
    private static final int INK=0xff111429, BONE=0xffebeafe, MOSS=0xff9ed3a1, ORE=0xffeda3df,
            HONEY=0xffffbf7d, STEEL=0xffacbde0, BLUE=0xff94d6ea, LILAC=0xffb9a1de;
    private final Canvas c;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape=new Path();

    static void draw(Canvas canvas, String name) {
        new CreatureInk(canvas).bug(name);
    }

    private CreatureInk(Canvas canvas) {
        c=canvas;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    private Paint ink(int color, float stroke) {
        p.setStyle(stroke==0 ? Paint.Style.FILL : Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(stroke);
        return p;
    }

    private void oval(float x,float y,float w,float h,int color) {
        c.drawOval(x-w,y-h,x+w,y+h,ink(color,0));
        c.drawOval(x-w,y-h,x+w,y+h,ink(INK,1.5f));
    }

    private void spike(float x, float y, float u, float v, float size, int color) {
        shape.rewind();
        shape.moveTo(x-size,y);
        shape.lineTo(u,v);
        shape.lineTo(x+size,y);
        shape.close();
        c.drawPath(shape,ink(color,0));
        c.drawPath(shape,ink(INK,1.3f));
    }

    private void bug(String name) {
        c.translate(32,32);
        int hue=switch(name) {
            case "Mosscreep","Moss Charger","Fool Eater","Squit","Mossfly","Spiny Husk" -> MOSS;
            case "Crystal Crawler","Crystal Hunter","Shardmite","Glimback","Husk Miner" -> ORE;
            case "Ooma","Uoma","Fungoon","Shrumal Warrior","Soul Twister" -> LILAC;
            case "Primal Aspid","Aspid Hunter","Belfly","Boofly","Mawlurk","Lesser Mawlek" -> HONEY;
            case "Flukemon","Flukefey","Hwurmp","Lifeseed","Pilflip" -> BLUE;
            case "Deephunter","Deepling","Dirtcarver","Stalking Devout","Shadow Creeper" -> BONE;
            default -> STEEL;
        };
        boolean wing=switch(name) {
            case "Squit","Mossfly","Vengefly","Gruzzer","Aspid Hunter","Mantis Youth","Mantis Petra",
                    "Winged Sentry","Lance Sentry","Primal Aspid","Boofly","Belfly","Crystal Hunter","Flukefey" -> true;
            default -> false;
        };
        for(int i=0;i<2;i++) {
            c.scale(-1,1);
            if (wing) {
                c.save();
                c.rotate(39);
                oval(4,-18,6,12,0xffbbdbeb);
                oval(13,-13,4,11,0xff92a6d0);
                c.restore();
            } else {
                for(int leg=0;leg<3;leg++) {
                    int x=7+leg*5, y=21-leg*4;
                    c.drawLine(x-3,7,x+3,y,ink(STEEL,2));
                    c.drawLine(x+3,y,x+6,y-2,ink(STEEL,1));
                }
            }
            spike(7,-3,14,-21,5,hue);
        }
        oval(0,4,wing?13:18,15,0xff343858);
        oval(0,10,10,8,hue);
        switch (name) {
            case "Mosscreep","Moss Charger","Mossfly","Fool Eater","Spiny Husk" -> {
                for(int i=-2;i<=2;i++) oval(8*i,Math.abs(i)*4-11,9,10,MOSS);
                if (name.equals("Moss Charger")) spike(0,-11,3,-27,6,BONE);
                if (name.equals("Fool Eater")) {
                    spike(-9,3,-17,-26,10,MOSS);
                    spike(9,3,17,-26,10,MOSS);
                }
            }
            case "Crystal Crawler","Crystal Hunter","Glimback","Shardmite" -> {
                for(int i=-1;i<=1;i++) {
                    spike(i*10,-3,i*17,-26+Math.abs(i)*8,8,ORE);
                    c.drawLine(i*10,-5,i*15,-17+Math.abs(i)*5,ink(BONE,1.5f));
                }
            }
            case "Fungoon","Shrumal Warrior","Uoma","Ooma","Hwurmp" -> {
                oval(0,-6,20,17,hue);
                oval(-6,-14,5,3,BONE);
                oval(5,-17,3,2,BONE);
            }
            case "Husk Miner","Husk Guard","Husk Sentry","Husk Dandy","Lance Sentry","Winged Sentry",
                    "Husk Hornhead","Entombed Husk","Leaping Husk","Soul Twister" -> {
                oval(0,-7,16,12,hue);
                oval(0,-8,19,3,BONE);
                if (name.equals("Husk Miner")) oval(0,-12,6,6,HONEY);
                if (name.equals("Husk Guard")) oval(-14,9,8,15,STEEL);
                if (name.equals("Husk Hornhead")) spike(1,-13,7,-27,6,BONE);
            }
            case "Tiktik","Crawlid","Great Hopper","Dirtcarver","Shadow Creeper","Loodle" -> {
                for (int i=-2;i<=2;i++) spike(i*7,-4,i*10,-22+Math.abs(i)*4,5,hue);
            }
            case "Lifeseed" -> oval(0,-10,12,14,BLUE);
            default -> oval(0,-6,12,9,hue);
        }
        oval(0,2,12,9,INK);
        for (int i=0;i<2;i++) {
            c.scale(-1,1);
            oval(5,1,3.8f,4.6f,BONE);
        }
    }
}
