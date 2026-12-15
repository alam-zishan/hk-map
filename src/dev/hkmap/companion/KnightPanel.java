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

import java.util.Objects;

/** The Knight spread fits the whole panel, with or without the chapter list. */
final class KnightPanel extends View {
    private static final int WHITE = 0xfff4f4fc, GOLD = 0xffefd49d, SILVER = 0xffbbc3d9,
            FROST = 0xff9cdeff, DARK = 0xff080b18, RIM = 0xff646d88;
    private static final Typeface ROMAN = Typeface.create("serif", Typeface.NORMAL);
    private static final float HEIGHT = 352;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path face = faceShape();
    private final Path shape = new Path();
    private final RadialGradient aura = new RadialGradient(0, 0, 112,
            new int[]{0x96577194,0x553e557b,0x002e435e}, null, Shader.TileMode.CLAMP);
    private final LinearGradient porcelain = new LinearGradient(-2,-5,4,10,
            new int[]{0xfffdfdff,0xfff4f6ff,0xffb2bdd9}, new float[]{0,.72f,1}, Shader.TileMode.CLAMP);
    private final LinearGradient metal = new LinearGradient(0,-13,0,13,
            new int[]{0xff667390,0xffe3e9fb,0xffffffff,0xff909ebc,0xff52617e},
            new float[]{0,.22f,.47f,.55f,1}, Shader.TileMode.CLAMP);
    private KnightJournal.Status status;
    private boolean paused;

    KnightPanel(Context context) {
        super(context);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTypeface(ROMAN);
    }

    void clear() {
        status = null;
        setContentDescription(null);
    }

    void update(KnightJournal.Status next, boolean stopped) {
        if (Objects.equals(next, status) && paused == stopped) return;
        status = next;
        paused = stopped;
        KnightJournal.Vitals v = status.vitals();
        setContentDescription(source() + ". Health " + pair(v.health(),v.maximum()) + ". Base masks "
                + count(v.base()) + ". Lifeblood " + count(v.blue()) + ". Soul " + pair(v.soul(),v.capacity())
                + ". Reserve " + pair(v.reserve(),v.storage()) + ". " + status.nail()
                + ". Base damage " + count(status.damage()) + ". Geo " + count(status.geo())
                + ". Spells " + String.join(", ", status.spells()));
        invalidate();
    }

    private String source() { return paused ? "Paused" : status.live() ? "Live" : "Last save"; }
    private String count(int n) { return n < 0 ? "?" : Integer.toString(n); }
    private String pair(int current, int max) { return count(current) + " / " + count(max); }

    private Paint fill(int color) {
        pen.setShader(null);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(color);
        return pen;
    }

    private Paint stroke(int color, float width) {
        fill(color);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(width);
        return pen;
    }

    private void label(Canvas c, String text, float x, float y, float size, int color, float maxWidth) {
        fill(color);
        pen.setTextSize(size);
        float width = pen.measureText(text);
        if (width > maxWidth) pen.setTextSize(size * maxWidth / width);
        c.drawText(text, x, y - (pen.ascent() + pen.descent()) / 2, pen);
    }

