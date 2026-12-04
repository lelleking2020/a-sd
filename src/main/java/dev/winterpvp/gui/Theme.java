package dev.winterpvp.gui;

import dev.winterpvp.modules.SettingsModules;

public final class Theme {
    public static final String[] NAMES = {"Ice", "Aurora", "Frost", "Candy", "Gold", "Snow", "Coral"};
    public static final int[] PALETTE = {
            0xFF7DD3FC, 0xFF5EEAD4, 0xFFA5B4FC, 0xFFF9A8D4, 0xFFFDE68A, 0xFFFFFFFF, 0xFFFCA5A5
    };

    public static final int PANEL = 0xFF111A2C, SIDEBAR = 0xFF0C1423, CARD = 0xFF172238, CARD_HOVER = 0xFF1D2B47;
    public static final int TEXT = 0xFFEAF4FF, SUB = 0xFF8FA6C4, OFF = 0xFF334363;

    private Theme() { }

    public static int paletteIndex(int c) {
        for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i] == c) return i;
        return 0;
    }

    public static String paletteName(int c) { return NAMES[paletteIndex(c)]; }

    public static int accent() {
        return SettingsModules.THEME == null ? PALETTE[0] : SettingsModules.THEME.accent.get();
    }
}
