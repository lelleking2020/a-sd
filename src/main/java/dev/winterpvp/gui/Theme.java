package dev.winterpvp.gui;

import dev.winterpvp.modules.SettingsModules;

public final class Theme {
    /** Colors offered by simple color pickers on HUD widgets. */
    public static final String[] NAMES = {"Ice", "Aurora", "Frost", "Candy", "Gold", "Snow", "Coral"};
    public static final int[] PALETTE = {
            0xFF7DD3FC, 0xFF5EEAD4, 0xFFA5B4FC, 0xFFF9A8D4, 0xFFFDE68A, 0xFFFFFFFF, 0xFFFCA5A5
    };

    public record Preset(String name, int a1, int a2, String tone) { }

    public static final Preset[] PRESETS = {
            new Preset("Frostveil", 0xA855F7, 0x6366F1, "Charcoal"),
            new Preset("Aurora", 0x2DD4BF, 0x22C55E, "Slate"),
            new Preset("Midnight", 0x60A5FA, 0x818CF8, "Slate"),
            new Preset("Crimson", 0xF43F5E, 0xF97316, "Black"),
            new Preset("Sakura", 0xF472B6, 0xC084FC, "Plum"),
            new Preset("Mono", 0xE4E4E7, 0x71717A, "Charcoal"),
    };

    public static final int TEXT = 0xFFF2F2F7, SUB = 0xFF9B9BB0, OFF = 0xFF3A3A46;

    private Theme() { }

    public static int paletteIndex(int c) {
        for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i] == c) return i;
        return 0;
    }

    public static String paletteName(int c) { return NAMES[paletteIndex(c)]; }

    // ----------------------------------------------------------- accents / gradients
    private static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }

    /** Gradient sample, t in 0..1 along the gradient (animated if enabled). */
    public static int accentAt(float t) {
        var s = SettingsModules.STUDIO;
        if (s == null) return PALETTE[0];
        t = clamp01(t);
        if (s.animated.get()) {
            float v = (t + (System.currentTimeMillis() % 100000L) / 1000f * 0.12f * s.speed.f()) % 1f;
            t = 1f - Math.abs(2f * v - 1f);
        }
        int c = Draw.mix(s.color1(), s.color2(), t * s.intensity.f());
        return Draw.alpha(c, Math.round(255 * s.transparency.f()));
    }

    public static int accent() { return accentAt(0f); }

    // ----------------------------------------------------------- panel tones
    private static int base() {
        var s = SettingsModules.STUDIO;
        String tone = s == null ? "Charcoal" : s.tone.get();
        return switch (tone) {
            case "Slate" -> 0x151B26;
            case "Black" -> 0x0A0A0D;
            case "Plum" -> 0x1A1422;
            default -> 0x17171C;
        };
    }

    private static int shade(int rgb, int d) {
        int r = Math.max(0, Math.min(255, (rgb >> 16 & 255) + d));
        int g = Math.max(0, Math.min(255, (rgb >> 8 & 255) + d));
        int b = Math.max(0, Math.min(255, (rgb & 255) + d));
        return (r << 16) | (g << 8) | b;
    }

    private static int opacity() {
        var l = SettingsModules.LAYOUT;
        return l == null ? 250 : Math.round(255 * l.opacity.f());
    }

    public static int panel() { return Draw.alpha(base(), opacity()); }
    public static int sidebar() { return Draw.alpha(shade(base(), -6), opacity()); }
    public static int card() { return Draw.alpha(shade(base(), 11), Math.min(255, opacity() + 6)); }
    public static int cardHover() { return Draw.alpha(shade(base(), 22), Math.min(255, opacity() + 6)); }
}
