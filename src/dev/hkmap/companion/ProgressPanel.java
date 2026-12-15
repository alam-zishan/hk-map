package dev.hkmap.companion;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A visual index above the full, expandable Progress notes. */
final class ProgressPanel extends View {
    private static final int ICE=0xff9bd8ec, GOLD=0xffffd996, SILVER=0xffc4cce0,
            PEARL=0xfff5f5fe, MINT=0xff9edebe, PLUM=0xffd1b2fe, RIM=0xff384158;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Map<String,JournalEntry> stats = new HashMap<>();

    ProgressPanel(Context context, List<JournalEntry> entries) {
        super(context);
        for (var e : entries) stats.put(e.name(),e);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setTypeface(Typeface.SERIF);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private Paint ink(int color, float thickness) {
        pen.setStyle(thickness == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        pen.setColor(color);
        pen.setStrokeWidth(thickness);
        return pen;
    }

    private String value(String key) {
        JournalEntry entry = stats.get(key);
        return entry == null || entry.state() == JournalEntry.State.UNKNOWN ? "?" : entry.value();
    }

    private float fraction(String key) {
        String raw = value(key);
        if (raw.equals("?")) return 0;
        String[] parts = raw.replace("%"," / 100").split(" / ");
        if (parts.length != 2) return 0;
        float max = Float.parseFloat(parts[1]);
        return max > 0 ? Math.min(1,Float.parseFloat(parts[0])/max) : 0;
    }

    private void text(Canvas c, String label, float x, float y, float size, float width, int color) {
        ink(color,0);
        pen.setTextSize(size);
        float span = pen.measureText(label);
        if (span > width) pen.setTextSize(size*width/span);
        c.drawText(label,x,y-(pen.ascent()+pen.descent())*.5f,pen);
    }

    private void ring(Canvas c, String key, String title, float x, int color) {
        c.drawCircle(x,48,36,ink(0x441b2438,0));
        c.drawCircle(x,48,35,ink(RIM,3));
        float sweep = fraction(key)*360;
        if (sweep>0) c.drawArc(x-35,13,x+35,83,-90,sweep,false,ink(color,3.1f));
        for (int i=0;i<12;i++) {
            double angle=i*Math.PI/6;
            c.drawCircle(x+(float)Math.sin(angle)*40,48+(float)Math.cos(angle)*40,
                    i%3==0?1.45f:.7f,ink(i%3==0?color:RIM,0));
        }
        text(c,value(key),x,48,19,56,PEARL);
        text(c,title,x,103,14,98,color);
    }

    private void seal(Canvas c, String name, int eyes, float x) {
        boolean broken = stats.get(name).state() == JournalEntry.State.YES;
        boolean missing = stats.get(name).state() == JournalEntry.State.UNKNOWN;
        c.save();
        c.translate(x,202);
        Path mask=new Path();
        mask.moveTo(0,-19);
        mask.cubicTo(20,-19,19,7,0,20);
        mask.cubicTo(-19,7,-20,-19,0,-19);
        c.drawPath(mask,ink(broken ? GOLD : 0xff343b54,0));
        c.drawPath(mask,ink(broken ? PEARL : SILVER,1));
        for(int i=0;i<eyes;i++) {
            float u=eyes==1?0:(i%2==0?-5:5);
            float v=eyes==6?-9+8*(i/2):eyes==4?-6+10*(i/2):0;
            float r=eyes==1?5:2.6f;
            c.drawOval(u-r,v-r*1.28f,u+r,v+r*1.28f,ink(0xff121426,0));
        }
        c.restore();
        text(c,name,x,233,14,98,PEARL);
        text(c,missing?"Unknown":broken?"Broken":"Sealed",x,250,11,92,broken?GOLD:SILVER);
    }

    private void bar(Canvas c, float x, float width, String key, int color) {
        text(c,key,x+width*.21f,300,13,width*.42f,SILVER);
        text(c,value(key),x+width*.77f,300,14,width*.46f,PEARL);
        c.drawRoundRect(x,315,x+width,320,3,3,ink(RIM,0));
        float size = width*fraction(key);
        if (size>0) c.drawRoundRect(x,315,x+size,320,3,3,ink(color,0));
    }

    @Override protected void onDraw(Canvas c) {
        float scale=Math.min(getWidth()/340f,getHeight()/332f);
        float width=Math.min(510,getWidth()/scale);
        c.translate(getWidth()/2f,0);
        c.scale(scale,scale);
        float side=width/3;
        ring(c,"Completion","Journey",-side,GOLD);
        ring(c,"Grubs rescued","Grubs",0,MINT);
        ring(c,"Charms","Charms",side,PLUM);
        text(c,value("Play time"),-side,124,12,side-7,SILVER);
        text(c,value("Rewards waiting")+" rewards waiting",0,124,12,side-7,SILVER);
        text(c,value("Notches")+" notches",side,124,12,side-7,SILVER);
        c.drawLine(-width*.47f,145,width*.47f,145,ink(RIM,.8f));
        text(c,"Dreamer seals    "+value("Seals broken"),0,163,15,240,GOLD);
        seal(c,"Lurien",1,-side);
        seal(c,"Monomon",4,0);
        seal(c,"Herrah",6,side);
        text(c,"Hunter’s Journal",0,277,15,170,GOLD);
        bar(c,-width*.47f,width*.44f,"Creatures",ICE);
        bar(c,width*.03f,width*.44f,"Notes",PLUM);
    }
}
