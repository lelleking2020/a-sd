package dev.winterpvp.hud;

import net.minecraft.client.gui.GuiGraphics;

/** Full-screen effects drawn under the HUD widgets. */
public interface Overlay {
    void renderOverlay(GuiGraphics g, int width, int height);
}
