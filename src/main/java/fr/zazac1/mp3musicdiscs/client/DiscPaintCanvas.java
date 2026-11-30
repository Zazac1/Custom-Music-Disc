package fr.zazac1.mp3musicdiscs.client;

import fr.zazac1.mp3musicdiscs.DiscPixels;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/** One undo entry per stroke, including drags that move outside the canvas. */
final class DiscPaintCanvas {
    enum Tool {
        PENCIL,
        ERASER,
        FILL,
        PICKER
    }

    private int[] pixels;
    private int[] stroke;
    private int lastX = -1, lastY = -1;
    private final Deque<int[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

    DiscPaintCanvas(int[] pixels) {
        if (!DiscPixels.valid(pixels)) throw new IllegalArgumentException("A disc has 256 pixels");
        this.pixels = pixels.clone();
    }

    int[] copy() {
        return pixels.clone();
    }

    int colour(int x, int y) {
        return pixels[y * DiscPixels.SIZE + x];
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    void begin() {
        end();
        stroke = pixels.clone();
        lastX = lastY = -1;
    }

    void disconnect() {
        lastX = lastY = -1;
    }

    void draw(int x, int y, int colour, int size) {
        if (!inside(x, y)) {
            disconnect();
            return;
        }
        if (stroke == null) begin();
        if (lastX < 0) dab(x, y, colour, size);
        else {
            int steps = Math.max(Math.abs(x - lastX), Math.abs(y - lastY));
            for (int i = 0; i <= steps; i++) {
                int px = steps == 0 ? x : Math.round(lastX + (x - lastX) * i / (float) steps);
                int py = steps == 0 ? y : Math.round(lastY + (y - lastY) * i / (float) steps);
                dab(px, py, colour, size);
            }
        }
        lastX = x;
        lastY = y;
    }

    private void dab(int x, int y, int colour, int size) {
        for (int py = y - (size - 1) / 2; py <= y + size / 2; py++)
            for (int px = x - (size - 1) / 2; px <= x + size / 2; px++)
                if (inside(px, py))
                    pixels[py * DiscPixels.SIZE + px] = DiscPixels.opaqueOrClear(colour);
    }

    void fill(int x, int y, int colour) {
        if (!inside(x, y)) return;
        begin();
        int original = colour(x, y), next = DiscPixels.opaqueOrClear(colour);
        if (original != next) {
            Deque<Integer> pending = new ArrayDeque<>();
            pending.add(y * 16 + x);
            while (!pending.isEmpty()) {
                int i = pending.removeFirst();
                if (pixels[i] != original) continue;
                pixels[i] = next;
                if (i % 16 > 0) pending.add(i - 1);
                if (i % 16 < 15) pending.add(i + 1);
                if (i >= 16) pending.add(i - 16);
                if (i < 240) pending.add(i + 16);
            }
        }
        end();
    }

    void replace(int[] next) {
        begin();
        pixels = next.clone();
        end();
    }

    void end() {
        if (stroke != null && !Arrays.equals(stroke, pixels)) {
            undo.addLast(stroke);
            if (undo.size() > 100) undo.removeFirst();
            redo.clear();
        }
        stroke = null;
        disconnect();
    }

    void undo() {
        end();
        if (canUndo()) {
            redo.addLast(pixels);
            pixels = undo.removeLast();
        }
    }

    void redo() {
        end();
        if (canRedo()) {
            undo.addLast(pixels);
            pixels = redo.removeLast();
        }
    }

    private static boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < 16 && y < 16;
    }
}
