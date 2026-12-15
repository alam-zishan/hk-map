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
                + ". Base damage " + count(status.damage()));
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
        portrait(c, Math.min(1.17f, width / 378));
        label(c, "Health", -side, 31, 20, WHITE, 96);
        label(c, "Soul", side, 31, 20, WHITE, 96);
        masks(c, -side, v);
        reservoir(c, side, 83, v);
        label(c, pair(v.health(), v.maximum()), -side, 138, 25, WHITE, 110);
        label(c, pair(v.soul(), v.capacity()), side, 138, 25, WHITE, 110);
        label(c, count(v.base()) + " base masks", -side, 164, 13.5f, SILVER, 103);
        label(c, "Soul reserve", side, 183, 14, SILVER, 100);
        label(c, pair(v.reserve(), v.storage()), side, 207, 18, FROST, 98);
        label(c, "Lifeblood", -side, 195, 14, SILVER, 96);
        drop(c, -side - 11, 218);
        label(c, count(v.blue()), -side + 9, 218, 18, FROST, 46);
        float left = side-33;
        c.drawRoundRect(left,222,side+33,226,2,2,fill(0xff384358));
        if (v.storage() > 0 && v.reserve() > 0) {
            float pct = Math.min(1, v.reserve() / (float)v.storage());
            c.drawRoundRect(left,222,left+66*pct,226,2,2,fill(FROST));
        }
        int color = paused ? GOLD : status.live() ? 0xff95decf : SILVER;
        label(c, source(), 0, 229, 13, color, 83);
        float half = pen.measureText(source())/2 + 10;
        diamond(c, half,229,2.5f,color);
        diamond(c,-half,229,2.5f,color);
        c.drawLine(-width*.45f,254,-12,254,stroke(0x806a7692,.8f));
        c.drawLine(width*.45f,254,12,254,pen);
        diamond(c,0,254,4,GOLD);
        diamond(c,-10,254,1.6f,RIM);
        diamond(c,10,254,1.6f,RIM);
        if (status.tier() >= 0) nail(c, -width*.239f, 301, width*.43f);
        else label(c, "?", -width*.24f,302,28, SILVER,80);
        label(c, status.nail(), width*.222f, 286, 20, GOLD, width*.5f);
        label(c, count(status.damage())+" base damage", width*.222f, 316, 16, WHITE, width*.5f);
        c.restore();
    }

    private void masks(Canvas c, float center, KnightJournal.Vitals v) {
        int slots = v.maximum();
        if (slots <= 0 || slots > 12 || v.health() < 0) {
            label(c, slots == 0 ? "0" : "?", center,83,26,SILVER,96);
            return;
        }
        int across = slots <= 5 ? slots : (slots+1)/2;
        float step = Math.min(24, 101f / across);
        for (int i=0; i<slots; i++) {
            int row = i / across;
            int columns = row == 0 ? across : slots - across;
            float x = center + (i%across - (columns-1)*.5f)*step;
            float y = slots <= 5 ? 83 : row == 0 ? 69 : 97;
            c.save();
            c.translate(x,y);
            c.scale(Math.min(1,step/22),1);
            shape.reset();
            shape.moveTo(0,-10);
            shape.cubicTo(12,-10,11,6,0,11);
            shape.cubicTo(-11,6,-12,-10,0,-10);
            c.drawPath(shape,fill(i < v.health() ? WHITE : 0xff22283b));
            c.drawPath(shape,stroke(i < v.health() ? 0xffc2d1e8 : RIM,1));
            for (int side : new int[]{-1,1}) {
                float mid = side*3.4f;
                c.drawOval(mid-1.7f,-1.5f,mid+1.7f,3.5f,fill(DARK));
            }
            c.restore();
        }
    }

    private void drop(Canvas c, float x, float y) {
        shape.reset();
        shape.moveTo(x, y-8);
        shape.cubicTo(x+2,y-4,x+10,y+4,x,y+7);
        shape.cubicTo(x-10,y+4,x-2,y-4,x,y-8);
        c.drawPath(shape,fill(FROST));
        c.drawCircle(x-2,y+2,1.4f,fill(WHITE));
    }

    private void reservoir(Canvas c, float x, float y, KnightJournal.Vitals v) {
        c.save();
        c.translate(x,y);
        c.drawCircle(0,0,31,stroke(RIM,.9f));
        c.drawCircle(0,0,27,fill(DARK));
        c.drawCircle(0,0,27,stroke(0xffdae2f6,1.7f));
        diamond(c,0,-31,3,GOLD);
        diamond(c,0,31,3,GOLD);
        shape.reset();
        shape.addCircle(0,0,25,Path.Direction.CW);
        c.clipPath(shape);
        if (v.capacity() > 0 && v.soul() > 0) {
            float top = 25 - 50*Math.min(1,v.soul()/(float)v.capacity());
            shape.reset();
            shape.moveTo(-27,top);
            shape.cubicTo(-10,top-7,10,top+7,27,top);
            shape.lineTo(27,28);
            shape.lineTo(-27,28);
            shape.close();
            c.drawPath(shape,fill(0xffddebff));
            c.drawPath(shape,stroke(WHITE,2));
        }
        c.drawArc(-21,-21,21,21,223,41,false,stroke(0xb2e3eeff,2.5f));
        for (int s : new int[]{-1,1}) {
            c.drawOval(s*8-3,-3,s*8+3,7,fill(0xff292f47));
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
        c.translate(0,113);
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
        c.rotate(-13);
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
                shape.quadTo(-29,i*8,65,0);
                c.drawPath(shape,stroke(DARK,2));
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
