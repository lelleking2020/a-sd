package dev.winterpvp;

import dev.winterpvp.gui.Draw;
import dev.winterpvp.gui.Theme;
import dev.winterpvp.module.Mod;
import dev.winterpvp.modules.SettingsModules;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Toast notifications that slide in from the right. */
public final class Notifications {
    private record Note(String title, String body, int color, long born) { }

    private static final List<Note> NOTES = new ArrayList<>();
    public static boolean mute;

    private Notifications() { }

    private static boolean enabled() {
        return !mute && SettingsModules.EFFECTS != null && SettingsModules.EFFECTS.notifications.get();
    }

    public static void toggled(Mod m, boolean on) {
        if (!enabled()) return;
        push(m.name, on ? "Enabled" : "Disabled", on ? 0xFF4ADE80 : 0xFFF87171);
    }

    public static void info(String title, String body) { push(title, body, Theme.accent()); }

    public static void push(String title, String body, int color) {
        synchronized (NOTES) {
            NOTES.add(new Note(title, body, color, System.currentTimeMillis()));
            if (NOTES.size() > 6) NOTES.remove(0);
        }
    }

    public static void render(GuiGraphics g, int w, int h) {
        long now = System.currentTimeMillis();
        int y = 8;
        synchronized (NOTES) {
            NOTES.removeIf(n -> now - n.born > 3200);
            for (Note n : NOTES) {
                long age = now - n.born;
                float in = Math.min(1f, age / 250f);
                float out = age > 2900 ? 1f - (age - 2900) / 300f : 1f;
                float e = 1f - (1f - in) * (1f - in) * (1f - in);
                int bw = Math.max(110, Math.max(Draw.width(n.title), Draw.width(n.body)) + 24), bh = 28;
                int x = w - 8 - Math.round(bw * e);
                float prev = Draw.fade;
                Draw.fade = Math.max(0f, out);
                Draw.shadow(g, x, y, bw, bh, 5, 0.6f);
                Draw.rounded(g, x, y, bw, bh, 5, 0xF0181820);
                Draw.rounded(g, x, y + 5, 3, bh - 10, 1, n.color);
                Draw.text(g, n.title, x + 11, y + 5, Theme.TEXT);
                Draw.text(g, n.body, x + 11, y + 16, Theme.SUB);
                Draw.fade = prev;
                y += bh + 5;
            }
        }
    }
}