    @Override protected void onDraw(Canvas c) {
        if (status == null || getHeight() == 0 || getWidth() == 0) return;
        float scale = Math.min(getHeight() / HEIGHT, getWidth() / 350f);
        float width = Math.min(528, getWidth() / scale);
        float side = width * .356f;
        c.save();
        c.translate(getWidth()*.5f, (getHeight() - HEIGHT*scale)*.5f);
        c.scale(scale, scale);
        KnightJournal.Vitals v = status.vitals();
        portrait(c, Math.min(.91f, width / 450));
        label(c, "Health", -side, 26, 17, WHITE, 96);
        label(c, "Soul", side, 26, 17, WHITE, 96);
        masks(c, -side, v);
        reservoir(c, side, 77, v);
        label(c, pair(v.health(), v.maximum()), -side, 133, 21, WHITE, 104);
        label(c, pair(v.soul(), v.capacity()), side, 133, 21, WHITE, 104);
        if (v.blue() > 0) label(c, "+" + v.blue() + " Lifeblood", -side, 155, 13, FROST, 99);
        if (v.storage() > 0) label(c, "Reserve  " + pair(v.reserve(), v.storage()), side, 155, 12, SILVER, 103);
        int color = paused ? GOLD : status.live() ? 0xff95decf : SILVER;
        label(c, source(), 0, 173, 11, color, 83);
        float half = pen.measureText(source())/2 + 9;
        diamond(c, half,173,2,color);
        diamond(c,-half,173,2,color);
        divider(c, width, 189);
        if (status.tier() >= 0) nail(c, -width*.307f, 223, width*.329f);
        else label(c, "?", -width*.31f,220,28,SILVER,80);
        float middle = width*.049f;
        label(c, status.nail(), middle, 211, 18, GOLD, width*.385f);
        label(c, count(status.damage())+" base damage", middle, 234, 13, SILVER, width*.36f);
        c.drawLine(width*.27f,204,width*.27f,239,stroke(0x736b7995,.7f));
        geo(c, width*.38f, 210);
        label(c, count(status.geo()) + (status.liveGeo() ? " Geo" : " saved Geo"), width*.38f, 235, 15,
                WHITE, width*.216f);
        divider(c,width,254);
        for (int i=0;i<3;i++) {
            float x = (i-1)*width*.325f;
            String spell = status.spells().get(i);
            boolean known = !spell.isEmpty() && !spell.equals("?");
            c.drawCircle(x,291,24,fill(0x77303a54));
            c.drawCircle(x,291,24,stroke(known ? 0xff7783a2 : 0xff3b4359,.9f));
            if (known) {
                c.save();
                c.translate(x-23,268);
                c.scale(46/64f,46/64f);
                new ItemInk(c).draw(spell);
                c.restore();
            } else {
                label(c, spell.isEmpty() ? "–" : "?", x,291,21,SILVER,30);
            }
            label(c, known ? spell : spell.equals("?") ? "Unknown" : "Unlearned",
                    x,330,14,known ? WHITE : SILVER,width*.30f);
            // A small direction mark beside each spell.
            c.save();
            c.translate(x+24,306);
            c.rotate(i==1 ? -90 : i==2 ? 90 : 0);
            c.drawCircle(0,0,8,fill(DARK));
            c.drawLine(-4,0,4,0,stroke(GOLD,1.3f));
            c.drawLine(0,-3,4,0,pen);
            c.drawLine(0,3,4,0,pen);
            c.restore();
        }
        c.restore();
    }

    private void divider(Canvas c, float width, float y) {
        c.drawLine(-width*.46f,y,-12,y,stroke(0x806a7692,.8f));
        c.drawLine(width*.46f,y,12,y,pen);
        diamond(c,0,y,3.4f,GOLD);
        diamond(c,-9,y,1.5f,RIM);
        diamond(c,9,y,1.5f,RIM);
    }

    private void geo(Canvas c, float x, float y) {
        for (int i=0;i<7;i++) {
            double a = i * Math.PI/3;
            float u = x + (i==6 ? 0 : (float)Math.sin(a)*8.3f);
            float v = y + (i==6 ? 0 : (float)Math.cos(a)*8.3f);
            c.drawCircle(u,v,5,fill(DARK));
            c.drawCircle(u,v,4,fill(0xff688597));
            c.drawCircle(u-.5f,v-1,3.2f,fill(0xffadc6cf));
            c.drawCircle(u-1.6f,v-2,1.55f,fill(WHITE));
        }
    }

    private void masks(Canvas c, float center, KnightJournal.Vitals v) {
        int slots = v.maximum();
        if (slots < 0 || slots > 12 || v.health() < 0) {
            label(c, "?", center,78,26,SILVER,96);
            return;
        }
        int total = slots + Math.min(Math.max(0,v.blue()), 15-slots);
        int rows = Math.max(1,(total+4)/5);
        int across = (total+rows-1)/rows;
        for (int i=0; i<total; i++) {
            int row = i / across;
            int columns = Math.min(across,total-row*across);
            float step = Math.min(24, 100f/across);
            float x = center + (i%across - (columns-1)*.5f)*step;
            float y = 78 + (row-(rows-1)*.5f)*25;
            c.save();
            c.translate(x,y);
            c.scale(step/24,step/24);
            boolean blue = i>=slots;
            boolean full = blue || i<v.health();
            shape.reset();
            shape.moveTo(0,-11);
            shape.cubicTo(10,-11,12,2,5,8);
            shape.quadTo(3,10,0,12);
            shape.quadTo(-3,10,-5,8);
            shape.cubicTo(-12,2,-10,-11,0,-11);
            c.drawPath(shape,stroke(DARK,2.3f));
            fill(blue ? FROST : full ? WHITE : 0xff262d43);
            if (full && !blue) pen.setShader(porcelain);
            c.drawPath(shape,pen);
            c.drawPath(shape,stroke(blue ? 0xffbdefff : full ? 0xffe9ddec : RIM,.7f));
            for(int k=0;k<2;k++) {
                c.scale(-1,1);
                c.drawOval(1.45f,.1f,6.2f,5.4f,fill(blue ? 0xff15377b : DARK));
                if (full) c.drawLine(2.5f,7,3,8.2f,stroke(blue ? WHITE : 0xff776581,.8f));
            }
            c.restore();
        }
    }

