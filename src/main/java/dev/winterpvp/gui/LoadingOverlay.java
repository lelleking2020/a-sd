package dev.winterpvp.gui;

import dev.winterpvp.Brand;
import dev.winterpvp.modules.SettingsModules;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Branded animated loading screen drawn over the vanilla world-loading screens. */
public final class LoadingOverlay {
    private static final Snow SNOW = new Snow();
    private static long shownAt;

    private LoadingOverlay() { }

    private static boolean isLoading(Screen s) {
        String n = s.getClass().getSimpleName();
        return n.contains("LevelLoading") || n.contains("ReceivingLevel");
    }

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!isLoading(screen)) return;
            if (System.currentTimeMillis() - shownAt > 2000) shownAt = System.currentTimeMillis();
            ScreenEvents.afterRender(screen).register((s, g, mx, my, dt) -> render(g, s));
        });
    }

    private static void render(GuiGraphics g, Screen s) {
        if (!SettingsModules.EFFECTS.loadingScreen.get()) return;
        int w = s.width, h = s.height;
        float t = (System.currentTimeMillis() - shownAt) / 1000f;
        try {
            Draw.fade = Math.min(1f, t / 0.25f);
            Draw.gx = 0; Draw.gy = 0; Draw.gw = w; Draw.gh = h;
            Draw.vgradient(g, 0, 0, w, h, 0xFF0B0B10, 0xFF17131F);
            SNOW.render(g, w, h, 110, 1f, 0xFFFFFFFF);

            String title = Brand.NAME.toUpperCase();
            float scale = 3f;
            int tw = (int) (Draw.width(title) * scale);
            int ty = h / 2 - 40;
            Draw.glow(g, (w - tw) / 2 - 6, ty - 3, tw + 12, 30, 8, 0.5f + 0.2f * (float) Math.sin(t * 2f), Theme.accent());
            Draw.textScaled(g, title, (w - tw) / 2, ty, Draw.gradColor(w / 2, ty), scale, true);

            int bw = 170, bx = (w - bw) / 2, by = h / 2 + 16;
            Draw.rounded(g, bx, by, bw, 4, 2, 0xFF22222C);
            int seg = 60;
            int x = bx + (int) (((t * 0.9f) % 1.4f) * (bw + seg)) - seg;
            int start = Math.max(bx, x), end = Math.min(bx + bw, x + seg);
            if (end > start) Draw.accentFill(g, start, by, end - start, 4);

            String status = s.getTitle().getString();
            if (status == null || status.isBlank()) status = "Loading world";
            int dots = (int) (t * 2.5f) % 4;
            Draw.centered(g, status + ".".repeat(dots), w / 2, by + 14, Theme.SUB);
        } finally {
            Draw.fade = 1f;
        }
    }
}
