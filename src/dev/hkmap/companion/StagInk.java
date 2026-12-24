package dev.hkmap.companion;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Detailed animated ink illustration of a content Last Stag trotting through the Stagways. */
final class StagInk {
    static final long FRAME_MS = 33;
    private static final float STAGE_WIDTH = 360f;
    private static final float STAGE_HEIGHT = 240f;
    private static final double TROT_SECONDS = 0.78;
    private static final double BELL_SECONDS = 2.6;
    private static final double FADE_SECONDS = 0.28;

    private static final int INK = 0xff0a0e19;
    private static final int ARCH_FILL = 0xff161c2d;
    private static final int ARCH_RIM = 0xff3b4763;
    private static final int BELLY = 0xff111726;
    private static final int FAR_LEG = 0xff151d2f;
    private static final int NEAR_LEG = 0xff26354c;
    private static final int LEG_HIGHLIGHT = 0xff6e84a4;
    private static final int BODY_DARK = 0xff192438;
    private static final int BODY_MID = 0xff293d54;
    private static final int BODY_LIGHT = 0xff425c78;
    private static final int PLATE_SHADOW = 0xff0f1625;
    private static final int PLATE_RIM = 0xff7a90b0;
    private static final int COLLAR_DARK = 0xff1b2538;
    private static final int COLLAR_LIGHT = 0xff2d3f58;
    private static final int HARNESS = 0xff3b3036;
    private static final int SADDLE_BODY = 0xff273046;
    private static final int SADDLE_DARK = 0xff181e30;
    private static final int CLOAK_FILL = 0xff3f5270;
    private static final int CLOAK_TRIM = 0xffb7c5de;
    private static final int SHELL_BRIGHT = 0xfffaf4e6;
    private static final int SHELL_MID = 0xffe6decb;
    private static final int SHELL_SHADE = 0xffb4bfd4;
    private static final int HORN_SHADE = 0xff92a0ba;
    private static final int FAR_HORN = 0xffa7b2c9;
    private static final int HORN_RIDGE = 0xff6c7994;
    private static final int SILVER = 0xff9ca8c2;
    private static final int RIM = 0xff6d7894;
    private static final int GOLD = 0xffefd49d;
    private static final int GOLD_BRIGHT = 0xffffefc4;
    private static final int GOLD_DEEP = 0xffa87e42;
    private static final int MUTED = 0xffb6bed1;

    // (y, length, speed, phase) for drifting Stagway tunnel wisps.
    private static final float[][] WISPS = {
        {-74f, 58f, 0.34f, 0.08f},
        {-46f, 42f, 0.44f, 0.54f},
        {-18f, 68f, 0.29f, 0.80f},
        {10f, 48f, 0.40f, 0.27f},
        {32f, 54f, 0.36f, 0.66f},
        {-58f, 36f, 0.48f, 0.92f},
    };

