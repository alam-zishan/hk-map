package dev.hkmap.companion;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Original ink marks for the margins of the field journal. */
final class JournalGlyph extends View {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String mark;
    private final int ink;

    JournalGlyph(Context context, String mark, int ink) {
        super(context);
        this.mark = mark;
        this.ink = ink;
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onDraw(Canvas c) {
        c.translate(getWidth() * .5f, getHeight() * .5f);
        float scale = Math.min(getWidth(), getHeight()) / 32f;
        c.scale(scale, scale);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.5f);
        pen.setColor(ink);
        switch (mark) {
            case "Collapse", "Expand" -> {
                c.drawRoundRect(-12,-10,12,10,3,3,pen);
                c.drawLine(-5,-9,-5,9,pen);
                int direction = mark.equals("Collapse") ? -1 : 1;
                c.drawLine(3-2*direction,-4,3+2*direction,0,pen);
                c.drawLine(3+2*direction,0,3-2*direction,4,pen);
            }
            case "Progress" -> {
                c.drawCircle(0,0,11,pen);
                c.drawCircle(0,0,7,pen);
                c.drawCircle(0,0,2,pen);
                c.drawLine(0,0,9,-10,pen);
                c.drawLine(9,-10,9,-13,pen);
                c.drawLine(9,-10,12,-10,pen);
            }
            case "Knight" -> {
                c.drawOval(-8, -11, 8, 10, pen);
                c.drawLine(0, -6, 0, 12, pen);
                c.drawArc(-8, -10, 8, 0, 0, 180, false, pen);
                for (int i : new int[]{-1,1}) {
                    c.drawLine(i*6, -7, i*11, -11, pen);
                    c.drawLine(i*7, 3, i*12, 7, pen);
                    c.drawLine(i*7, -1, i*12, -3, pen);
                }
            }
            case "Abilities" -> {
                for (int i = 0; i < 2; i++) {
                    c.scale(-1,1);
                    Path wing = new Path();
                    wing.moveTo(0, 4);
                    wing.quadTo(1, -6, 14, -11);
                    wing.quadTo(13, -2, 5, 1);
                    wing.quadTo(14, 0, 8, 7);
                    wing.quadTo(4, 11, 0, 4);
                    c.drawPath(wing, pen);
                }
            }
            case "Inventory" -> {
                c.drawRoundRect(-10, -6, 10, 10, 4, 4, pen);
                c.drawArc(-5, -11, 5, -1, 180, 180, false, pen);
                c.drawLine(-10, 0, 10, 0, pen);
                c.drawRoundRect(-2, -2, 2, 3, 1, 1, pen);
            }
            case "Charms" -> {
                c.drawCircle(0,0,11,pen);
                for (int i = 0; i < 3; i++) {
                    c.drawOval(-3,-8,3,0,pen);
                    c.rotate(120);
                }
            }
            case "NPCs" -> {
                c.drawRoundRect(-12, -10, 12, 6, 7, 7, pen);
                c.drawLine(-2, 6, -8, 11, pen);
                c.drawLine(-8, 11, -8, 6, pen);
                pen.setStyle(Paint.Style.FILL);
                for (int i=-1;i<=1;i++) c.drawCircle(i*5, -2, 1.4f, pen);
            }
            case "Areas" -> {
                Path fold = new Path();
                fold.moveTo(-11, -7); fold.lineTo(-4, -10); fold.lineTo(4, -7);
                fold.lineTo(11, -10); fold.lineTo(11, 7); fold.lineTo(4, 10);
                fold.lineTo(-4, 7); fold.lineTo(-11, 10); fold.close();
                c.drawPath(fold, pen);
                c.drawLine(-4, -10, -4, 7, pen);
                c.drawLine(4, -7, 4, 10, pen);
            }
            case "???" -> {
                c.drawArc(-10, -6, 10, 9, 195, 150, false, pen);
                c.drawArc(-10, -9, 10, 6, 15, 150, false, pen);
                c.drawLine(-8, -9, 8, 9, pen);
            }
            case "Bosses" -> drawCrest(c);
        }
    }

    private void drawCrest(Canvas c) {
        int breadth = 8, crown = 12;
        for (int i = 0; i < 2; i++) {
            c.scale(-1, 1);
            Path shell = new Path();
            shell.moveTo(0, -4);
            shell.quadTo(breadth, -4, breadth + 3, -crown);
            shell.quadTo(breadth + 2, -1, breadth, 3);
            shell.quadTo(breadth - 1, 9, 0, 11);
            c.drawPath(shell, pen);
            c.drawLine(4,-4,2,-11,pen);
            c.drawLine(breadth,3,13,0,pen);
            c.drawLine(breadth-1,6,11,9,pen);
            pen.setStyle(Paint.Style.FILL);
            c.drawOval(2, 0, breadth - 1, 4, pen);
            pen.setStyle(Paint.Style.STROKE);
        }
        c.drawLine(0, 6, 0, 10, pen);
    }
}
