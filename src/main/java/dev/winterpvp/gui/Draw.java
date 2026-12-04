package dev.winterpvp.gui;

import dev.winterpvp.modules.SettingsModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class Draw {
    /** Global alpha multiplier (used for fade in / out). */
    public static float fade = 1f;
    /** Region the accent gradient spans (set by the menu each frame). */
    public static int gx, gy, gw = 1, gh = 1;

    private Draw() { }

    public static int fa(int c) {
        if (fade >= 0.999f) return c;
        int a = Math.round(((c >>> 24) & 255) * Math.max(0f, fade));
        return (a << 24) | (c & 0xFFFFFF);
    }

    public static Font font() { return Minecraft.getInstance().font; }
    public static int width(String s) { return font().width(s); }

    public static void text(GuiGraphics g, String s, int x, int y, int color, boolean shadow) {
        g.drawString(font(), s, x, y, fa(color), shadow);
    }
    public static void text(GuiGraphics g, String s, int x, int y, int color) { text(g, s, x, y, color, true); }
    public static void centered(GuiGraphics g, String s, int cx, int y, int color) { text(g, s, cx - width(s) / 2, y, color, true); }
    public static void right(GuiGraphics g, String s, int rx, int y, int color) { text(g, s, rx - width(s), y, color, true); }

    public static void textScaled(GuiGraphics g, String s, int x, int y, int color, float scale, boolean shadow) {
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate((float) x, (float) y);
            pose.scale(scale, scale);
            g.drawString(font(), s, 0, 0, fa(color), shadow);
        } finally {
            pose.popMatrix();
        }
    }

    public static void rect(GuiGraphics g, int x, int y, int w, int h, int c) { g.fill(x, y, x + w, y + h, fa(c)); }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        int c = fa(color);
        if (r <= 0 || w < 2 * r || h < 2 * r) { g.fill(x, y, x + w, y + h, c); return; }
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

    public static void vgradient(GuiGraphics g, int x, int y, int w, int h, int top, int bottom) {
        g.fillGradient(x, y, x + w, y + h, fa(top), fa(bottom));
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

    // ----------------------------------------------------------- gradient helpers
    public static int gradColor(int sx, int sy) {
        float tx = (sx - gx) / (float) Math.max(1, gw), ty = (sy - gy) / (float) Math.max(1, gh);
        String dir = SettingsModules.STUDIO == null ? "Horizontal" : SettingsModules.STUDIO.direction.get();
        float t = switch (dir) {
            case "Vertical" -> ty;
            case "Diagonal" -> (tx + ty) / 2f;
            default -> tx;
        };
        return Theme.accentAt(t);
    }

    /** Fills a rectangle with the accent gradient. */
    public static void accentFill(GuiGraphics g, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        if (h > w) {
            for (int j = 0; j < h; j += 2) g.fill(x, y + j, x + w, y + Math.min(j + 2, h), fa(gradColor(x, y + j)));
        } else {
            for (int i = 0; i < w; i += 2) g.fill(x + i, y, x + Math.min(i + 2, w), y + h, fa(gradColor(x + i, y)));
        }
    }

    public static void shadow(GuiGraphics g, int x, int y, int w, int h, int r, float intensity) {
        if (intensity <= 0f) return;
        for (int i = 6; i >= 1; i--) {
            int a = (int) (intensity * 15 * (7 - i) / 6f);
            rounded(g, x - i, y - i + 2, w + 2 * i, h + 2 * i, r + i, alpha(0x000000, a));
        }
    }

    public static void glow(GuiGraphics g, int x, int y, int w, int h, int r, float intensity, int color) {
        if (intensity <= 0f) return;
        for (int i = 5; i >= 1; i--) {
            int a = (int) (intensity * 22 * (6 - i) / 5f);
            rounded(g, x - i, y - i, w + 2 * i, h + 2 * i, r + i, alpha(color, a));
        }
    }

    /** 22x10 animated switch. t = 0 (off) .. 1 (on). */
    public static void toggle(GuiGraphics g, int x, int y, float t) {
        rounded(g, x, y, 22, 10, 5, mix(Theme.OFF, gradColor(x + 11, y + 5), t));
        rounded(g, x + 1 + Math.round(t * 12), y + 1, 8, 8, 4, 0xFFFFFFFF);
    }

    public static void chevron(GuiGraphics g, int x, int y, boolean open, int color) {
        for (int i = 0; i < 4; i++) {
            if (open) rect(g, x + i, y + i, 7 - 2 * i, 1, color);
            else rect(g, x + i, y + i, 1, 7 - 2 * i, color);
        }
    }

    public static void star(GuiGraphics g, int x, int y, int color) {
        rect(g, x + 2, y, 1, 1, color);
        rect(g, x + 1, y + 1, 3, 1, color);
        rect(g, x, y + 2, 5, 1, color);
        rect(g, x + 1, y + 3, 3, 1, color);
        rect(g, x + 1, y + 4, 1, 1, color);
        rect(g, x + 3, y + 4, 1, 1, color);
    }

    public static void snowflake(GuiGraphics g, int cx, int cy, int r, int color) {
        rect(g, cx - r, cy, 2 * r + 1, 1, color);
        rect(g, cx, cy - r, 1, 2 * r + 1, color);
        for (int i = -r + 1; i < r; i++) {
            rect(g, cx + i, cy + i, 1, 1, color);
            rect(g, cx + i, cy - i, 1, 1, color);
        }
    }

    public static void iconBadge(GuiGraphics g, int cx, int cy, int r, String letter, int color) {
        rounded(g, cx - r, cy - r, 2 * r, 2 * r, r, alpha(color, 0x38));
        text(g, letter, cx - width(letter) / 2 + 1, cy - 4, color, false);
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
