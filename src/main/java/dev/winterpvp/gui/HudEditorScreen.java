package dev.winterpvp.gui;

import dev.winterpvp.hud.HudModule;
import dev.winterpvp.module.Config;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Drag HUD widgets around. The widgets themselves are drawn by the HUD layer underneath. */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private HudModule drag;
    private int offX, offY;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("HUD Editor"));
        this.parent = parent;
    }

    @Override protected void init() { HudModule.EDITING = true; }
    @Override public void removed() { HudModule.EDITING = false; Config.save(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    private List<HudModule> widgets() {
        List<HudModule> out = new ArrayList<>();
        for (Mod m : ModuleManager.ALL) if (m instanceof HudModule h && h.isEnabled()) out.add(h);
        return out;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        int accent = Theme.accent();
        g.fill(0, 0, width, height, 0x55050A14);
        List<HudModule> list = widgets();

        for (HudModule h : list) {
            h.resolve();
            int w = h.width(), hh = h.height();
            boolean sel = h == drag, hov = Draw.in(mx, my, h.x, h.y, w, hh);
            int c = sel ? accent : Draw.alpha(accent, hov ? 220 : 120);
            Draw.rect(g, h.x - 1, h.y - 1, w + 2, 1, c);
            Draw.rect(g, h.x - 1, h.y + hh, w + 2, 1, c);
            Draw.rect(g, h.x - 1, h.y, 1, hh, c);
            Draw.rect(g, h.x + w, h.y, 1, hh, c);
            g.fill(h.x, h.y, h.x + w, h.y + hh, Draw.alpha(accent, sel ? 0x30 : 0x14));
            int ly = h.y >= 11 ? h.y - 10 : h.y + hh + 2;
            Draw.text(g, h.name, h.x, ly, Theme.TEXT);
        }

        if (drag != null) {
            Draw.rect(g, width / 2, 0, 1, height, Draw.alpha(accent, 0x30));
            Draw.rect(g, 0, height / 2, width, 1, Draw.alpha(accent, 0x30));
        }

        Draw.centered(g, "HUD Editor  -  drag widgets  -  R resets positions  -  Esc goes back", width / 2, 8, Theme.TEXT);
        if (list.isEmpty()) {
            Draw.centered(g, "No HUD widgets are enabled. Turn some on in the menu first.", width / 2, height / 2, Theme.SUB);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            List<HudModule> list = widgets();
            for (int i = list.size() - 1; i >= 0; i--) {
                HudModule h = list.get(i);
                if (Draw.in(event.x(), event.y(), h.x, h.y, h.width(), h.height())) {
                    drag = h;
                    offX = (int) event.x() - h.x;
                    offY = (int) event.y() - h.y;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag == null) return super.mouseDragged(event, dx, dy);
        int w = drag.width(), h = drag.height();
        int nx = (int) event.x() - offX, ny = (int) event.y() - offY;
        nx = snap(nx, new int[]{4, (width - w) / 2, width - w - 4});
        ny = snap(ny, new int[]{4, (height - h) / 2, height - h - 4});
        drag.x = Math.max(0, Math.min(Math.max(0, width - w), nx));
        drag.y = Math.max(0, Math.min(Math.max(0, height - h), ny));
        return true;
    }

    private static int snap(int v, int[] targets) {
        for (int t : targets) if (Math.abs(v - t) < 6) return t;
        return v;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        drag = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_R) {
            for (HudModule h : widgets()) { h.resetPos(); h.resolve(); }
            return true;
        }
        return super.keyPressed(event);
    }
}
