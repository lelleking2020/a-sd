package dev.winterpvp.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class Draw {
    private Draw() { }

    public static Font font() { return Minecraft.getInstance().font; }
    public static int width(String s) { return font().width(s); }

    public static void text(GuiGraphics g, String s, int x, int y, int color, boolean shadow) {
        g.drawString(font(), s, x, y, color, shadow);
    }
    public static void text(GuiGraphics g, String s, int x, int y, int color) { text(g, s, x, y, color, true); }
    public static void centered(GuiGraphics g, String s, int cx, int y, int color) { text(g, s, cx - width(s) / 2, y, color, true); }
    public static void right(GuiGraphics g, String s, int rx, int y, int color) { text(g, s, rx - width(s), y, color, true); }
    public static void rect(GuiGraphics g, int x, int y, int w, int h, int c) { g.fill(x, y, x + w, y + h, c); }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int c) {
        if (r <= 0 || w < 2 * r || h < 2 * r) { rect(g, x, y, w, h, c); return; }
        g.fill(x + r, y, x + w - r, y + h, c);
        g.fill(x, y + r, x + r, y + h - r, c);
        g.fill(x + w - r, y + r, x + w, y + h - r, c);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int cut = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(x + cut, y + i, x + r, y + i + 1, c);
            g.fill(x + w - r, y + i, x + w - cut, y + i + 1, c);
            g.fill(x + cut, y + h - 1 - i, x + r, y + h - i, c);
            g.fill(x + w - r, y + h - 1 - i, x + w - cut, y + h - i, c);
        }
    }

    public static int alpha(int color, int a) { return (Math.max(0, Math.min(255, a)) << 24) | (color & 0xFFFFFF); }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    public static String trim(String s, int max) {
        if (width(s) <= max) return s;
        while (s.length() > 1 && width(s + "..") > max) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    /** 22x10 animated switch. t = 0 (off) .. 1 (on). */
    public static void toggle(GuiGraphics g, int x, int y, float t) {
        rounded(g, x, y, 22, 10, 5, mix(Theme.OFF, Theme.accent(), t));
        rounded(g, x + 1 + Math.round(t * 12), y + 1, 8, 8, 4, 0xFFFFFFFF);
    }

    public static void chevron(GuiGraphics g, int x, int y, boolean open, int color) {
        for (int i = 0; i < 4; i++) {
            if (open) g.fill(x + i, y + i, x + 7 - i, y + i + 1, color);
            else g.fill(x + i, y + i, x + i + 1, y + 7 - i, color);
        }
    }

    public static void snowflake(GuiGraphics g, int cx, int cy, int r, int color) {
        g.fill(cx - r, cy, cx + r + 1, cy + 1, color);
        g.fill(cx, cy - r, cx + 1, cy + r + 1, color);
        for (int i = -r + 1; i < r; i++) {
            g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, color);
            g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, color);
        }
    }

    public static void vignette(GuiGraphics g, int w, int h, int thick, int rgb, float strength) {
        int step = 3;
        for (int i = 0; i < thick; i += step) {
            float f = 1f - (float) i / thick;
            int a = (int) (255 * strength * f * f);
            if (a <= 0) continue;
            int c = alpha(rgb, a);
            g.fill(0, i, w, i + step, c);
            g.fill(0, h - i - step, w, h - i, c);
            g.fill(i, i + step, i + step, h - i - step, c);
            g.fill(w - i - step, i + step, w - i, h - i - step, c);
        }
    }
}
