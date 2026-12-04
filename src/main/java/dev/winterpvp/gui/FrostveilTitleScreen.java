package dev.winterpvp.gui;

import dev.winterpvp.Brand;
import dev.winterpvp.modules.SettingsModules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Optional animated main menu (Settings > Effects & Branding > Custom Main Menu). */
public class FrostveilTitleScreen extends Screen {
    public static boolean allowVanilla;

    private static final String[] LABELS = {"Singleplayer", "Multiplayer", "Vanilla Menu (Options, Realms)", "Quit Game"};
    private final float[] hover = new float[LABELS.length];
    private final Snow snow = new Snow();
    private final long start = System.currentTimeMillis();
    private long lastNs = System.nanoTime();
    private int bx, by;
    private static final int BW = 200, BH = 22, GAP = 7;

    public FrostveilTitleScreen() { super(Component.literal(Brand.NAME)); }

    @Override protected void init() { bx = (width - BW) / 2; by = height / 2 - 8; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        float t = (System.currentTimeMillis() - start) / 1000f;
        Draw.gx = 0; Draw.gy = 0; Draw.gw = width; Draw.gh = height;

        g.fillGradient(0, 0, width, height, 0xFF0B0B10, 0xFF17131F);

        // aurora bands
        for (int band = 0; band < 3; band++) {
            int base = height / 4 + band * (height / 7);
            for (int x = 0; x < width; x += 4) {
                double wave = Math.sin(x * 0.012 + t * (0.5 + band * 0.25) + band * 2.0) * 18
                        + Math.sin(x * 0.031 - t * 0.7) * 6;
                int y0 = (int) (base + wave);
                int c = Draw.gradColor(x, y0);
                g.fillGradient(x, y0, x + 4, y0 + 46, Draw.alpha(c, 46), Draw.alpha(c, 0));
            }
        }
        snow.render(g, width, height, 120, 1f, 0xFFFFFFFF);

        // title
        String title = Brand.NAME.toUpperCase();
        float scale = 4f;
        int tw = (int) (Draw.width(title) * scale);
        int tx = (width - tw) / 2, ty = by - 74;
        Draw.glow(g, tx - 8, ty - 4, tw + 16, 40, 8, 0.5f + 0.2f * (float) Math.sin(t * 1.6), Theme.accent());
        Draw.textScaled(g, title, tx, ty, Draw.gradColor(width / 2, ty), scale, true);
        Draw.centered(g, Brand.TAGLINE + "  -  Minecraft 1.21.11", width / 2, ty + 38, Theme.SUB);
        Draw.accentFill(g, width / 2 - 60, ty + 52, 120, 2);

        // buttons
        for (int i = 0; i < LABELS.length; i++) {
            int y = by + i * (BH + GAP);
            boolean hov = Draw.in(mx, my, bx, y, BW, BH);
            hover[i] += ((hov ? 1f : 0f) - hover[i]) * Math.min(1f, dt * 14f);
            int grow = Math.round(hover[i] * 3);
            Draw.shadow(g, bx - grow, y, BW + 2 * grow, BH, 5, 0.4f);
            Draw.rounded(g, bx - grow, y, BW + 2 * grow, BH, 5, Draw.mix(0xFF1E1E26, 0xFF2C2C38, hover[i]));
            Draw.rounded(g, bx - grow, y + 4, 3, BH - 8, 1, Draw.alpha(Draw.gradColor(bx, y), (int) (60 + 195 * hover[i])));
            Draw.centered(g, LABELS[i], width / 2, y + 7, Draw.mix(0xFFC8C8D6, 0xFFFFFFFF, hover[i]));
        }
        Draw.text(g, Brand.NAME + " " + Brand.VERSION, 6, height - 12, Theme.SUB);
        Draw.right(g, "Right Shift opens the menu in-game", width - 6, height - 12, Theme.SUB);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (int i = 0; i < LABELS.length; i++) {
                if (!Draw.in(event.x(), event.y(), bx, by + i * (BH + GAP), BW, BH)) continue;
                switch (i) {
                    case 0 -> minecraft.setScreen(new SelectWorldScreen(this));
                    case 1 -> minecraft.setScreen(new JoinMultiplayerScreen(this));
                    case 2 -> { allowVanilla = true; minecraft.setScreen(new TitleScreen()); }
                    default -> minecraft.stop();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
