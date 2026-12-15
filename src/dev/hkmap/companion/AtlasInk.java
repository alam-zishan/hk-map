package dev.hkmap.companion;

import java.util.Arrays;
import java.util.BitSet;

/** Separate the disconnected Quick Map lettering and arrows from the room artwork.
 * Only used on a scratch copy for World. Never modify an area's source PNG. */
final class AtlasInk {
    // Each queue entry is one horizontal run, [start, end). Retain the runs
    // until we know whether the whole connected shape should be erased.
    private int[] runs = new int[4096];
    private int tail;
    private final BitSet pending;
    final int[] pixels;

    AtlasInk(int capacity) {
        pending = new BitSet(capacity);
        pixels = new int[capacity];
    }

    record Crop(int left, int top, int right, int bottom) {}

    Crop clean(int width, int height) {
        int size = width * height;
        int left = width, top = height, right = 0, bottom = 0;
        // Text on the 1080p captures includes a diffuse, low-alpha shadow.
        pending.clear();
        for (int i = 0; i < size; ++i) {
            if ((pixels[i] >>> 24) < 80) pixels[i] = 0;
            else pending.set(i);
        }
        for (int i = pending.nextSetBit(0); i >= 0; i = pending.nextSetBit(i + 1)) {
            tail = 0;
            addRun(i, width);
            int x0 = width, y0 = height, x1 = 0, y1 = 0, fill = 0, white = 0;
            for (int head = 0; head < tail; head += 2) {
                int start = runs[head], end = runs[head + 1], y = start / width;
                int row = y * width;
                x0 = Math.min(start - row, x0);
                x1 = Math.max(end - row - 1, x1);
                y0 = Math.min(y, y0);
                y1 = Math.max(y, y1);
                // Retain small detached rooms and pins with a dense, dark interior.
                for (int j = start; j < end; ++j) {
                    int p = pixels[j];
                    if ((p & 0xffffff) == 0xffffff) ++white;
                    if ((p >>> 24) >= 200 && (p & 0x00808080) == 0) ++fill;
                }
                // Include diagonals, but never wrap from one row to the next.
                int a = Math.max(row, start - 1), b = Math.min(row + width, end + 1);
                if (y > 0) findRuns(a - width, b - width, width);
                if (y + 1 < height) findRuns(a + width, b + width, width);
            }
            if (Math.max(x1 - x0, y1 - y0) < 120 && (fill < 70 || white > 0 && fill < 1000)) {
                for (int j = 0; j < tail; j += 2) Arrays.fill(pixels, runs[j], runs[j + 1], 0);
            } else {
                left = Math.min(left, x0);
                right = Math.max(right, x1 + 1);
                top = Math.min(top, y0);
                bottom = Math.max(bottom, y1 + 1);
            }
        }
        return right > left && bottom > top ? new Crop(left, top, right, bottom) : null;
    }

    private void findRuns(int start, int end, int width) {
        for (int i = start; i < end; ++i) {
            if (pending.get(i)) addRun(i, width);
        }
    }

    private void addRun(int index, int width) {
        int row = index / width * width;
        int start = Math.max(row, pending.previousClearBit(index) + 1);
        int end = Math.min(row + width, pending.nextClearBit(index));
        pending.clear(start, end);
        if (tail == runs.length) runs = Arrays.copyOf(runs, tail * 2);
        runs[tail++] = start;
        runs[tail++] = end;
    }
}
