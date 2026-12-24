package dev.hkmap.companion;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Original ink marks for the margins of the field journal. */
final class JournalGlyph extends View {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final String mark;
    private final int ink;

    JournalGlyph(Context context, String mark, int ink) {
        super(context);
        this.mark = mark;
        this.ink = ink;
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeCap(Paint.Cap.ROUND);
    }

    private void diamond(Canvas c, float x, float y, float r) {
        path.rewind();
        path.moveTo(x, y - r * 1.25f);
        path.lineTo(x + r, y);
        path.lineTo(x, y + r * 1.25f);
        path.lineTo(x - r, y);
        path.close();
        c.drawPath(path, pen);
    }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.translate(getWidth() * .5f, getHeight() * .5f);
        float scale = Math.min(getWidth(), getHeight()) / 32f;
        c.scale(scale, scale);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.45f);
        pen.setColor(ink);
        switch (mark) {
            case "Collapse", "Expand" -> {
                c.drawRoundRect(-12, -10, 12, 10, 3, 3, pen);
                c.drawLine(-4.5f, -9.5f, -4.5f, 9.5f, pen);
                pen.setStrokeWidth(1.1f);
                c.drawLine(-9.5f, -5, -7, -5, pen);
                c.drawLine(-9.5f, 0, -7, 0, pen);
                c.drawLine(-9.5f, 5, -7, 5, pen);
                pen.setStrokeWidth(1.5f);
                int direction = mark.equals("Collapse") ? -1 : 1;
                c.drawLine(3.5f - 2.3f * direction, -4.2f, 3.5f + 2.3f * direction, 0, pen);
                c.drawLine(3.5f + 2.3f * direction, 0, 3.5f - 2.3f * direction, 4.2f, pen);
            }
            case "Progress" -> {
                // Concentric astrolabe rings with cardinal notches and fletched arrow.
                c.drawCircle(0, 0, 11.2f, pen);
                pen.setStrokeWidth(1.15f);
                c.drawCircle(0, 0, 6.8f, pen);
                for (int i = 0; i < 4; i++) {
                    c.drawLine(0, -13.2f, 0, -11.2f, pen);
                    c.rotate(90);
                }
                pen.setStyle(Paint.Style.FILL);
                c.drawCircle(0, 0, 2.2f, pen);
                pen.setStyle(Paint.Style.STROKE);
                pen.setStrokeWidth(1.45f);
                c.drawLine(0, 0, 10.5f, -10.5f, pen);
                // Fletching feathers at arrow tail.
                c.drawLine(7.5f, -7.5f, 7.5f, -12.2f, pen);
                c.drawLine(7.5f, -7.5f, 12.2f, -7.5f, pen);
                c.drawLine(10.2f, -10.2f, 10.2f, -13.4f, pen);
                c.drawLine(10.2f, -10.2f, 13.4f, -10.2f, pen);
            }
            case "Knight" -> {
                // The Knight's iconic horned Hallownest mask with draped cloak collar.
                path.rewind();
                path.moveTo(-7.5f, -1.5f);
                path.cubicTo(-11.8f, -6, -7.8f, -12.2f, -3.2f, -12.2f);
                path.cubicTo(-6.2f, -9.5f, -6.8f, -4.4f, -4, -4.2f);
                path.quadTo(0, -3.2f, 4, -4.2f);
                path.cubicTo(6.8f, -4.4f, 6.2f, -9.5f, 3.2f, -12.2f);
                path.cubicTo(7.8f, -12.2f, 11.8f, -6, 7.5f, -1.5f);
                path.cubicTo(7, 2, 7.2f, 5.2f, 4.8f, 6.8f);
                path.quadTo(0, 9.2f, -4.8f, 6.8f);
                path.cubicTo(-7.2f, 5.2f, -7, 2, -7.5f, -1.5f);
                path.close();
                c.drawPath(path, pen);
                // Hollow eyes.
                pen.setStyle(Paint.Style.FILL);
                for (int i : new int[]{-1, 1}) {
                    c.drawOval(i * 3.1f - 1.6f, -.4f, i * 3.1f + 1.6f, 4.2f, pen);
                }
                // Draped cloak shoulders beneath the mask.
                pen.setStyle(Paint.Style.STROKE);
                pen.setStrokeWidth(1.25f);
                for (int i = 0; i < 2; i++) {
                    c.scale(-1, 1);
                    path.rewind();
                    path.moveTo(4.2f, 7.2f);
                    path.quadTo(9.5f, 8.6f, 11.2f, 12.6f);
                    path.lineTo(5.6f, 11.4f);
                    path.lineTo(3.2f, 13.2f);
                    path.lineTo(0, 10.6f);
                    c.drawPath(path, pen);
                }
            }
            case "Abilities" -> {
                // Monarch Wings with delicate inner wing veins and center body jewel.
                for (int i = 0; i < 2; i++) {
                    c.scale(-1, 1);
                    path.rewind();
                    path.moveTo(1.2f, 2.5f);
                    path.cubicTo(2, -5.5f, 8, -11.5f, 14, -11.2f);
                    path.cubicTo(13.8f, -4.5f, 10, -1, 5.4f, 1);
                    path.cubicTo(12.2f, 1.4f, 12.6f, 7.2f, 7.6f, 9.8f);
                    path.quadTo(3.5f, 11, 1.2f, 4.8f);
                    path.close();
                    c.drawPath(path, pen);
                    // Fine wing veins.
                    pen.setStrokeWidth(1f);
                    c.drawLine(3.2f, -1.2f, 10.5f, -7.2f, pen);
                    c.drawLine(3.5f, 3.2f, 8.2f, 6.2f, pen);
                    pen.setStrokeWidth(1.45f);
                }
                pen.setStyle(Paint.Style.FILL);
                diamond(c, 0, 3, 2);
            }
            case "Inventory" -> {
                // Adventurer's satchel with arched handle, flap seam, straps and diamond clasp.
                c.drawRoundRect(-11.2f, -5.5f, 11.2f, 10.8f, 3.5f, 3.5f, pen);
                c.drawArc(-4.8f, -11.6f, 4.8f, -1.6f, 180, 180, false, pen);
                // Scalloped satchel flap.
                path.rewind();
                path.moveTo(-11.2f, -.5f);
                path.quadTo(-5.5f, 2.2f, -2.4f, 1.5f);
                path.moveTo(11.2f, -.5f);
                path.quadTo(5.5f, 2.2f, 2.4f, 1.5f);
                c.drawPath(path, pen);
                // Vertical leather straps & brass corner marks.
                pen.setStrokeWidth(1.1f);
                for (int i : new int[]{-1, 1}) {
                    c.drawLine(i * 6.5f, -5.2f, i * 6.5f, 10.4f, pen);
                    c.drawArc(i > 0 ? 7.5f : -11.2f, 6.8f, i > 0 ? 11.2f : -7.5f, 10.8f,
                            i > 0 ? 180 : 270, 90, false, pen);
                }
                // Center Hallownest diamond clasp.
                pen.setStrokeWidth(1.3f);
                diamond(c, 0, 1.8f, 2.5f);
            }
            case "Charms" -> {
                // Ornate circular charm setting with trefoil petals and beaded rim.
                c.drawCircle(0, 0, 11.4f, pen);
                pen.setStrokeWidth(1.1f);
                c.drawCircle(0, 0, 9.2f, pen);
                pen.setStrokeWidth(1.3f);
                for (int i = 0; i < 3; i++) {
                    path.rewind();
                    path.moveTo(0, -1.5f);
                    path.cubicTo(-4.2f, -3.5f, -3.6f, -8.5f, 0, -9);
                    path.cubicTo(3.6f, -8.5f, 4.2f, -3.5f, 0, -1.5f);
                    c.drawPath(path, pen);
                    c.rotate(120);
                }
                pen.setStyle(Paint.Style.FILL);
                c.drawCircle(0, 0, 2, pen);
                for (int i = 0; i < 6; i++) {
                    c.drawCircle(0, -13.1f, .9f, pen);
                    c.rotate(60);
                }
            }
            case "NPCs" -> {
                // Hallownest ornate dialogue bubble with curved tail and diamond pips.
                path.rewind();
                path.moveTo(-6, -10.2f);
                path.lineTo(6, -10.2f);
                path.cubicTo(11.5f, -10.2f, 12.4f, -6.5f, 12.4f, -2);
                path.cubicTo(12.4f, 2.8f, 11, 6, 6, 6);
                path.lineTo(-1.2f, 6);
                path.quadTo(-4.8f, 9.8f, -9.2f, 11.2f);
                path.quadTo(-7.2f, 8.2f, -7.2f, 6);
                path.cubicTo(-11.4f, 5.8f, -12.4f, 2.6f, -12.4f, -2);
                path.cubicTo(-12.4f, -6.5f, -11.5f, -10.2f, -6, -10.2f);
                path.close();
                c.drawPath(path, pen);
                // Delicate inner top accent line.
                pen.setStrokeWidth(.9f);
                c.drawLine(-5.5f, -7.8f, 5.5f, -7.8f, pen);
                pen.setStyle(Paint.Style.FILL);
                for (int i = -1; i <= 1; i++) diamond(c, i * 5.1f, -1.6f, 1.45f);
            }
            case "Areas" -> {
                // Tri-fold Hallownest parchment map with inked trail and compass pin.
                path.rewind();
                path.moveTo(-11.5f, -7.2f); path.lineTo(-4, -10.4f); path.lineTo(4, -7.2f);
                path.lineTo(11.5f, -10.4f); path.lineTo(11.5f, 7.2f); path.lineTo(4, 10.4f);
                path.lineTo(-4, 7.2f); path.lineTo(-11.5f, 10.4f); path.close();
                c.drawPath(path, pen);
                pen.setStrokeWidth(1.1f);
                c.drawLine(-4, -10, -4, 7, pen);
                c.drawLine(4, -7, 4, 10, pen);
                // Winding inked tunnel path across the map.
                path.rewind();
                path.moveTo(-8.8f, 4.2f);
                path.quadTo(-5.8f, -1.8f, -1.4f, -.5f);
                path.quadTo(2.4f, .8f, 7.8f, -3.5f);
                c.drawPath(path, pen);
                pen.setStyle(Paint.Style.FILL);
                diamond(c, 7.8f, -3.5f, 1.7f);
                c.drawCircle(-8.8f, 4.2f, 1.2f, pen);
            }
            case "???" -> {
                c.drawArc(-10.5f, -6.5f, 10.5f, 9.5f, 195, 150, false, pen);
                c.drawArc(-10.5f, -9.5f, 10.5f, 6.5f, 15, 150, false, pen);
                pen.setStrokeWidth(1.1f);
                c.drawCircle(0, 0, 3.6f, pen);
                pen.setStrokeWidth(1.55f);
                c.drawLine(-9, -9.5f, 9, 9.5f, pen);
            }
            case "Bosses" -> drawCrest(c);
        }
        c.restore();
    }

    private void drawCrest(Canvas c) {
        int breadth = 8, crown = 12;
        for (int i = 0; i < 2; i++) {
            c.scale(-1, 1);
            path.rewind();
            path.moveTo(0, -4.5f);
            path.quadTo(breadth, -4.2f, breadth + 3.4f, -crown);
            path.quadTo(breadth + 2.4f, -.8f, breadth, 3);
            path.quadTo(breadth - 1.2f, 9.2f, 0, 11.4f);
            c.drawPath(path, pen);
            pen.setStrokeWidth(1.2f);
            c.drawLine(4.2f, -4.2f, 2.2f, -11.2f, pen);
            c.drawLine(breadth, 2.8f, 13.2f, -.4f, pen);
            c.drawLine(breadth - 1, 6, 11.2f, 9, pen);
            // Fierce brow ridge & angled eye.
            c.drawLine(1.2f, -1.2f, 6.8f, -2.5f, pen);
            pen.setStyle(Paint.Style.FILL);
            path.rewind();
            path.moveTo(1.8f, 2.2f);
            path.quadTo(4.2f, -.5f, 6.8f, .6f);
            path.quadTo(5.6f, 4.5f, 1.8f, 2.2f);
            path.close();
            c.drawPath(path, pen);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.45f);
        }
        pen.setStrokeWidth(1.1f);
        c.drawLine(0, 5.5f, 0, 10.6f, pen);
    }
}
