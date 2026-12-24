package dev.hkmap.companion;

/** Pure animation math and bounds checks for the Stagways crest. */
public final class StagInkTest {
    public static void main(String[] args) {
        require(StagInk.fade(-1.0) == 0f, "Negative time stays transparent");
        require(StagInk.fade(0.0) == 0f, "Fade starts at zero");
        float midFade = StagInk.fade(0.14);
        require(midFade > 0.4f && midFade < 0.6f, "Midpoint fade eases smoothly");
        require(StagInk.fade(0.5) == 1f && StagInk.fade(5.0) == 1f, "Fade settles at full opacity");
        require(StagInk.fade(Double.NaN) == 0f, "Non-finite time does not fail");

        float minBob = Float.POSITIVE_INFINITY, maxBob = Float.NEGATIVE_INFINITY;
        float minTilt = Float.POSITIVE_INFINITY, maxTilt = Float.NEGATIVE_INFINITY;
        for (int i = 0; i <= 200; i++) {
            double t = i * 0.025;
            float bob = StagInk.bob(t);
            float tilt = StagInk.tilt(t);
            float drift = StagInk.drift(t, 0.35f, 0.4f);
            float pulse = StagInk.bellPulse(t);
            require(Float.isFinite(bob) && Math.abs(bob) <= 5f, "Trotting bounce stays subtle");
            require(Float.isFinite(tilt) && Math.abs(tilt) <= 2.5f, "Head tilt stays gentle");
            require(drift >= 0f && drift < 1f, "Tunnel drift stays normalized");
            require(pulse >= 0f && pulse < 1f, "Bell pulse stays normalized");
            minBob = Math.min(minBob, bob);
            maxBob = Math.max(maxBob, bob);
            minTilt = Math.min(minTilt, tilt);
            maxTilt = Math.max(maxTilt, tilt);
        }
        require(maxBob - minBob > 5f, "Trotting bounce moves noticeably");
        require(maxTilt - minTilt > 3.5f, "Head tilt sways across the cycle");
        require(Math.abs(StagInk.bob(0.0) - StagInk.bob(0.78)) < 0.001f, "Bounce loops seamlessly");
        require(Math.abs(StagInk.tilt(0.0) - StagInk.tilt(0.78)) < 0.001f, "Tilt loops seamlessly");
        System.out.println("Stagways animation math checks passed.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
