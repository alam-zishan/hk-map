package dev.hkmap.companion;

/** Separate the disconnected Quick Map lettering and arrows from the room artwork.
 * Only used on a scratch copy for World. Never modify an area's source PNG. */
final class AtlasInk {
    private final int[] queue;
    private final boolean[] visited;
    final int[] pixels;

    AtlasInk(int capacity) {
        queue = new int[capacity];
        visited = new boolean[capacity];
        pixels = new int[capacity];
    }

    record Crop(int left, int top, int right, int bottom) {}

    Crop clean(int width, int height) {
        int size = width * height;
        java.util.Arrays.fill(visited, 0, size, false);
        int left = width, top = height, right = 0, bottom = 0;
        // Text on the 1080p captures includes a diffuse, low-alpha shadow.
        for (int i = 0; i < size; ++i) {
            if ((pixels[i] >>> 24) < 80) pixels[i] = 0;
        }
        for (int i = 0; i < size; ++i) {
            if (pixels[i] == 0 || visited[i]) continue;
            queue[0] = i;
            visited[i] = true;
            int count = 1, x0 = width, y0 = height, x1 = 0, y1 = 0, fill = 0, white = 0;
            for (int head = 0; head < count; ++head) {
                int index = queue[head], x = index % width, y = index / width;
                x0 = Math.min(x, x0);
                x1 = Math.max(x, x1);
                y0 = Math.min(y, y0);
                y1 = Math.max(y, y1);
                // Retain small detached rooms and pins with a dense, dark interior.
                int p = pixels[index];
                if ((p & 0xffffff) == 0xffffff) ++white;
                if ((p >>> 24) >= 200 && (p & 0x00808080) == 0) ++fill;
                for (int yy = Math.max(0, y - 1); yy <= Math.min(height - 1, y + 1); ++yy) {
                    for (int xx = Math.max(0, x - 1); xx <= Math.min(width - 1, x + 1); ++xx) {
                        int n = yy * width + xx;
                        if (!visited[n] && pixels[n] != 0) {
                            visited[n] = true;
                            queue[count++] = n;
                        }
                    }
                }
            }
            if (Math.max(x1 - x0, y1 - y0) < 120 && (fill < 70 || white > 0 && fill < 1000)) {
                for (int j = 0; j < count; ++j) pixels[queue[j]] = 0;
            } else {
                left = Math.min(left, x0);
                right = Math.max(right, x1 + 1);
                top = Math.min(top, y0);
                bottom = Math.max(bottom, y1 + 1);
            }
        }
        return right > left && bottom > top ? new Crop(left, top, right, bottom) : null;
    }
}
