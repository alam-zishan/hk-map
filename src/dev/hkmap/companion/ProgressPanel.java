package dev.hkmap.companion;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A visual index above the full, expandable Progress notes. */
final class ProgressPanel extends View {
    private static final int ICE=0xff9bd8ec, GOLD=0xffffd996, SILVER=0xffc4cce0,
            PEARL=0xfff5f5fe, MINT=0xff9edebe, PLUM=0xffd1b2fe, RIM=0xff384158, INK=0xff101324;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final LinearGradient goldMask = new LinearGradient(-14, -20, 14, 22,
            new int[]{0xfffff5d4, 0xfff8d287, 0xffc99249}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
    private final LinearGradient sealedMask = new LinearGradient(-14, -20, 14, 22,
            new int[]{0xff535d7a, 0xff363e58, 0xff21273b}, new float[]{0, .55f, 1}, Shader.TileMode.CLAMP);
    private final RadialGradient sealGlow = new RadialGradient(0, 0, 27,
            new int[]{0x55ffd996, 0x00ffd996}, null, Shader.TileMode.CLAMP);
    private final Map<String,JournalEntry> stats = new HashMap<>();

    ProgressPanel(Context context, List<JournalEntry> entries) {
        super(context);
        for (var e : entries) stats.put(e.name(),e);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setTypeface(Typeface.SERIF);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private Paint ink(int color, float thickness) {
        pen.setShader(null);
        pen.setStyle(thickness == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        pen.setColor(color);
        pen.setStrokeWidth(thickness);
        return pen;
    }

    private void diamond(Canvas c, float x, float y, float size, int color) {
        path.rewind();
        path.moveTo(x, y - size * 1.35f);
        path.lineTo(x + size, y);
        path.lineTo(x, y + size * 1.35f);
        path.lineTo(x - size, y);
        path.close();
        c.drawPath(path, ink(color, 0));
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
        c.drawCircle(x, 48, 36.5f, ink(0x4c1b2438, 0));
        c.drawCircle(x, 48, 31.2f, ink(0x44627092, .75f));
        c.drawCircle(x, 48, 35, ink(RIM, 3.1f));
        float frac = fraction(key);
        float sweep = frac * 360;
        if (sweep > 0) {
            c.drawArc(x - 35, 13, x + 35, 83, -90, sweep, false, ink(color, 3.2f));
            double rad = Math.toRadians(sweep - 90);
            c.drawCircle(x + (float) Math.cos(rad) * 35, 48 + (float) Math.sin(rad) * 35, 2.2f, ink(PEARL, 0));
        }
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            float px = x + (float) Math.sin(angle) * 40.5f;
            float py = 48 - (float) Math.cos(angle) * 40.5f;
            if (i % 3 == 0) diamond(c, px, py, 1.75f, color);
            else c.drawCircle(px, py, .85f, ink(0xff525d7d, 0));
        }
        text(c,value(key),x,48,19,56,PEARL);
        text(c,title,x,103,14,98,color);
    }

    private void seal(Canvas c, String name, float x) {
        JournalEntry entry = stats.get(name);
        boolean broken = entry != null && entry.state() == JournalEntry.State.YES;
        boolean missing = entry == null || entry.state() == JournalEntry.State.UNKNOWN;
        c.save();
        c.translate(x, 202);
        if (broken) {
            ink(GOLD, 0).setShader(sealGlow);
            c.drawCircle(0, 0, 27, pen);
            pen.setShader(null);
        }
        // Each Dreamer wears a distinct in-game mask silhouette.
        Path mask = new Path();
        switch (name) {
            case "Lurien" -> {
                // Lurien the Watcher: sleek domed oval brow tapering to a sharp point.
                mask.moveTo(0, -21.5f);
                mask.cubicTo(14.5f, -21, 17, -6.5f, 14, 5.5f);
                mask.cubicTo(11, 13.5f, 4.5f, 18.5f, 0, 21.5f);
                mask.cubicTo(-4.5f, 18.5f, -11, 13.5f, -14, 5.5f);
                mask.cubicTo(-17, -6.5f, -14.5f, -21, 0, -21.5f);
                mask.close();
            }
            case "Monomon" -> {
                // Monomon the Teacher: rounded jellyfish-dome head with scalloped lower edge.
                mask.moveTo(0, -20.5f);
                mask.cubicTo(17, -20.5f, 19.5f, -4, 15.5f, 10.5f);
                mask.quadTo(11.5f, 18, 6.5f, 16.5f);
                mask.quadTo(3, 21, 0, 21);
                mask.quadTo(-3, 21, -6.5f, 16.5f);
                mask.quadTo(-11.5f, 18, -15.5f, 10.5f);
                mask.cubicTo(-19.5f, -4, -17, -20.5f, 0, -20.5f);
                mask.close();
            }
            default -> {
                // Herrah the Beast: spider-queen mask with twin outward crown horns and armored cheeks.
                mask.moveTo(0, -17.5f);
                mask.quadTo(7, -18, 12.5f, -23.5f);
                mask.quadTo(18.5f, -15, 16.5f, -5);
                mask.cubicTo(18.5f, 4, 14.5f, 13, 8.5f, 16.5f);
                mask.lineTo(5.5f, 15);
                mask.quadTo(3, 20.5f, 0, 21.5f);
                mask.quadTo(-3, 20.5f, -5.5f, 15);
                mask.lineTo(-8.5f, 16.5f);
                mask.cubicTo(-14.5f, 13, -18.5f, 4, -16.5f, -5);
                mask.quadTo(-18.5f, -15, -12.5f, -23.5f);
                mask.quadTo(-7, -18, 0, -17.5f);
                mask.close();
            }
        }
        c.drawPath(mask, ink(INK, 2.8f));
        ink(broken ? GOLD : 0xff343b54, 0).setShader(broken ? goldMask : sealedMask);
        c.drawPath(mask, pen);
        pen.setShader(null);
        // Subtle brow gleam & carved contour lines.
        c.drawArc(-11.5f, -17.5f, 10, 0, 205, 70, false, ink(broken ? 0xb5ffffff : 0x55c8d4f0, 1.3f));
        c.drawPath(mask, ink(broken ? PEARL : SILVER, 1.15f));
        int ridge = broken ? 0x808e5a24 : 0x701a2034;
        switch (name) {
            case "Lurien" -> {
                // Crown brow line + iconic single large cyclops eye.
                c.drawArc(-10.5f, -15, 10.5f, -2, 205, 130, false, ink(ridge, 1f));
                c.drawLine(0, 9.5f, 0, 17, ink(ridge, 1f));
                c.drawOval(-5.6f, -7.2f, 5.6f, 7.6f, ink(INK, 0));
                c.drawOval(-5.6f, -7.2f, 5.6f, 7.6f, ink(broken ? 0x66fff3d0 : 0x448594b8, .85f));
                c.drawArc(-3.8f, -5.2f, 3.8f, 5.2f, 210, 75, false, ink(0x558492b5, 1f));
            }
            case "Monomon" -> {
                // Vertical forehead furrow + two graceful pairs of tall almond eyes.
                c.drawLine(0, -18, 0, -12.5f, ink(ridge, 1f));
                c.drawLine(0, 11.5f, 0, 17.5f, ink(ridge, 1f));
                float[][] pairs = {{-5.2f, -6.2f}, {5.2f, -6.2f}, {-4.6f, 4.8f}, {4.6f, 4.8f}};
                for (float[] pt : pairs) {
                    c.drawOval(pt[0] - 2.3f, pt[1] - 3.9f, pt[0] + 2.3f, pt[1] + 3.9f, ink(INK, 0));
                }
            }
            default -> {
                // Herrah's six tapering spider eyes & brow plates.
                c.drawArc(-10, -14, 10, -4, 205, 130, false, ink(ridge, 1f));
                float[][] eyes = {
                    {-6.4f, -8.5f, 2.5f, 3.2f}, {6.4f, -8.5f, 2.5f, 3.2f},
                    {-5.8f, -.2f, 2.6f, 3.3f}, {5.8f, -.2f, 2.6f, 3.3f},
                    {-4.4f, 8.2f, 2.2f, 2.8f}, {4.4f, 8.2f, 2.2f, 2.8f}
                };
                for (float[] e : eyes) {
                    c.drawOval(e[0] - e[2], e[1] - e[3], e[0] + e[2], e[1] + e[3], ink(INK, 0));
                }
                c.drawLine(0, 12.5f, 0, 18.5f, ink(ridge, 1f));
            }
        }
        c.restore();
        text(c,name,x,233,14,98,PEARL);
        text(c,missing?"Unknown":broken?"Broken":"Sealed",x,250,11,92,broken?GOLD:SILVER);
    }

    private void bar(Canvas c, float x, float width, String key, int color) {
        text(c,key,x+width*.21f,300,13,width*.42f,SILVER);
        text(c,value(key),x+width*.77f,300,14,width*.46f,PEARL);
        c.drawRoundRect(x,315,x+width,321,3,3,ink(RIM,0));
        float size = width*fraction(key);
        if (size>0) {
            c.drawRoundRect(x, 315, x + size, 321, 3, 3, ink(color, 0));
            if (size > 6) c.drawLine(x + 2, 316.5f, x + size - 2, 316.5f, ink(0x66ffffff, 1f));
        }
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
        c.drawLine(-width*.47f,145,-12,145,ink(RIM,.85f));
        c.drawLine(12,145,width*.47f,145,ink(RIM,.85f));
        diamond(c,0,145,2.8f,GOLD);
        text(c,"Dreamer seals    "+value("Seals broken"),0,163,15,240,GOLD);
        seal(c,"Lurien",-side);
        seal(c,"Monomon",0);
        seal(c,"Herrah",side);
        text(c,"Hunter’s Journal",0,277,15,170,GOLD);
        bar(c,-width*.47f,width*.44f,"Creatures",ICE);
        bar(c,width*.03f,width*.44f,"Notes",PLUM);
    }
}