    private void reservoir(Canvas c, float x, float y, KnightJournal.Vitals v) {
        c.save();
        c.translate(x,y);
        c.drawCircle(0,0,32,fill(DARK));
        c.drawCircle(0,0,32,stroke(0xff49526c,1));
        c.drawCircle(0,0,28,stroke(0xffa2a7c0,1.3f));
        c.save();
        shape.reset();
        shape.addCircle(0,0,26,Path.Direction.CW);
        c.clipPath(shape);
        float fraction = v.capacity() > 0 ? Math.max(0,Math.min(1,v.soul()/(float)v.capacity())) : 0;
        if (fraction > 0) {
            float top = 27 - 55*fraction;
            shape.reset();
            shape.moveTo(-28,top);
            shape.cubicTo(-12,top-6,12,top+6,28,top);
            shape.lineTo(28,28);
            shape.lineTo(-28,28);
            shape.close();
            c.drawPath(shape,fill(0xffe8ecff));
            c.drawPath(shape,stroke(WHITE,2));
        }
        for (int i=0; i<2; i++) {
            c.scale(-1,1);
            c.drawOval(4,1,19,16,fill(fraction>0 ? 0xff191a34 : 0xff262c44));
            c.drawArc(-24,-23,24,26,202,38,false,stroke(0xb2d6def9,2));
        }
        c.restore();
        for (int i=0;i<2;i++) {
            c.scale(-1,1);
            shape.reset();
            shape.moveTo(-2,-31);
            shape.cubicTo(12,-38,30,-26,31,-5);
            shape.quadTo(26,-18,14,-18);
            shape.lineTo(20,-21);
            shape.quadTo(15,-27,-2,-31);
            c.drawPath(shape,fill(0xffd7dbe9));
            c.drawPath(shape,stroke(WHITE,.6f));
            c.drawArc(-30,-32,30,30,30,42,false,stroke(RIM,2));
        }
        int count = Math.min(3, Math.max(0,v.storage()/33));
        for (int i=0;i<count;i++) {
            float u = (i-(count-1)*.5f)*14;
            c.drawCircle(u,34,5.9f,fill(DARK));
            c.drawCircle(u,34,5.3f,stroke(RIM,.9f));
            float part = Math.min(1,(v.reserve()-i*33)/33f);
            if (part>0) c.drawCircle(u,34,4.5f*(float)Math.sqrt(part),fill(WHITE));
        }
        c.restore();
    }

    private void diamond(Canvas c, float x, float y, float size, int color) {
        shape.reset();
        shape.moveTo(x,y-size*1.36f);
        shape.lineTo(x+size,y);
        shape.lineTo(x,y+size*1.36f);
        shape.lineTo(x-size,y);
        shape.close();
        c.drawPath(shape,fill(color));
    }

