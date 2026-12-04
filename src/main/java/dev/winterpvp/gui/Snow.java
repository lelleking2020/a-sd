package dev.winterpvp.gui;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

public final class Snow {
    private float[] x = new float[0], y, speed, size, phase;
    private int n = -1;
    private long last = System.nanoTime();
    private final Random r = new Random(7);

    private void init(int count, int w, int h) {
        n = count;
        x = new float[n]; y = new float[n]; speed = new float[n]; size = new float[n]; phase = new float[n];
        for (int i = 0; i < n; i++) spawn(i, w, h, true);
    }

    private void spawn(int i, int w, int h, boolean anywhere) {
        x[i] = r.nextFloat() * w;
        y[i] = anywhere ? r.nextFloat() * h : -4;
        speed[i] = 0.6f + r.nextFloat() * 1.2f;
        size[i] = 1 + r.nextInt(3);
        phase[i] = r.nextFloat() * 6.28f;
    }

    public void render(GuiGraphics g, int w, int h, int count, float spd, int color) {
        if (count != n) init(count, w, h);
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        for (int i = 0; i < n; i++) {
            y[i] += speed[i] * spd * dt * 35f;
            x[i] += (float) Math.sin(phase[i] + y[i] * 0.04f) * dt * 14f;
            if (y[i] > h) spawn(i, w, h, false);
            if (x[i] < 0) x[i] += w;
            if (x[i] > w) x[i] -= w;
            int s = (int) size[i];
            int a = (int) (70 + size[i] * 45);
            g.fill((int) x[i], (int) y[i], (int) x[i] + s, (int) y[i] + s, Draw.alpha(color, a));
        }
    }
}