    // (y, radius, speed, phase, kind: 0=silver dot, 1=gold dot, 2=Lumafly star)
    private static final float[][] MOTES = {
        {-78f, 2.2f, 0.22f, 0.06f, 2f},
        {-54f, 1.3f, 0.32f, 0.41f, 0f},
        {-28f, 2.4f, 0.19f, 0.72f, 2f},
        {-6f, 1.4f, 0.29f, 0.21f, 0f},
        {18f, 1.8f, 0.25f, 0.54f, 1f},
        {35f, 1.3f, 0.35f, 0.87f, 0f},
        {-64f, 1.5f, 0.26f, 0.63f, 0f},
        {24f, 2.1f, 0.21f, 0.15f, 2f},
        {4f, 1.2f, 0.33f, 0.91f, 0f},
        {-40f, 1.7f, 0.24f, 0.36f, 1f},
    };

    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tailTip = new Path();
    private final Path belly = new Path();
    private final Path body = new Path();
    private final Path plateBack = new Path();
    private final Path plateMid = new Path();
    private final Path plateFront = new Path();
    private final Path harnessStrap = new Path();
    private final Path saddleBack = new Path();
    private final Path saddleSeat = new Path();
    private final Path mantleBack = new Path();
    private final Path mantleFront = new Path();
    private final Path farHorn = new Path();
    private final Path nearHorn = new Path();
    private final Path nearHornShadow = new Path();
    private final Path hornRidge = new Path();
    private final Path head = new Path();
    private final Path headShade = new Path();
    private final Path headBrow = new Path();
    private final Path eye = new Path();
    private final Path bell = new Path();
    private final Path scratch = new Path();
    private final RadialGradient aura = new RadialGradient(0, -10, 138,
            new int[]{0x4856728f, 0x22364862, 0x001b2030}, new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP);
    private final RadialGradient lanternGlow = new RadialGradient(0, 0, 30,
            new int[]{0x66ffe9a8, 0x26efd49d, 0x00efd49d}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
    private final LinearGradient carapace = new LinearGradient(-58, -36, 20, 22,
            new int[]{BODY_LIGHT, BODY_MID, BODY_DARK}, new float[]{0f, 0.46f, 1f}, Shader.TileMode.CLAMP);
    private final LinearGradient shell = new LinearGradient(18, -56, 62, 16,
            new int[]{SHELL_BRIGHT, SHELL_MID, SHELL_SHADE}, new float[]{0f, 0.60f, 1f}, Shader.TileMode.CLAMP);

    StagInk() {
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        buildShapes();
    }

    private void buildShapes() {
        // Pointed rear elytron tail tip behind the main shell.
        tailTip.moveTo(-54f, 5f);
        tailTip.cubicTo(-65f, 7f, -72f, 13f, -68f, 18f);
        tailTip.cubicTo(-61f, 20f, -53f, 18f, -48f, 14f);
        tailTip.close();

        // Recessed segmented underbelly beneath the armored plates.
        belly.moveTo(-54f, 12f);
        belly.cubicTo(-34f, 23f, 6f, 24f, 24f, 12f);
        belly.cubicTo(16f, 19f, -26f, 20f, -54f, 12f);
        belly.close();

        // Heavy arched armored beetle torso, facing right.
        body.moveTo(-60f, 11f);
        body.cubicTo(-66f, -15f, -44f, -35f, -10f, -34f);
        body.cubicTo(11f, -33f, 25f, -24f, 30f, -9f);
        body.cubicTo(31f, 7f, 21f, 18f, 2f, 20f);
        body.cubicTo(-24f, 22f, -50f, 19f, -60f, 11f);
        body.close();

        // Overlapping carapace plate seams along the back.
        plateBack.moveTo(-45f, -21f);
        plateBack.cubicTo(-49f, -5f, -46f, 8f, -37f, 17f);

        plateMid.moveTo(-26f, -31f);
        plateMid.cubicTo(-31f, -12f, -28f, 6f, -18f, 19f);

        plateFront.moveTo(-7f, -32f);
        plateFront.cubicTo(-11f, -12f, -8f, 6f, 2f, 19f);

        // Leather cinch harness strap wrapping around the torso.
        harnessStrap.moveTo(-12f, -25f);
        harnessStrap.cubicTo(-16f, -8f, -13f, 8f, -5f, 19f);
        harnessStrap.lineTo(1f, 19f);
        harnessStrap.cubicTo(-7f, 8f, -10f, -8f, -6f, -25f);
        harnessStrap.close();

        // Howdah-style carved backrest & brass pommel saddle.
        saddleBack.moveTo(-31f, -30f);
        saddleBack.cubicTo(-34f, -40f, -26f, -45f, -18f, -42f);
        saddleBack.cubicTo(-15f, -39f, -14f, -35f, -10f, -34f);
        saddleBack.cubicTo(-3f, -32f, 4f, -34f, 9f, -38f);
        saddleBack.cubicTo(13f, -34f, 12f, -26f, 5f, -22f);
        saddleBack.cubicTo(-8f, -19f, -25f, -21f, -31f, -30f);
        saddleBack.close();

        saddleSeat.moveTo(-24f, -30f);
        saddleSeat.cubicTo(-18f, -34f, -2f, -33f, 6f, -31f);
        saddleSeat.cubicTo(6f, -25f, -14f, -23f, -24f, -30f);
        saddleSeat.close();

        // Two overlapping scalloped chitin neck mantle plumes (Last Stag's thick ruff).
        mantleBack.moveTo(10f, -24f);
        mantleBack.cubicTo(20f, -25f, 30f, -18f, 32f, -6f);
        mantleBack.cubicTo(33f, 9f, 23f, 21f, 10f, 20f);
        mantleBack.cubicTo(14f, 13f, 10f, 8f, 14f, 1f);
        mantleBack.cubicTo(11f, -6f, 13f, -14f, 10f, -24f);
        mantleBack.close();

        mantleFront.moveTo(15f, -23f);
        mantleFront.cubicTo(25f, -24f, 33f, -14f, 33f, 2f);
        mantleFront.cubicTo(31f, 14f, 22f, 19f, 13f, 16f);
        mantleFront.cubicTo(19f, 6f, 20f, -10f, 15f, -23f);
        mantleFront.close();

        // Far stag horn with sculpted curve and fork tip.
        farHorn.moveTo(29f, -21f);
        farHorn.cubicTo(40f, -28f, 49f, -40f, 45f, -53f);
        farHorn.cubicTo(43f, -58f, 37f, -60f, 32f, -56f);
        farHorn.cubicTo(37f, -52f, 38f, -45f, 35f, -38f);
        farHorn.lineTo(30f, -37f);
        farHorn.lineTo(32f, -32f);
        farHorn.cubicTo(29f, -27f, 25f, -24f, 21f, -22f);
        farHorn.close();

        // Iconic sweeping front stag horn with faceted bevel and twin inner tines.
        nearHorn.moveTo(35f, -18f);
        nearHorn.cubicTo(55f, -24f, 70f, -39f, 65f, -56f);
        nearHorn.cubicTo(63f, -63f, 54f, -67f, 46f, -61f);
        nearHorn.cubicTo(53f, -57f, 56f, -49f, 52f, -41f);
        nearHorn.lineTo(44f, -42f);
        nearHorn.lineTo(48f, -35f);
        nearHorn.lineTo(41f, -32f);
        nearHorn.lineTo(44f, -27f);
        nearHorn.cubicTo(39f, -23f, 34f, -21f, 28f, -20f);
        nearHorn.close();

        // Shaded lower bevel facet inside the near horn.
        nearHornShadow.moveTo(35f, -18f);
        nearHornShadow.cubicTo(55f, -24f, 70f, -39f, 65f, -56f);
        nearHornShadow.cubicTo(64f, -43f, 53f, -30f, 35f, -22f);
        nearHornShadow.close();

        hornRidge.moveTo(38f, -21f);
        hornRidge.cubicTo(52f, -28f, 61f, -40f, 59f, -54f);

        // Noble elongated pale-ivory Stag head mask.
        head.moveTo(19f, -22f);
        head.cubicTo(33f, -27f, 51f, -21f, 58f, -8f);
        head.cubicTo(61f, -1f, 57f, 8f, 47f, 11f);
        head.cubicTo(37f, 14f, 25f, 13f, 18f, 7f);
        head.cubicTo(15f, -2f, 15f, -14f, 19f, -22f);
        head.close();

        // Cool under-jaw mask shading for dimensional depth.
        headShade.moveTo(18f, 3f);
        headShade.cubicTo(27f, 9f, 43f, 9f, 56f, 2f);
        headShade.cubicTo(54f, 8f, 46f, 12f, 36f, 13f);
        headShade.cubicTo(26f, 13f, 20f, 10f, 18f, 3f);
        headShade.close();

        // Sculpted brow ridge seam across the forehead.
        headBrow.moveTo(22f, -16f);
        headBrow.cubicTo(33f, -20f, 45f, -17f, 53f, -10f);

        // Warm happy squinting eye arc.
        eye.moveTo(32f, -5.5f);
        eye.cubicTo(35.2f, -12.8f, 43.2f, -12.8f, 46.5f, -5.5f);

        // Detailed Stagway station bell for the filigree divider.
        bell.moveTo(0f, -8.2f);
        bell.cubicTo(4.8f, -8.2f, 6.8f, -3.8f, 7.2f, 1.6f);
        bell.lineTo(9.4f, 4.6f);
        bell.lineTo(-9.4f, 4.6f);
        bell.lineTo(-7.2f, 1.6f);
        bell.cubicTo(-6.8f, -3.8f, -4.8f, -8.2f, 0f, -8.2f);
        bell.close();
    }

    static float fade(double seconds) {
        if (!Double.isFinite(seconds) || seconds <= 0) return 0f;
        double t = Math.min(1.0, seconds / FADE_SECONDS);
        return (float) (t * t * (3.0 - 2.0 * t));
    }

    // Gentle double-beat trotting bounce in logical units.
    static float bob(double seconds) {
        double phase = (seconds / TROT_SECONDS) * Math.PI * 2.0;
        return (float) (-3.0 * Math.sin(phase) - 0.75 * Math.sin(phase * 2.0 - 0.5));
    }

    // Slight cheerful pitch rock in degrees as the Stag trots.
    static float tilt(double seconds) {
        double phase = (seconds / TROT_SECONDS) * Math.PI * 2.0;
        return (float) (2.2 * Math.sin(phase + 0.45));
    }

    // Normalized [0, 1) travel progress moving right-to-left.
    static float drift(double seconds, float speed, float offset) {
        double value = (seconds * speed + offset) % 1.0;
        if (value < 0) value += 1.0;
        return (float) value;
    }

    static float bellPulse(double seconds) {
        double value = (seconds / BELL_SECONDS) % 1.0;
        if (value < 0) value += 1.0;
        return (float) value;
    }

    void draw(Canvas canvas, float width, float height, double seconds) {
        if (canvas == null || width <= 0 || height <= 0) return;
        double elapsed = Math.max(0.0, seconds);
        float alpha = fade(elapsed);
        if (alpha <= 0.001f) alpha = 0.05f;
        float scale = Math.min(width / STAGE_WIDTH, height / STAGE_HEIGHT) * 0.90f;
        if (scale <= 0f) return;

        canvas.save();
        canvas.translate(width * 0.5f, height * 0.48f);
        canvas.scale(scale, scale);

        drawAura(canvas, elapsed, alpha);
        drawTunnelArches(canvas, elapsed, alpha);
        drawTunnelMotion(canvas, elapsed, alpha);
        drawCrestFrame(canvas, elapsed, alpha);
        drawStag(canvas, elapsed, alpha);
        drawDividerAndCaption(canvas, elapsed, alpha);

        canvas.restore();
    }

    private void drawAura(Canvas canvas, double seconds, float alpha) {
        float breath = 0.87f + 0.13f * (float) Math.sin(seconds * 2.0);
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(aura);
        pen.setAlpha(clampAlpha(alpha * breath));
        canvas.drawCircle(0f, -10f, 138f, pen);
        pen.setShader(null);
    }

    // Subtle scrolling gothic Stagway stone arches in parallax behind the Stag.
    private void drawTunnelArches(Canvas canvas, double seconds, float alpha) {
        for (int i = 0; i < 3; i++) {
            float p = drift(seconds, 0.24f, i / 3f);
            float edge = (float) Math.sin(p * Math.PI);
            float x = 136f - p * 272f;
            float archAlpha = alpha * edge * edge * 0.42f;

            scratch.rewind();
            scratch.moveTo(x - 24f, 40f);
            scratch.lineTo(x - 24f, -24f);
            scratch.cubicTo(x - 24f, -54f, x - 10f, -72f, x, -78f);
            scratch.cubicTo(x + 10f, -72f, x + 24f, -54f, x + 24f, -24f);
            scratch.lineTo(x + 24f, 40f);
            scratch.lineTo(x + 16f, 40f);
            scratch.lineTo(x + 16f, -22f);
            scratch.cubicTo(x + 16f, -46f, x + 6f, -61f, x, -66f);
            scratch.cubicTo(x - 6f, -61f, x - 16f, -46f, x - 16f, -22f);
            scratch.lineTo(x - 16f, 40f);
            scratch.close();

            pen.setStyle(Paint.Style.FILL);
            pen.setColor(withAlpha(ARCH_FILL, archAlpha));
            canvas.drawPath(scratch, pen);

            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(0.95f);
            pen.setColor(withAlpha(ARCH_RIM, archAlpha * 0.95f));
            canvas.drawPath(scratch, pen);
        }
    }

    private void drawTunnelMotion(Canvas canvas, double seconds, float alpha) {
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.2f);
        for (float[] wisp : WISPS) {
            float progress = drift(seconds, wisp[2], wisp[3]);
            float edge = (float) Math.sin(progress * Math.PI);
            float x = 160f - progress * 320f;
            pen.setColor(withAlpha(SILVER, alpha * edge * 0.28f));
            canvas.drawLine(x - wisp[1] * 0.5f, wisp[0], x + wisp[1] * 0.5f, wisp[0], pen);
        }

        pen.setStyle(Paint.Style.FILL);
        for (float[] mote : MOTES) {
            float progress = drift(seconds, mote[2], mote[3]);
            float edge = (float) Math.sin(progress * Math.PI);
            float x = 152f - progress * 304f;
            float y = mote[0] + 3.0f * (float) Math.sin(seconds * 2.3 + mote[3] * 12.0);
            if (mote[4] > 1.5f) {
                spark(canvas, x, y, mote[1], withAlpha(GOLD_BRIGHT, alpha * edge * 0.62f));
            } else {
                int base = mote[4] > 0.5f ? GOLD : SILVER;
                pen.setColor(withAlpha(base, alpha * edge * 0.55f));
                canvas.drawCircle(x, y, mote[1], pen);
            }
        }
    }

