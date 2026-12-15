package dev.hkmap.companion;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Each action keeps its full touch target, spoken name and long-press label. */
final class MapAction extends View {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path shade = KnightPanel.faceShape();
    private final RadialGradient lit = new RadialGradient(0,0,22,0x66576489,0,Shader.TileMode.CLAMP);
    private String action;

    MapAction(Context context, String name, Runnable listener) {
        super(context);
        action(name);
        setOnClickListener(view -> listener.run());
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeCap(Paint.Cap.ROUND);
    }

    void action(String name) {
        if (name.equals(action)) return;
        action = name;
        setContentDescription(name);
        setTooltipText(name);
        invalidate();
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    private void draw(Canvas c, float... coords) {
        path.rewind();
        path.moveTo(coords[0],coords[1]);
        for (int i=2; i<coords.length; i+=2) path.lineTo(coords[i],coords[i+1]);
        c.drawPath(path,pen);
    }

    @Override protected void onDraw(Canvas c) {
        c.translate(getWidth()*.5f,getHeight()*.5f);
        float scale = Math.min(getWidth(),getHeight())/44f;
        c.scale(scale,scale);
        boolean accent = isSelected() || isPressed() || action.equals("Route here");
        int color = accent ? 0xffffd995 : 0xffe3e7f4;
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(lit);
        pen.setAlpha(accent ? 254 : 125);
        c.drawCircle(0,0,22,pen);
        pen.setShader(null);
        pen.setColor(color);
        pen.setStrokeWidth(1.65f);
        pen.setStyle(Paint.Style.STROKE);
        if (!isEnabled()) pen.setAlpha(85);
        if (isPressed()) c.scale(.9f,.9f);
        switch (action) {
            case "Journal" -> {
                for(int i=0;i<2;i++) {
                    c.scale(-1,1);
                    path.rewind();
                    path.moveTo(0,-6);
                    path.quadTo(4,-10,11,-9);
                    path.lineTo(11,7);
                    path.quadTo(5,6,0,10);
                    path.close();
                    c.drawPath(path,pen);
                    c.drawLine(3, -3, 7,-4,pen);
                    c.drawLine(3, 1, 7,0,pen);
                }
            }
            case "World","Drawing…" -> {
                draw(c,-12,-7,-4,-11,4,-7,12,-11,12,7,4,11,-4,7,-12,11,-12,-7);
                c.drawLine(-4,-10,-4,7,pen);
                c.drawLine(4,-7,4,10,pen);
                c.drawCircle(0,-1,1.3f,pen);
            }
            case "Follow" -> {
                c.drawCircle(0,0,11,pen);
                c.rotate(32);
                pen.setStyle(Paint.Style.FILL);
                draw(c,0,-9,-4,6,0,3,4,6,0,-9);
                for (int i=0;i<4;i++) {
                    c.drawCircle(0,-13,1,pen);
                    c.rotate(90);
                }
            }
            case "Route here" -> {
                c.drawCircle(0,0,9,pen);
                for(int i=0;i<4;i++) {
                    c.drawLine(0,7,0,13,pen);
                    c.rotate(90);
                }
                pen.setStyle(Paint.Style.FILL);
                c.drawCircle(0,0,3.3f,pen);
            }
            case "Route to Shade" -> {
                c.scale(1.22f,1.22f);
                pen.setStyle(Paint.Style.FILL);
                pen.setColor(0xff040611);
                c.drawPath(shade,pen);
                pen.setColor(isEnabled()?0xffd8ccff:0x66d8ccff);
                pen.setStyle(Paint.Style.STROKE);
                pen.setStrokeWidth(1.25f);
                c.drawPath(shade,pen);
                pen.setStyle(Paint.Style.FILL);
                for(int i=0;i<2;i++) {
                    c.scale(-1,1);
                    c.drawOval(1.5f,.2f,4.6f,4.5f,pen);
                    c.drawCircle(10,-2,1,pen);
                    c.drawCircle(8,5,.6f,pen);
                }
            }
            case "Next room","Next route" -> {
                draw(c,-10,8,-5,8,4,-7,10,-7);
                draw(c,6,-11,10,-7,6,-3);
                draw(c,-10,-7,-5,-7,-2,-2);
                draw(c,2,3,5,8,10,8);
                draw(c,6,4,10,8,6,12);
            }
            case "Previous life","Current life" -> {
                c.drawArc(-10,-10,10,10,190,310,false,pen);
                draw(c,-13,-6,-10,-1,-5,-4);
                draw(c,0,-6,0,0,4,3);
            }
            case "Return" -> {
                draw(c,-2,-8,-11,0,-2,8);
                c.drawLine(-10,0,11,0,pen);
            }
            case "Cancel" -> {
                c.drawCircle(0,0,11,pen);
                draw(c,-4,-4,4,4);
                draw(c,4,-4,-4,4);
            }
            case "Select room" -> draw(c,-9,0,-3,7,10,-7);
            default -> {
                for (int i=0;i<4;i++) {
                    draw(c,-10,-4,-10,-10,-4,-10);
                    c.rotate(90);
                }
                draw(c,0,-5,3,0,0,5,-3,0,0,-5);
            }
        }
    }
}