    private void portrait(Canvas c, float scale) {
        c.save();
        c.translate(0,85);
        c.scale(scale,scale);
        fill(WHITE).setShader(aura);
        c.drawCircle(0,0,112,pen);
        c.drawCircle(0,0,77,stroke(0x75778cae,1));
        c.drawCircle(0,0,81,stroke(0x486b7e9f,.8f));
        c.save();
        for (int i=0; i<32; i++) {
            if (i%4 == 0) diamond(c,0,-81, i%8==0 ? 3.5f : 2, i%8==0 ? GOLD : RIM);
            else c.drawCircle(0,-81,1,fill(0xb0c0c8eb));
            c.rotate(11.25f);
        }
        c.restore();
        // The collar and layered folds fall away from the map marker's mask.
        for (int i=0;i<2;i++) {
            c.scale(-1,1);
            shape.reset();
            shape.moveTo(0,16);
            shape.quadTo(33,15,44,48);
            shape.lineTo(60,66);
            shape.quadTo(28,58,19,48);
            shape.lineTo(32,76);
            shape.quadTo(11,68,0,56);
            shape.close();
            c.drawPath(shape,fill(0xff323657));
            c.drawPath(shape,stroke(DARK,2));
            shape.reset();
            shape.moveTo(5,26);
            shape.cubicTo(41,30,25,41,52,60);
            shape.quadTo(19,54,5,26);
            c.drawPath(shape,fill(0xff656e9d));
            shape.reset();
            shape.moveTo(2,33);
            shape.quadTo(30,29,39,19);
            shape.quadTo(32,42,0,47);
            c.drawPath(shape,fill(0xff48527a));
            c.drawPath(shape,stroke(0xff929fc6,1.2f));
        }
        c.drawCircle(0,45,6.5f,fill(DARK));
        diamond(c,0,45,5,GOLD);
        c.save();
        c.translate(0,-18);
        c.scale(5.7f,6.05f);
        c.drawPath(face,stroke(0xff060a16,1f));
        fill(WHITE).setShader(porcelain);
        c.drawPath(face,pen);
        c.drawPath(face,stroke(0xfff9fbff,.2f));
        for (int i=0;i<2;i++) {
            c.scale(-1,1);
            c.drawOval(1.3f,1,4.4f,5.35f,fill(0xff080a14));
            c.drawArc(1.5f,1.2f,4.25f,5.1f,15,65,false,stroke(0xff303347,.17f));
        }
        c.restore();
        c.restore();
    }

    private void nail(Canvas c, float x, float y, float width) {
        int tier = status.tier();
        c.save();
        c.translate(x,y);
        c.scale(width/170,width/170);
        c.rotate(-16);
        c.drawRoundRect(-82,-4,-33,4,2,2,fill(0xff59647d));
        c.drawRoundRect(-82,-4,-33,4,2,2,stroke(SILVER,1));
        for (int i=-77;i<-41;i+=6) c.drawLine(i,4,i+4,-4,stroke(DARK,2));
        c.drawRoundRect(-83,-5,-79,5,2,2,fill(SILVER));
        shape.reset();
        shape.moveTo(-42,-12);
        shape.quadTo(7,-13,82,0);
        shape.quadTo(7,13,-42,12);
        shape.quadTo(-35,0,-42,-12);
        shape.close();
        fill(WHITE).setShader(metal);
        c.drawPath(shape,pen);
        c.drawPath(shape,stroke(tier == 4 ? WHITE : SILVER,1.3f));
        if (tier == 0) {
            for (int n : new int[]{-19,9,32}) {
                shape.reset();
                shape.moveTo(n,-9);
                shape.lineTo(n+4,-3);
                shape.lineTo(n-2,1);
                shape.lineTo(n+4,6);
                c.drawPath(shape,stroke(DARK,1.4f));
            }
        } else if (tier == 1) {
            c.drawLine(-37,0,76,0,stroke(0xff555f79,1.3f));
        } else if (tier == 2) {
            for(int i : new int[]{-1,1}) {
                shape.reset();
                shape.moveTo(-38,0);
                shape.quadTo(-19,i*9,71,0);
                c.drawPath(shape,stroke(0xff343b56,2.3f));
                c.drawLine(-29,i*7,24,i*4,stroke(WHITE,1));
                c.drawLine(-42,i*11,-36,i*5,stroke(0xff818fa8,1.8f));
            }
        } else {
            c.clipPath(shape);
            for (int n=-48; n<64; n+=22) {
                shape.reset();
                shape.moveTo(n,-13);
                shape.quadTo(n+22,-5,n+7,13);
                c.drawPath(shape,stroke(0xff3e4863,3.5f));
                if (tier == 4) c.drawPath(shape,stroke(WHITE,1.6f));
            }
        }
        c.restore();
    }

    static Path faceShape() {
        Path head = new Path();
        head.moveTo(-7, 0);
        head.cubicTo(-11, -4, -7, -9, -3, -9);
        head.cubicTo(-6, -7, -7, -2, -4, -2);
        head.quadTo(0, -1, 4, -2);
        head.cubicTo(7, -2, 6, -7, 3, -9);
        head.cubicTo(7, -9, 11, -4, 7, 0);
        head.cubicTo(6, 2, 7, 6, 5, 7.5f);
        head.quadTo(0, 10, -5, 7.5f);
        head.cubicTo(-7, 6, -6, 2, -7, 0);
        head.close();
        return head;
    }
}
