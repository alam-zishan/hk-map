package dev.hkmap.companion;

import java.util.Arrays;

public final class AtlasInkTest {
    public static void main(String[] args) {
        AtlasInk ink = new AtlasInk(128 * 128);

        // A run ending at the right edge must not reach the next row's left edge.
        Arrays.fill(ink.pixels, 8, 129, 0xffffffff);
        require(ink.clean(128, 2) == null, "Do not join across row boundaries");
        require(ink.pixels[127] == 0 && ink.pixels[128] == 0, "Remove both short runs");

        // Single pixels touching only at corners form one shape. This many
        // runs exercises queue growth and both left and right edge clipping.
        for (int y = 0; y < 128; y++) {
            for (int x = y % 2; x < 128; x += 2) ink.pixels[y * 128 + x] = 0x50ffffff;
        }
        int[] expected = ink.pixels.clone();
        require(new AtlasInk.Crop(0, 0, 128, 128).equals(ink.clean(128, 128)),
                "Keep connected diagonals at the alpha cutoff");
        require(Arrays.equals(ink.pixels, expected), "Keep every original color");

        // A smaller capture can reuse the same scratch space.
        Arrays.fill(ink.pixels, 0, 100 * 4, 0);
        Arrays.fill(ink.pixels, 0, 69, 0xc8000000);
        Arrays.fill(ink.pixels, 300, 370, 0xc8000000);
        ink.pixels[370] = 0x4fffffff;
        require(new AtlasInk.Crop(0, 3, 70, 4).equals(ink.clean(100, 4)), "Retain a pin with 70 dark pixels");
        require(ink.pixels[68] == 0 && ink.pixels[369] == 0xc8000000 && ink.pixels[370] == 0,
                "Discard the smaller pin and the low-alpha shadow");
        ink.pixels[370] = 0xffffffff;
        require(ink.clean(100, 4) == null, "Suppress a small shape attached to white lettering");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