    private void drawCrestFrame(Canvas canvas, double seconds, float alpha) {
        // Double-ring Hallownest filigree medallion behind the Stag.
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.05f);
        pen.setColor(withAlpha(RIM, alpha * 0.44f));
        canvas.drawArc(-90f, -88f, 90f, 68f, 200f, 140f, false, pen);
        canvas.drawArc(-90f, -88f, 90f, 68f, 20f, 140f, false, pen);

        pen.setStrokeWidth(0.65f);
        pen.setColor(withAlpha(RIM, alpha * 0.26f));
        canvas.drawArc(-85f, -83f, 85f, 63f, 205f, 130f, false, pen);
        canvas.drawArc(-85f, -83f, 85f, 63f, 25f, 130f, false, pen);

        for (int side : new int[]{-1, 1}) {
            float x = side * 90f;
            diamond(canvas, x, -10f, 3.0f, withAlpha(GOLD, alpha * 0.72f));
            diamond(canvas, x + side * 8f, -10f, 1.5f, withAlpha(RIM, alpha * 0.55f));
        }

        // Stagway stone track line with moving paving-stone dashes synced to stride.
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.1f);
        pen.setColor(withAlpha(RIM, alpha * 0.40f));
        canvas.drawLine(-82f, 40f, 82f, 40f, pen);

        pen.setStrokeWidth(1.4f);
        for (int i = 0; i < 6; i++) {
            float p = drift(seconds, 0.85f, i / 6f);
            float edge = (float) Math.sin(p * Math.PI);
            float sx = 76f - p * 152f;
            pen.setColor(withAlpha(SILVER, alpha * edge * 0.34f));
            canvas.drawLine(sx - 6f, 43.2f, sx + 6f, 43.2f, pen);
        }
    }

    private void drawStag(Canvas canvas, double seconds, float alpha) {
        double phase = (seconds / TROT_SECONDS) * Math.PI * 2.0;
        float bounce = bob(seconds);
        float pitch = tilt(seconds);

        // Soft drifting dust puffs trailing behind the rear hooves.
        pen.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 4; i++) {
            float p = drift(seconds, 0.94f, i / 4f);
            float edge = (1f - p) * (float) Math.sin(Math.min(1f, p * 4f) * Math.PI * 0.5f);
            float dx = -46f - p * 50f;
            float dy = 36f - p * 9f;
            pen.setColor(withAlpha(SILVER, alpha * edge * 0.30f));
            canvas.drawCircle(dx, dy, 1.6f + p * 2.5f, pen);
        }

        canvas.save();
        canvas.translate(-4f, -4f + bounce);
        canvas.rotate(pitch, -6f, 0f);

        // Far-side articulated legs (three beetle legs in tripod gait).
        drawLeg(canvas, -36f, 14f, phase + Math.PI, FAR_LEG, alpha, false);
        drawLeg(canvas, -15f, 16f, phase + 0.55, FAR_LEG, alpha, false);
        drawLeg(canvas, 5f, 15f, phase + Math.PI + 0.55, FAR_LEG, alpha, false);

        // Rear elytron tail tip & shadowed underbelly.
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(BODY_DARK, alpha));
        canvas.drawPath(tailTip, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.8f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(tailTip, pen);

        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(BELLY, alpha));
        canvas.drawPath(belly, pen);

        // Main armored beetle torso with gradient & overlapping plate seams.
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(carapace);
        pen.setAlpha(clampAlpha(alpha));
        canvas.drawPath(body, pen);
        pen.setShader(null);

        // Recessed shadow crevices along each carapace plate edge.
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(3.0f);
        pen.setColor(withAlpha(PLATE_SHADOW, alpha * 0.72f));
        canvas.drawPath(plateBack, pen);
        canvas.drawPath(plateMid, pen);
        canvas.drawPath(plateFront, pen);

        // Beveled specular rim highlights beside each plate seam.
        canvas.save();
        canvas.translate(1.8f, 0f);
        pen.setStrokeWidth(1.25f);
        pen.setColor(withAlpha(PLATE_RIM, alpha * 0.58f));
        canvas.drawPath(plateBack, pen);
        canvas.drawPath(plateMid, pen);
        canvas.drawPath(plateFront, pen);
        canvas.restore();

        // Subtle weathered armor grain nicks on the rear dome.
        pen.setStrokeWidth(0.95f);
        pen.setColor(withAlpha(SILVER, alpha * 0.30f));
        canvas.drawLine(-55f, -5f, -50f, -8f, pen);
        canvas.drawLine(-54f, 0f, -49f, -2f, pen);
        canvas.drawLine(-39f, -15f, -34f, -18f, pen);

        // Leather cinch harness strap with brass buckle & rivets across torso.
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(HARNESS, alpha));
        canvas.drawPath(harnessStrap, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.35f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(harnessStrap, pen);
        pen.setStrokeWidth(1.3f);
        pen.setColor(withAlpha(GOLD, alpha * 0.85f));
        canvas.drawRoundRect(-14.5f, -4f, -6.5f, 3.5f, 1.5f, 1.5f, pen);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(GOLD_BRIGHT, alpha * 0.9f));
        canvas.drawCircle(-10.5f, -14f, 1.2f, pen);
        canvas.drawCircle(-7.5f, 10f, 1.2f, pen);

        // Crisp dark outline & top specular sheen on torso.
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(2.15f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(body, pen);
        pen.setStrokeWidth(1.35f);
        pen.setColor(withAlpha(SILVER, alpha * 0.38f));
        canvas.drawArc(-54f, -30f, 22f, 15f, 208f, 108f, false, pen);

        // Fluttering cloak/reins banner streaming behind the saddle.
        float ribbonSway = 3.4f * (float) Math.sin(phase + 0.8);
        scratch.rewind();
        scratch.moveTo(-27f, -31f);
        scratch.cubicTo(-42f, -35f + ribbonSway * 0.4f, -56f, -27f + ribbonSway, -70f, -31f + ribbonSway * 1.2f);
        scratch.lineTo(-65f, -25f + ribbonSway * 1.1f);
        scratch.cubicTo(-52f, -23f + ribbonSway * 0.8f, -39f, -28f + ribbonSway * 0.3f, -26f, -26f);
        scratch.close();
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(CLOAK_FILL, alpha * 0.92f));
        canvas.drawPath(scratch, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.25f);
        pen.setColor(withAlpha(INK, alpha * 0.85f));
        canvas.drawPath(scratch, pen);
        pen.setStrokeWidth(0.95f);
        pen.setColor(withAlpha(CLOAK_TRIM, alpha * 0.55f));
        canvas.drawLine(-29f, -30f, -64f, -29.5f + ribbonSway, pen);

        // Detailed Howdah saddle with brass filigree trim and plush recessed seat.
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(SADDLE_BODY, alpha));
        canvas.drawPath(saddleBack, pen);
        pen.setColor(withAlpha(SADDLE_DARK, alpha));
        canvas.drawPath(saddleSeat, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.8f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(saddleBack, pen);
        pen.setStrokeWidth(1.35f);
        pen.setColor(withAlpha(GOLD, alpha * 0.86f));
        canvas.drawPath(saddleBack, pen);
        diamond(canvas, -8f, -27.5f, 2.4f, withAlpha(GOLD_BRIGHT, alpha * 0.95f));
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(GOLD, alpha * 0.92f));
        canvas.drawCircle(-25f, -39f, 2.1f, pen);
        canvas.drawCircle(8f, -35f, 1.8f, pen);

        // Near-side articulated armored legs.
        drawLeg(canvas, -44f, 14f, phase, NEAR_LEG, alpha, true);
        drawLeg(canvas, -23f, 17f, phase + Math.PI + 0.55, NEAR_LEG, alpha, true);
        drawLeg(canvas, -2f, 16f, phase + 0.55, NEAR_LEG, alpha, true);

        // Layered ruffled chitin neck mantle (two overlapping collars).
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(COLLAR_DARK, alpha));
        canvas.drawPath(mantleBack, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.8f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(mantleBack, pen);

        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(COLLAR_LIGHT, alpha));
        canvas.drawPath(mantleFront, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.75f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(mantleFront, pen);
        pen.setStrokeWidth(1.1f);
        pen.setColor(withAlpha(SILVER, alpha * 0.54f));
        canvas.drawArc(14f, -21f, 34f, 16f, -64f, 128f, false, pen);

        // Swaying miniature Lumafly lantern hanging from the front harness.
        drawLantern(canvas, 14f, 6f, phase, alpha);

        // Head & sculpted faceted stag horns with joyful secondary nod.
        canvas.save();
        canvas.rotate(pitch * 0.65f, 20f, -4f);

        // Far stag horn.
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(FAR_HORN, alpha * 0.95f));
        canvas.drawPath(farHorn, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.7f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(farHorn, pen);
        pen.setStrokeWidth(0.95f);
        pen.setColor(withAlpha(SHELL_BRIGHT, alpha * 0.45f));
        canvas.drawLine(34f, -27f, 43f, -45f, pen);

        // Pale ivory head mask with shaded underside & sculpted brow seam.
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(shell);
        pen.setAlpha(clampAlpha(alpha));
        canvas.drawPath(head, pen);
        pen.setShader(null);

        pen.setColor(withAlpha(SHELL_SHADE, alpha * 0.52f));
        canvas.drawPath(headShade, pen);

        // Warm golden lantern bounce-light along the lower cheek and chin.
        pen.setColor(withAlpha(GOLD, alpha * 0.24f));
        canvas.drawOval(20f, 1f, 44f, 11.5f, pen);

        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(2.15f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(head, pen);

        // Forehead specular highlight, brow seam, and tiny aged mask crack.
        pen.setStrokeWidth(1.25f);
        pen.setColor(withAlpha(0xffffffff, alpha * 0.58f));
        canvas.drawArc(20f, -22f, 54f, 4f, 224f, 88f, false, pen);

        pen.setStrokeWidth(1.05f);
        pen.setColor(withAlpha(HORN_RIDGE, alpha * 0.52f));
        canvas.drawPath(headBrow, pen);
        canvas.drawLine(25f, -20f, 28f, -14f, pen);
        canvas.drawLine(28f, -14f, 26f, -11f, pen);

        // Near stag horn with faceted shadow underside and crisp white ridge highlight.
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(shell);
        pen.setAlpha(clampAlpha(alpha));
        canvas.drawPath(nearHorn, pen);
        pen.setShader(null);

        pen.setColor(withAlpha(HORN_SHADE, alpha * 0.42f));
        canvas.drawPath(nearHornShadow, pen);

        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.95f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(nearHorn, pen);

        pen.setStrokeWidth(1.25f);
        pen.setColor(withAlpha(0xffffffff, alpha * 0.72f));
        canvas.drawPath(hornRidge, pen);

        // Subtle recessed eye socket + warm happy squinting eye + laugh crease.
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(0xff232c45, alpha * 0.14f));
        canvas.drawOval(29.5f, -13.5f, 48.5f, -2.5f, pen);

        pen.setColor(withAlpha(GOLD, alpha * 0.30f));
        canvas.drawOval(37f, -3.2f, 48.5f, 2.8f, pen);

        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(3.15f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(eye, pen);

        pen.setStrokeWidth(1.35f);
        pen.setColor(withAlpha(HORN_RIDGE, alpha * 0.68f));
        canvas.drawLine(32f, -5.5f, 28.8f, -7.4f, pen);
        canvas.drawLine(46.5f, -5.5f, 49.2f, -6.9f, pen);

        // Gentle smile tucked cleanly inside the pale mask contour.
        pen.setStrokeWidth(1.75f);
        pen.setColor(withAlpha(INK, alpha * 0.86f));
        canvas.drawArc(34f, -2.2f, 48.5f, 6.4f, 18f, 126f, false, pen);

        // Subtle lower cheek feeler tufts swaying gently.
        float palpSway = 3.0f * (float) Math.sin(phase + 0.9);
        canvas.save();
        canvas.rotate(palpSway, 24f, 8f);
        pen.setStrokeWidth(1.45f);
        pen.setColor(withAlpha(SILVER, alpha * 0.72f));
        canvas.drawLine(23f, 8.5f, 17f, 12.5f, pen);
        canvas.drawLine(27f, 10.5f, 22f, 15.0f, pen);
        canvas.restore();

        canvas.restore();
        canvas.restore();
    }

    private void drawLantern(Canvas canvas, float anchorX, float anchorY, double phase, float alpha) {
        float swing = -9f + 7.5f * (float) Math.sin(phase - 0.65);
        canvas.save();
        canvas.translate(anchorX, anchorY);
        canvas.rotate(swing);

        // Warm radial Lumafly glow around the lantern bulb.
        canvas.save();
        canvas.translate(0f, 10f);
        pen.setStyle(Paint.Style.FILL);
        pen.setShader(lanternGlow);
        pen.setAlpha(clampAlpha(alpha));
        canvas.drawCircle(0f, 0f, 30f, pen);
        pen.setShader(null);
        canvas.restore();

        // Hanging brass hook chain.
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.1f);
        pen.setColor(withAlpha(GOLD_DEEP, alpha));
        canvas.drawLine(0f, 0f, 0f, 5.5f, pen);

        // Glowing glass globe & bright Lumafly core.
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(GOLD, alpha * 0.94f));
        canvas.drawOval(-4.0f, 6.2f, 4.0f, 14.8f, pen);
        pen.setColor(withAlpha(0xffffffff, alpha * 0.95f));
        canvas.drawCircle(0f, 10.2f, 2.0f, pen);

        // Dark wrought-iron lantern cap, base finial, and vertical cage ribs.
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.25f);
        pen.setColor(withAlpha(INK, alpha * 0.92f));
        canvas.drawOval(-4.0f, 6.2f, 4.0f, 14.8f, pen);
        canvas.drawLine(0f, 6.2f, 0f, 14.8f, pen);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawRoundRect(-4.6f, 4.8f, 4.6f, 6.8f, 1.2f, 1.2f, pen);
        canvas.drawRoundRect(-3.4f, 14.3f, 3.4f, 16.0f, 1f, 1f, pen);

        canvas.restore();
    }

    // Two-segment articulated armored beetle leg (femur + knee joint + curved claw tibia).
    private void drawLeg(Canvas canvas, float hipX, float hipY, double phase, int fill, float alpha, boolean highlight) {
        float swing = (float) Math.sin(phase);
        float lift = Math.max(0f, (float) Math.cos(phase));
        float kneeX = hipX + swing * 6.5f + 4.2f;
        float kneeY = hipY + 10.2f - lift * 3.8f;
        float footX = hipX + swing * 12.2f - 1.8f;
        float footY = hipY + 22.0f - lift * 6.8f;

        // Upper armored femur segment.
        scratch.rewind();
        scratch.moveTo(hipX - 4.4f, hipY - 1f);
        scratch.lineTo(kneeX - 2.6f, kneeY);
        scratch.lineTo(kneeX + 2.8f, kneeY + 0.5f);
        scratch.lineTo(hipX + 4.4f, hipY - 1f);
        scratch.close();
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(fill, alpha));
        canvas.drawPath(scratch, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.55f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(scratch, pen);

        // Tapered curved lower tibia & pointed claw.
        scratch.rewind();
        scratch.moveTo(kneeX - 2.4f, kneeY - 0.5f);
        scratch.quadTo((kneeX + footX) * 0.5f + 2.2f, (kneeY + footY) * 0.5f, footX - 0.8f, footY);
        scratch.lineTo(footX + 1.6f, footY - 0.8f);
        scratch.quadTo((kneeX + footX) * 0.5f + 4.2f, (kneeY + footY) * 0.5f, kneeX + 2.6f, kneeY + 0.5f);
        scratch.close();
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(fill, alpha));
        canvas.drawPath(scratch, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.5f);
        pen.setColor(withAlpha(INK, alpha));
        canvas.drawPath(scratch, pen);

        if (highlight) {
            pen.setStyle(Paint.Style.FILL);
            pen.setColor(withAlpha(LEG_HIGHLIGHT, alpha * 0.65f));
            canvas.drawCircle(kneeX + 0.6f, kneeY, 1.5f, pen);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.0f);
            pen.setColor(withAlpha(LEG_HIGHLIGHT, alpha * 0.45f));
            canvas.drawLine(hipX + 1.6f, hipY + 1.8f, kneeX + 1.2f, kneeY - 0.8f, pen);
        }
    }

    private void drawDividerAndCaption(Canvas canvas, double seconds, float alpha) {
        float y = 70f;
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(0.95f);
        pen.setColor(withAlpha(RIM, alpha * 0.68f));
        canvas.drawLine(-116f, y, -22f, y, pen);
        canvas.drawLine(22f, y, 116f, y, pen);

        // Delicate filigree end-scrolls on the divider.
        for (int side : new int[]{-1, 1}) {
            float ex = side * 116f;
            canvas.drawArc(ex - 6f, y - 5f, ex + 6f, y + 5f, side < 0 ? 110f : -70f, 140f, false, pen);
        }

        diamond(canvas, -116f, y, 2.3f, withAlpha(RIM, alpha * 0.72f));
        diamond(canvas, 116f, y, 2.3f, withAlpha(RIM, alpha * 0.72f));
        diamond(canvas, -17f, y, 1.9f, withAlpha(GOLD, alpha * 0.75f));
        diamond(canvas, 17f, y, 1.9f, withAlpha(GOLD, alpha * 0.75f));

        // Concentric soft gold bell chime ripples.
        float pulse = bellPulse(seconds);
        float chimeAlpha = (1f - pulse) * (1f - pulse) * 0.44f * alpha;
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.1f);
        pen.setColor(withAlpha(GOLD, chimeAlpha));
        canvas.drawCircle(0f, y - 1f, 8.5f + pulse * 15f, pen);
        if (pulse > 0.22f) {
            float p2 = (pulse - 0.22f) / 0.78f;
            pen.setColor(withAlpha(GOLD, (1f - p2) * (1f - p2) * 0.22f * alpha));
            canvas.drawCircle(0f, y - 1f, 8.5f + p2 * 11f, pen);
        }

        // Detailed Stag Station bell with specular dome sheen, rim lip, and swaying clapper.
        canvas.save();
        canvas.translate(0f, y - 0.5f);
        canvas.rotate(tilt(seconds) * 1.25f, 0f, -8f);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.4f);
        pen.setColor(withAlpha(GOLD_DEEP, alpha * 0.9f));
        canvas.drawCircle(0f, -9.2f, 1.6f, pen);

        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(GOLD, alpha * 0.95f));
        canvas.drawPath(bell, pen);
        pen.setColor(withAlpha(GOLD_BRIGHT, alpha * 0.72f));
        canvas.drawOval(-4.2f, -5.6f, -1.0f, 1.4f, pen);
        pen.setColor(withAlpha(GOLD_DEEP, alpha * 0.92f));
        canvas.drawCircle(0f, 6.2f, 2.0f, pen);

        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.15f);
        pen.setColor(withAlpha(INK, alpha * 0.80f));
        canvas.drawPath(bell, pen);
        canvas.drawLine(-7.6f, 2.6f, 7.6f, 2.6f, pen);
        canvas.restore();

        pen.setStyle(Paint.Style.FILL);
        pen.setColor(withAlpha(MUTED, alpha * 0.94f));
        pen.setTextSize(15f);
        canvas.drawText("Travelling the Stagways", 0f, 100f, pen);
    }

    private void diamond(Canvas canvas, float x, float y, float r, int color) {
        scratch.rewind();
        scratch.moveTo(x, y - r);
        scratch.lineTo(x + r, y);
        scratch.lineTo(x, y + r);
        scratch.lineTo(x - r, y);
        scratch.close();
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(color);
        canvas.drawPath(scratch, pen);
    }

    private void spark(Canvas canvas, float x, float y, float r, int color) {
        scratch.rewind();
        scratch.moveTo(x, y - r * 1.45f);
        scratch.lineTo(x + r * 0.4f, y - r * 0.4f);
        scratch.lineTo(x + r * 1.45f, y);
        scratch.lineTo(x + r * 0.4f, y + r * 0.4f);
        scratch.lineTo(x, y + r * 1.45f);
        scratch.lineTo(x - r * 0.4f, y + r * 0.4f);
        scratch.lineTo(x - r * 1.45f, y);
        scratch.lineTo(x - r * 0.4f, y - r * 0.4f);
        scratch.close();
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(color);
        canvas.drawPath(scratch, pen);
    }

    private static int clampAlpha(float alpha) {
        return Math.max(0, Math.min(255, Math.round(alpha * 255f)));
    }

    private static int withAlpha(int color, float alpha) {
        return (clampAlpha(alpha) << 24) | (color & 0x00ffffff);
    }
}
