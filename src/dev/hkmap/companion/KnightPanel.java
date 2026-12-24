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
            new int[]{0xa85f7ba3, 0x5c3e557b, 0x002e435e}, null, Shader.TileMode.CLAMP);
    private final RadialGradient soulGlow = new RadialGradient(0, 6, 30,
            new int[]{0xd8ffffff, 0x90cde6ff, 0x007da4d4}, null, Shader.TileMode.CLAMP);
    private final RadialGradient lifeGlow = new RadialGradient(0, 0, 14,
            new int[]{0x7068d8ff, 0x002888d8}, null, Shader.TileMode.CLAMP);
    private final LinearGradient porcelain = new LinearGradient(-3, -7, 5, 11,
            new int[]{0xffffffff, 0xfff5f7ff, 0xffd7def0, 0xffa7b4d3},
            new float[]{0, .48f, .82f, 1}, Shader.TileMode.CLAMP);
    private final LinearGradient lifeblood = new LinearGradient(-4, -10, 5, 12,
            new int[]{0xffdbf8ff, 0xff7ae0ff, 0xff3296e2, 0xff1b5aa8},
            new float[]{0, .38f, .76f, 1}, Shader.TileMode.CLAMP);
    private final LinearGradient oldMetal = new LinearGradient(0, -13, 0, 13,
            new int[]{0xff4c566c, 0xffaab4c9, 0xffd0d7e6, 0xff6e7a94, 0xff3d465c},
            new float[]{0, .24f, .46f, .56f, 1}, Shader.TileMode.CLAMP);
    private final LinearGradient metal = new LinearGradient(0, -13, 0, 13,
            new int[]{0xff667390, 0xffe3e9fb, 0xffffffff, 0xff909ebc, 0xff52617e},
            new float[]{0, .22f, .47f, .55f, 1}, Shader.TileMode.CLAMP);
    private final LinearGradient pureMetal = new LinearGradient(0, -13, 0, 13,
            new int[]{0xff98b0d4, 0xfff2f8ff, 0xffffffff, 0xffd0def5, 0xff798eb5},
            new float[]{0, .22f, .48f, .58f, 1}, Shader.TileMode.CLAMP);
    private final LinearGradient spellLightGlow = new LinearGradient(0, 267, 0, 315,
            new int[]{0x42bce8ff, 0x182e4668}, null, Shader.TileMode.CLAMP);
    private final LinearGradient spellDarkGlow = new LinearGradient(0, 267, 0, 315,
            new int[]{0x489a78c8, 0x22201b38}, null, Shader.TileMode.CLAMP);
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
            boolean darkSpell = spell.equals("Shade Soul") || spell.equals("Abyss Shriek") || spell.equals("Descending Dark");
            c.drawCircle(x, 291, 25, fill(0x90182034));
            if (known) {
                fill(WHITE).setShader(darkSpell ? spellDarkGlow : spellLightGlow);
                c.drawCircle(x, 291, 24, pen);
                pen.setShader(null);
            } else {
                c.drawCircle(x, 291, 24, fill(0x66273049));
            }
            c.drawCircle(x, 291, 24.5f, stroke(known ? (darkSpell ? 0xff9b84be : 0xff8da6c8) : 0xff3b4359, 1.1f));
            c.drawCircle(x, 291, 21.8f, stroke(known ? 0x55d8e4ff : 0x223b4359, .65f));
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
            c.drawCircle(0,0,8.5f,fill(DARK));
            c.drawCircle(0,0,8.2f,stroke(known ? 0xff958262 : 0xff464f68,.8f));
            c.drawLine(-4,0,4,0,stroke(GOLD,1.35f));
            c.drawLine(.5f,-3,4,0,pen);
            c.drawLine(.5f,3,4,0,pen);
            c.restore();
        }
        c.restore();
    }

    private void divider(Canvas c, float width, float y) {
        c.drawLine(-width*.46f,y,-14,y,stroke(0x806a7692,.8f));
        c.drawLine(width*.46f,y,14,y,pen);
        diamond(c,0,y,3.6f,GOLD);
        diamond(c,0,y,1.7f,WHITE);
        diamond(c,-10,y,1.6f,RIM);
        diamond(c,10,y,1.6f,RIM);
    }

    private void geo(Canvas c, float x, float y) {
        // Cluster of three fossilized Hallownest Geo shell coins.
        geoShell(c, x - 8.5f, y + 2.5f, .72f, -18);
        geoShell(c, x + 8.5f, y + 2.2f, .72f, 20);
        geoShell(c, x, y - 1.2f, .98f, -6);
    }

    private void geoShell(Canvas c, float x, float y, float s, float tilt) {
        c.save();
        c.translate(x, y);
        c.scale(s, s);
        c.rotate(tilt);
        // Sculpted fossilized bug-shell silhouette.
        shape.reset();
        shape.moveTo(0, -10.5f);
        shape.cubicTo(7.5f, -10.5f, 11.2f, -4.5f, 10.2f, 2.5f);
        shape.cubicTo(9.2f, 8.2f, 4.5f, 11, 0, 10.6f);
        shape.cubicTo(-4.8f, 11, -9.4f, 8, -10.2f, 2.2f);
        shape.cubicTo(-11, -4.5f, -7.2f, -10.5f, 0, -10.5f);
        shape.close();
        c.drawPath(shape, stroke(DARK, 2.2f));
        c.drawPath(shape, fill(0xff637b8e));
        // Inner domed fossil highlight.
        c.drawOval(-8.2f, -8.8f, 7.6f, 7.4f, fill(0xff9bb6c5));
        c.drawOval(-6.8f, -7.8f, 4.5f, 3.8f, fill(0xffd0e3ec));
        // Fossil shell spiral ridges & notches.
        c.drawArc(-6.4f, -6.2f, 6.4f, 6.6f, 20, 265, false, stroke(0xff354657, 1.35f));
        c.drawArc(-3.4f, -3.2f, 3.6f, 3.8f, 55, 220, false, stroke(0xff354657, 1.15f));
        c.drawLine(-2, -9.4f, -1, -6.2f, stroke(0xff3d5062, 1f));
        c.drawLine(3.2f, -8.8f, 2.2f, -5.6f, stroke(0xff3d5062, 1f));
        c.drawLine(7.6f, -4.4f, 5.1f, -2.5f, stroke(0xff3d5062, 1f));
        c.drawLine(7.8f, 2.4f, 4.8f, 1.8f, stroke(0xff3d5062, 1f));
        c.drawLine(-7.5f, -3.2f, -4.8f, -2, stroke(0xff3d5062, 1f));
        // Crisp rim sheen & glint.
        c.drawPath(shape, stroke(0xffd9ecf4, .85f));
        c.drawCircle(-3.4f, -4.8f, 1.6f, fill(WHITE));
        c.restore();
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
            if (blue) {
                fill(FROST).setShader(lifeGlow);
                c.drawCircle(0, 0, 14, pen);
                pen.setShader(null);
            }
            // Iconic Hollow Knight HUD mask silhouette with subtle crown notch and cheek ridges.
            shape.reset();
            shape.moveTo(0, -10.2f);
            shape.cubicTo(3.2f, -12.2f, 9.8f, -9.8f, 9.6f, -1.6f);
            shape.cubicTo(9.5f, 3.2f, 7.6f, 6.4f, 4.8f, 8.5f);
            shape.quadTo(2.4f, 10.6f, 0, 12.2f);
            shape.quadTo(-2.4f, 10.6f, -4.8f, 8.5f);
            shape.cubicTo(-7.6f, 6.4f, -9.5f, 3.2f, -9.6f, -1.6f);
            shape.cubicTo(-9.8f, -9.8f, -3.2f, -12.2f, 0, -10.2f);
            shape.close();
            c.drawPath(shape, stroke(DARK, 2.4f));
            fill(blue ? FROST : full ? WHITE : 0xff1e2438);
            if (blue) pen.setShader(lifeblood);
            else if (full) pen.setShader(porcelain);
            c.drawPath(shape, pen);
            pen.setShader(null);
            if (full) {
                // Subtle brow sheen & recessed jaw shadow.
                c.drawArc(-7.4f, -9.2f, 6.4f, 2.2f, 195, 75, false,
                        stroke(blue ? 0xd8ffffff : 0xc8ffffff, 1.3f));
                c.drawArc(-7.6f, -5, 7.6f, 10.4f, 22, 65, false,
                        stroke(blue ? 0x60104a8c : 0x557b88ab, 1.1f));
            } else {
                // Depleted hollow shell hairline crack.
                shape.reset();
                shape.moveTo(-2.8f, -9.8f);
                shape.lineTo(-1.2f, -5.6f);
                shape.lineTo(-3.4f, -2.8f);
                shape.lineTo(-1.8f, .2f);
                c.drawPath(shape, stroke(0xff0d1120, 1.1f));
                c.drawPath(shape, stroke(0x506e7a98, .55f));
            }
            // Outer shell rim.
            shape.reset();
            shape.moveTo(0, -10.2f);
            shape.cubicTo(3.2f, -12.2f, 9.8f, -9.8f, 9.6f, -1.6f);
            shape.cubicTo(9.5f, 3.2f, 7.6f, 6.4f, 4.8f, 8.5f);
            shape.quadTo(2.4f, 10.6f, 0, 12.2f);
            shape.quadTo(-2.4f, 10.6f, -4.8f, 8.5f);
            shape.cubicTo(-7.6f, 6.4f, -9.5f, 3.2f, -9.6f, -1.6f);
            shape.cubicTo(-9.8f, -9.8f, -3.2f, -12.2f, 0, -10.2f);
            shape.close();
            c.drawPath(shape, stroke(blue ? 0xffd2f6ff : full ? 0xfff3f0f8 : 0xff56607b, .85f));
            // Expressive slightly-angled hollow eyes and mandible cheek ticks.
            for (int k = 0; k < 2; k++) {
                c.scale(-1, 1);
                c.save();
                c.translate(3.8f, 2.2f);
                c.rotate(10);
                c.drawOval(-2.25f, -3.1f, 2.25f, 3.1f,
                        fill(blue ? 0xff0f306e : full ? DARK : 0xff101424));
                if (blue) {
                    c.drawArc(-1.7f, -2.3f, 1.7f, 2.3f, 20, 95, false, stroke(0x9980e8ff, .65f));
                } else if (full) {
                    c.drawArc(-1.7f, -2.3f, 1.7f, 2.3f, 25, 85, false, stroke(0x555b6682, .55f));
                }
                c.restore();
                if (full) {
                    c.drawLine(1.9f, 7.1f, 3.1f, 8.7f, stroke(blue ? 0xd0e8fcff : 0xff848ea8, .85f));
                    c.drawLine(6.2f, 3.8f, 7.5f, 4.8f, stroke(blue ? 0x88b4eeff : 0x709aa4bf, .65f));
                }
            }
            if (blue) {
                // Delicate Lifeblood dewdrop crown glint.
                c.drawCircle(0, -10.5f, 1.3f, fill(WHITE));
            } else if (full) {
                c.drawLine(0, -9.6f, 0, -7.2f, stroke(0x708b97b4, .75f));
            }
            c.restore();
        }
    }

    private void reservoir(Canvas c, float x, float y, KnightJournal.Vitals v) {
        c.save();
        c.translate(x,y);
        float fraction = v.capacity() > 0 ? Math.max(0,Math.min(1,v.soul()/(float)v.capacity())) : 0;
        if (fraction > 0) {
            fill(WHITE).setShader(soulGlow);
            c.drawCircle(0, 0, 36, pen);
            pen.setShader(null);
        }
        // Dark sculpted vessel housing.
        c.drawCircle(0, 0, 32.5f, fill(DARK));
        c.drawCircle(0, 0, 32.5f, stroke(0xff525c79, 1.1f));
        c.drawCircle(0, 0, 29.2f, stroke(0xffa6aec8, 1.4f));
        c.drawCircle(0, 0, 26.8f, fill(0xff0b0f1e));
        c.save();
        shape.reset();
        shape.addCircle(0, 0, 26.4f, Path.Direction.CW);
        c.clipPath(shape);
        if (fraction > 0) {
            float top = 27 - 55 * fraction;
            // Subtle pale-cyan back wave for depth.
            shape.reset();
            shape.moveTo(-28, top + 1.5f);
            shape.cubicTo(-10, top + 6.5f, 10, top - 5.5f, 28, top + 1.5f);
            shape.lineTo(28, 28);
            shape.lineTo(-28, 28);
            shape.close();
            c.drawPath(shape, fill(0xb0b8d2f4));
            // Luminous foreground Soul wave.
            shape.reset();
            shape.moveTo(-28, top);
            shape.cubicTo(-12, top - 6, 12, top + 6, 28, top);
            shape.lineTo(28, 28);
            shape.lineTo(-28, 28);
            shape.close();
            c.drawPath(shape, fill(0xfff0f4ff));
            c.drawPath(shape, stroke(WHITE, 2.2f));
            // Rising Soul wisps/bubbles inside the liquid.
            if (fraction > .18f) {
                c.drawCircle(-14, Math.max(top + 7, 14), 2.1f, fill(0xaaffffff));
                c.drawCircle(13, Math.max(top + 11, 17), 1.6f, fill(0x90d6e8ff));
                c.drawCircle(0, Math.max(top + 5, 19), 1.9f, fill(0xbbffffff));
            }
            if (fraction > .55f) {
                c.drawCircle(-5, top + 14, 1.4f, fill(0x88ffffff));
                c.drawCircle(16, top + 9, 1.3f, fill(0x88ffffff));
            }
        }
        // Iconic hollow Vessel eyes inside the glass sphere + curved glass highlights.
        for (int i=0; i<2; i++) {
            c.scale(-1,1);
            c.save();
            c.translate(10.8f, 7.6f);
            c.rotate(-8);
            c.drawOval(-6.8f, -7.8f, 6.8f, 7.8f, fill(fraction > .05f ? 0xff14162b : 0xff222840));
            c.drawArc(-5.4f, -6.2f, 5.4f, 6.2f, 25, 85, false,
                    stroke(fraction > .05f ? 0x604c567a : 0x50465070, 1.1f));
            c.restore();
            c.drawArc(-23.5f, -23, 23.5f, 24.5f, 200, 44, false, stroke(0xa8dce6ff, 1.9f));
        }
        // Subtle spherical vignette rim inside glass.
        c.drawCircle(0, 0, 26, stroke(0x66101528, 2.8f));
        c.restore();
        // Ornate sculpted Hallownest Vessel frame: twin sweeping horns, filigree curls, lower cradle.
        for (int i=0;i<2;i++) {
            c.scale(-1,1);
            shape.reset();
            shape.moveTo(-1, -31.5f);
            shape.cubicTo(13, -38.5f, 31.5f, -26.5f, 32.5f, -4.5f);
            shape.cubicTo(30.5f, -15, 22, -19.5f, 14, -18.5f);
            shape.quadTo(19.5f, -20.5f, 21.5f, -22.5f);
            shape.cubicTo(16.5f, -27.5f, 7, -30, -1, -31.5f);
            shape.close();
            c.drawPath(shape, stroke(DARK, 1.8f));
            c.drawPath(shape, fill(0xffdde2f0));
            c.drawPath(shape, stroke(WHITE, .75f));
            // Inner engraved horn ridge.
            c.drawArc(-28.5f, -33.5f, 28.5f, 23, -82, 58, false, stroke(0x906c7692, 1.1f));
            // Lower sculpted crescent bracket embracing the glass orb.
            shape.reset();
            shape.moveTo(31.5f, 2);
            shape.cubicTo(31, 18, 21, 29.5f, 7, 32);
            shape.quadTo(19, 26, 26.5f, 14);
            shape.quadTo(29.5f, 8.5f, 31.5f, 2);
            shape.close();
            c.drawPath(shape, fill(0xff9aa4bf));
            c.drawPath(shape, stroke(0xffe0e6f6, .65f));
        }
        // Small ornate top finial diamond.
        diamond(c, 0, -32.2f, 2.6f, WHITE);
        diamond(c, 0, -32.2f, 1.4f, 0xff9aa6c4);
        // Reserve Soul vessels nested beneath.
        int count = Math.min(3, Math.max(0,v.storage()/33));
        for (int i=0;i<count;i++) {
            float u = (i-(count-1)*.5f)*14.8f;
            float part = Math.max(0, Math.min(1, (v.reserve() - i * 33) / 33f));
            c.drawCircle(u, 34.5f, 6.4f, fill(DARK));
            c.drawCircle(u, 34.5f, 5.7f, stroke(part >= 1 ? 0xffd5ddf2 : 0xff75809e, 1.1f));
            if (part > 0) {
                c.save();
                shape.reset();
                shape.addCircle(u, 34.5f, 4.7f, Path.Direction.CW);
                c.clipPath(shape);
                float top = 34.5f + 4.8f - 9.8f * part;
                c.drawRect(u - 6, top, u + 6, 40, fill(part >= 1 ? WHITE : 0xffdce6ff));
                c.drawLine(u - 5, top, u + 5, top, stroke(WHITE, 1.1f));
                c.restore();
            }
            c.drawArc(u - 4.2f, 30.3f, u + 4.2f, 38.7f, 205, 65, false, stroke(0xa0ffffff, .8f));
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
        pen.setShader(null);
        // Ornate concentric Hallownest seal rings.
        c.drawCircle(0,0,73.5f,stroke(0x4592a4c8,.7f));
        c.drawCircle(0,0,77.5f,stroke(0x888498bc,1.05f));
        c.drawCircle(0,0,82,stroke(0x506b7e9f,.85f));
        c.save();
        for (int i=0; i<32; i++) {
            if (i%8 == 0) {
                // Cardinal Hallownest flourish brackets flanking gold diamonds.
                diamond(c, 0, -82, 3.8f, GOLD);
                diamond(c, 0, -82, 1.6f, WHITE);
                c.drawArc(-82, -82, 82, 82, -99, 5, false, stroke(0xb0efd49d, 1.1f));
                c.drawArc(-82, -82, 82, 82, -86, 5, false, stroke(0xb0efd49d, 1.1f));
            } else if (i%4 == 0) {
                diamond(c, 0, -82, 2.2f, 0xff8b96b8);
            } else {
                c.drawCircle(0,-82,1,fill(0xb0c0c8eb));
            }
            c.rotate(11.25f);
        }
        c.restore();
        // Layered tattered Mothwing Cloak falling away from the Knight's mask.
        for (int i=0;i<2;i++) {
            c.scale(-1,1);
            // Outer tattered wing-cape silhouette.
            shape.reset();
            shape.moveTo(0, 15);
            shape.cubicTo(24, 14, 38, 28, 46, 48);
            shape.lineTo(62, 65);
            shape.lineTo(48, 63);
            shape.lineTo(52, 70);
            shape.quadTo(32, 62, 21, 50);
            shape.lineTo(34, 77);
            shape.lineTo(22, 72);
            shape.lineTo(20, 77);
            shape.quadTo(9, 69, 0, 58);
            shape.close();
            c.drawPath(shape, fill(0xff2d3354));
            c.drawPath(shape, stroke(DARK, 2.2f));
            // Mid-cloak overlapping moth-wing pleat.
            shape.reset();
            shape.moveTo(4, 24);
            shape.cubicTo(32, 26, 36, 41, 54, 61);
            shape.quadTo(31, 56, 17, 45);
            shape.quadTo(11, 35, 4, 24);
            shape.close();
            c.drawPath(shape, fill(0xff525d8a));
            c.drawPath(shape, stroke(0x80212640, 1.1f));
            // Inner drape highlight fold.
            shape.reset();
            shape.moveTo(6, 34);
            shape.quadTo(20, 46, 29, 71);
            shape.quadTo(14, 62, 3, 51);
            shape.close();
            c.drawPath(shape, fill(0xff3e4770));
            // Raised collar shawl fold wrapping the neck.
            shape.reset();
            shape.moveTo(1, 31);
            shape.cubicTo(22, 30, 34, 23, 41, 17);
            shape.cubicTo(39, 32, 27, 45, 0, 49);
            shape.close();
            c.drawPath(shape, fill(0xff4c5784));
            c.drawPath(shape, stroke(0xff9aa8d0, 1.25f));
            // Soft shoulder silk highlight stroke.
            shape.reset();
            shape.moveTo(11, 29);
            shape.quadTo(28, 26, 37, 19);
            c.drawPath(shape, stroke(0x88ccd6f4, 1.1f));
        }
        // Deep void neck shadow under the chin.
        c.drawOval(-16, 20, 16, 38, fill(DARK));
        // Ornate collar clasp.
        c.drawCircle(0, 46, 7.2f, fill(DARK));
        c.drawCircle(0, 46, 6.7f, stroke(0xff9a8a6c, 1f));
        diamond(c, 0, 46, 5.1f, GOLD);
        diamond(c, 0, 45.2f, 2.4f, WHITE);
        // The Knight's porcelain horned mask.
        c.save();
        c.translate(0,-18);
        c.scale(5.7f,6.05f);
        c.drawPath(face,stroke(0xff060a16,1.1f));
        fill(WHITE).setShader(porcelain);
        c.drawPath(face,pen);
        pen.setShader(null);
        // Subtle inner shadow along lower chin & right horn underside.
        shape.reset();
        shape.moveTo(-4.8f, 7.1f);
        shape.quadTo(0, 9.6f, 4.9f, 7.1f);
        shape.quadTo(6.1f, 5.2f, 6.1f, 2.4f);
        c.drawPath(shape, stroke(0x558393ba, .42f));
        // Crisp brow & left-horn porcelain specular highlight.
        shape.reset();
        shape.moveTo(-7.1f, -1.2f);
        shape.cubicTo(-9.3f, -4.1f, -6.9f, -7.8f, -3.7f, -8.3f);
        c.drawPath(shape, stroke(0xc0ffffff, .34f));
        shape.reset();
        shape.moveTo(-4.6f, -1.2f);
        shape.quadTo(0, -.3f, 4.4f, -1.2f);
        c.drawPath(shape, stroke(0x7099a6c8, .22f));
        c.drawPath(face,stroke(0xfff9fbff,.22f));
        // Iconic hollow void eye sockets with subtle depth rim.
        for (int i=0;i<2;i++) {
            c.scale(-1,1);
            c.save();
            c.translate(2.85f, 3.15f);
            c.rotate(-6);
            c.drawOval(-1.62f, -2.25f, 1.62f, 2.25f, fill(0xff070914));
            c.drawArc(-1.42f, -2.0f, 1.42f, 2.0f, 18, 72, false, stroke(0xff383e57, .17f));
            c.drawArc(-1.42f, -2.0f, 1.42f, 2.0f, 200, 75, false, stroke(0xff03040a, .22f));
            c.restore();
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
        // Wrapped hilt shaft.
        c.drawRoundRect(-83, -4.6f, -33, 4.6f, 2.2f, 2.2f, fill(DARK));
        c.drawRoundRect(-82, -3.8f, -34, 3.8f, 1.8f, 1.8f, fill(tier == 4 ? 0xff7080a4 : 0xff525d78));
        c.drawRoundRect(-82, -3.8f, -34, 3.8f, 1.8f, 1.8f, stroke(tier == 4 ? WHITE : SILVER, .9f));
        for (int i = -77; i < -41; i += 6) {
            c.drawLine(i, 3.8f, i + 3.8f, -3.8f, stroke(DARK, 2.1f));
            c.drawLine(i + 1.8f, 3.3f, i + 5.1f, -3.3f, stroke(0x77b8c6e0, .8f));
        }
        // Pommel cap (more ornate at higher tiers).
        c.drawRoundRect(-85.5f, -5.6f, -79.5f, 5.6f, 2.2f, 2.2f, fill(DARK));
        c.drawRoundRect(-84.6f, -4.8f, -80.2f, 4.8f, 1.8f, 1.8f, fill(tier >= 2 ? WHITE : SILVER));
        if (tier >= 3) {
            diamond(c, -85.5f, 0, 2.4f, tier == 4 ? WHITE : GOLD);
        }
        // Blade outline path.
        Path blade = new Path();
        blade.moveTo(-42, -12.5f);
        blade.quadTo(7, -13.4f, 83, 0);
        blade.quadTo(7, 13.4f, -42, 12.5f);
        blade.quadTo(-34.5f, 0, -42, -12.5f);
        blade.close();
        // Subtle radiant edge aura on Pure Nail.
        if (tier == 4) {
            c.drawPath(blade, stroke(0x45bce6ff, 5.5f));
        }
        c.drawPath(blade, stroke(DARK, 3.2f));
        fill(WHITE).setShader(tier == 0 ? oldMetal : tier == 4 ? pureMetal : metal);
        c.drawPath(blade, pen);
        pen.setShader(null);
        // Sculpted hilt cross-collar where grip meets blade.
        shape.reset();
        shape.moveTo(-44, -10.5f);
        shape.lineTo(-37.5f, -12.5f);
        shape.quadTo(-33, 0, -37.5f, 12.5f);
        shape.lineTo(-44, 10.5f);
        shape.quadTo(-39.5f, 0, -44, -10.5f);
        shape.close();
        c.drawPath(shape, fill(tier == 4 ? 0xffe4ecff : tier >= 2 ? 0xffb8c4de : 0xff78849e));
        c.drawPath(shape, stroke(DARK, 1.3f));
        // Tier-specific Hallownest craftsmanship inside clipped blade.
        c.save();
        c.clipPath(blade);
        // Subtle upper specular bevel across blade.
        c.drawLine(-35, -8.5f, 75, -.8f, stroke(tier == 0 ? 0x50ffffff : 0xb5ffffff, 1.3f));
        if (tier == 0) {
            // Old Nail: pitted cracks, rusted tarnish patches, inward edge nicks.
            for (int n : new int[]{-22, 4, 29, 50}) {
                shape.reset();
                shape.moveTo(n, -11);
                shape.lineTo(n + 4.5f, -4);
                shape.lineTo(n - 1.5f, 1.5f);
                shape.lineTo(n + 4.5f, 7.5f);
                c.drawPath(shape, stroke(0xff1e2436, 1.6f));
                c.drawLine(n + 4.5f, -4, n + 9, -2.5f, stroke(0xff2a3248, 1f));
            }
            for (float[] nick : new float[][]{{-11, -12.8f, -8, -8.5f, -5, -12.8f},
                    {17, 12.2f, 20, 8.2f, 23, 12.2f}, {41, -9.2f, 44, -5.8f, 47, -8.6f}}) {
                shape.reset();
                shape.moveTo(nick[0], nick[1]);
                shape.lineTo(nick[2], nick[3]);
                shape.lineTo(nick[4], nick[5]);
                shape.close();
                c.drawPath(shape, fill(DARK));
            }
        } else if (tier == 1) {
            // Sharpened Nail: gleaming central ridge and crisp double bevel.
            c.drawLine(-36, 0, 79, 0, stroke(0xff49536e, 1.7f));
            c.drawLine(-34, -1.6f, 74, -.4f, stroke(0xd0ffffff, 1.1f));
            c.drawLine(-34, 2.4f, 64, 1.2f, stroke(0x66364059, 1f));
        } else if (tier == 2) {
            // Channelled Nail: iconic sculpted twin Hallownest channels & scroll flares.
            c.drawLine(-36, 0, 77, 0, stroke(0xff38425e, 1.5f));
            c.drawLine(-34, -1.2f, 74, -.3f, stroke(0xc8ffffff, .95f));
            for (int i : new int[]{-1, 1}) {
                // Carved recessed curved channel groove.
                shape.reset();
                shape.moveTo(-36, i * 1.6f);
                shape.cubicTo(-22, i * 10.5f, 12, i * 8.2f, 66, i * .6f);
                shape.cubicTo(14, i * 4.8f, -18, i * 6.5f, -36, i * 1.6f);
                shape.close();
                c.drawPath(shape, fill(0xff2c344e));
                c.drawPath(shape, stroke(0xffeaf0ff, .95f));
                // Inner bright highlight ridge following the channel.
                shape.reset();
                shape.moveTo(-30, i * 8.4f);
                shape.quadTo(4, i * 8.2f, 44, i * 3.4f);
                c.drawPath(shape, stroke(WHITE, 1.05f));
                // Base scroll hook accent near hilt.
                c.drawCircle(-27, i * 4.8f, 2.2f, stroke(0xffdce4f8, 1.1f));
            }
        } else if (tier == 3) {
            // Coiled Nail: interlocking raised spiral metallic bands around the blade.
            for (int n = -44; n < 72; n += 18) {
                shape.reset();
                shape.moveTo(n, -14);
                shape.cubicTo(n + 11, -9, n + 15, 2, n + 4, 14);
                c.drawPath(shape, stroke(0xff242b42, 5.2f));
                c.drawPath(shape, stroke(0xff8e9dba, 2.8f));
                c.drawPath(shape, stroke(0xffe8efff, 1.1f));
            }
            c.drawLine(-36, 0, 76, 0, stroke(0x5522293e, 1.1f));
        } else {
            // Pure Nail: intricate luminous pale Hallownest filigree spirals & etched scrollwork.
            c.drawLine(-35, 0, 79, 0, stroke(0x70566b92, 1.4f));
            for (int n = -40; n < 66; n += 17) {
                shape.reset();
                shape.moveTo(n, -13);
                shape.cubicTo(n + 14, -7, n + 16, 4, n + 3, 13);
                c.drawPath(shape, stroke(0xff4a5d84, 3.6f));
                c.drawPath(shape, stroke(WHITE, 1.8f));
                // Counter-crossing delicate filigree arc.
                shape.reset();
                shape.moveTo(n + 4, -10);
                shape.quadTo(n + 12, 0, n + 4, 10);
                c.drawPath(shape, stroke(0xb8bce6ff, 1.1f));
            }
            // Ornate diamond fuller inlay near the base.
            diamond(c, -22, 0, 4.4f, 0xff46597e);
            diamond(c, -22, 0, 2.6f, WHITE);
            diamond(c, -6, 0, 3.1f, 0xff5a6e96);
            diamond(c, -6, 0, 1.6f, WHITE);
        }
        c.restore();
        // Crisp outer blade rim highlight.
        c.drawPath(blade, stroke(tier == 4 ? WHITE : tier >= 2 ? 0xffe0e8fa : SILVER, 1.35f));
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
