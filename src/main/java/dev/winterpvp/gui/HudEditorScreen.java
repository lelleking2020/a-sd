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

/**
 * Advanced HUD Designer: enable widgets from the list, drag them anywhere, snap to edges / centre /
 * other widgets / grid, nudge with arrow keys, resize with the scroll wheel.
 */
public class HudEditorScreen extends Screen {
    private static final int ROW = 16, TB_H = 16, TITLE_H = 20;
    private static int panX = 6, panY = 22, panW = 150, panH = -1;
    private boolean dragPanel, resizePanel;
    private int panOffX, panOffY;

    private final Screen parent;
    private HudModule drag, selected;
    private int offX, offY;
    private boolean grid;
    private int listFirst;
    private final List<Runnable> clickActions = new ArrayList<>();
    private final List<int[]> clickRects = new ArrayList<>();

    public HudEditorScreen(Screen parent) {
        super(Component.literal("HUD Designer"));
        this.parent = parent;
    }

    @Override protected void init() { HudModule.EDITING = true; if (panH < 0) panH = Math.max(120, height - 62); clampPanel(); }

    private void clampPanel() {
        panW = Math.max(120, Math.min(Math.min(300, width - 12), panW));
        panH = Math.max(100, Math.min(height - 12, panH));
        panX = Math.max(0, Math.min(width - panW, panX));
        panY = Math.max(0, Math.min(height - panH, panY));
    }

    private boolean inPanel(double mx, double my) { return Draw.in(mx, my, panX, panY, panW, panH); }
    @Override public void removed() { HudModule.EDITING = false; Config.save(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    private List<HudModule> all() {
        List<HudModule> out = new ArrayList<>();
        for (Mod m : ModuleManager.ALL) if (m instanceof HudModule h) out.add(h);
        return out;
    }

    private List<HudModule> active() {
        List<HudModule> out = new ArrayList<>();
        for (HudModule h : all()) if (h.isEnabled()) out.add(h);
        return out;
    }

    private void hit(int x, int y, int w, int h, Runnable r) { clickRects.add(new int[]{x, y, w, h}); clickActions.add(r); }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, String label, boolean on, Runnable r) {
        boolean hov = Draw.in(mx, my, x, y, w, TB_H);
        int base = on ? Draw.alpha(Theme.accent(), 0x70) : 0xE0202028;
        Draw.rounded(g, x, y, w, TB_H, 4, hov ? Draw.mix(base, 0xFFFFFFFF, 0.12f) : base);
        Draw.centered(g, label, x + w / 2, y + 4, Theme.TEXT);
        hit(x, y, w, TB_H, r);
    }

    // ------------------------------------------------------------------ render
    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        clickRects.clear();
        clickActions.clear();
        Draw.gx = 0; Draw.gy = 0; Draw.gw = width; Draw.gh = height;
        g.fill(0, 0, width, height, 0x66080810);

        if (grid) {
            int gc = 0x14FFFFFF;
            for (int x = 0; x < width; x += 8) g.fill(x, 0, x + 1, height, gc);
            for (int y = 0; y < height; y += 8) g.fill(0, y, width, y + 1, gc);
        }

        int accent = Theme.accent();
        for (HudModule h : active()) {
            h.resolve();
            int w = h.width(), hh = h.height();
            boolean sel = h == selected, hov = Draw.in(mx, my, h.x, h.y, w, hh) && !inPanel(mx, my);
            int c = sel ? accent : Draw.alpha(accent, hov ? 230 : 130);
            Draw.rect(g, h.x - 1, h.y - 1, w + 2, 1, c);
            Draw.rect(g, h.x - 1, h.y + hh, w + 2, 1, c);
            Draw.rect(g, h.x - 1, h.y, 1, hh, c);
            Draw.rect(g, h.x + w, h.y, 1, hh, c);
            g.fill(h.x, h.y, h.x + w, h.y + hh, Draw.alpha(accent, sel ? 0x30 : 0x12));
            int ly = h.y >= 11 ? h.y - 10 : h.y + hh + 2;
            Draw.text(g, h.name, h.x, ly, sel ? accent : Theme.TEXT);
        }

        if (drag != null) {
            Draw.rect(g, width / 2, 0, 1, height, Draw.alpha(accent, 0x40));
            Draw.rect(g, 0, height / 2, width, 1, Draw.alpha(accent, 0x40));
        }

        drawWidgetList(g, mx, my);
        drawToolbar(g, mx, my);

        Draw.centered(g, "HUD Designer  -  drag widgets  -  scroll over a widget to resize  -  arrow keys nudge  -  Esc to go back",
                width / 2, 8, Theme.TEXT);
        if (selected != null) {
            Draw.centered(g, String.format("%s   x:%d  y:%d  scale:%.1f", selected.name, selected.x, selected.y, selected.s()),
                    width / 2, height - 44, Theme.SUB);
        }
    }

    private void drawWidgetList(GuiGraphics g, int mx, int my) {
        clampPanel();
        int x = panX, y = panY, h = panH, pw = panW;
        Draw.shadow(g, x, y, pw, h, 5, 0.6f);
        Draw.rounded(g, x, y, pw, h, 5, 0xF016161C);
        boolean tHov = dragPanel || Draw.in(mx, my, x, y, pw, TITLE_H);
        Draw.rounded(g, x, y, pw, TITLE_H, 5, tHov ? 0x30FFFFFF : 0x18FFFFFF);
        Draw.text(g, "WIDGETS", x + 8, y + 6, Theme.SUB);
        Draw.text(g, "drag", x + pw - 8 - Draw.width("drag"), y + 6, Draw.alpha(Theme.SUB, 0x90));
        Draw.accentFill(g, x + 8, y + TITLE_H - 1, pw - 16, 1);
        List<HudModule> list = all();
        int top = y + TITLE_H + 4;
        int rows = Math.max(1, (h - TITLE_H - 22) / ROW);
        listFirst = Math.max(0, Math.min(listFirst, Math.max(0, list.size() - rows)));
        for (int i = 0; i < rows && listFirst + i < list.size(); i++) {
            HudModule m = list.get(listFirst + i);
            int ry = top + i * ROW;
            boolean hov = Draw.in(mx, my, x + 4, ry, pw - 8, ROW);
            if (hov) Draw.rounded(g, x + 4, ry, pw - 8, ROW - 1, 3, 0x20FFFFFF);
            Draw.text(g, Draw.trim(m.name, pw - 44), x + 9, ry + 4, m.isEnabled() ? Theme.TEXT : Theme.SUB);
            Draw.toggle(g, x + pw - 30, ry + 3, m.isEnabled() ? 1f : 0f);
            hit(x + 4, ry, pw - 8, ROW, () -> { m.toggle(); if (m.isEnabled()) { selected = m; m.resolve(); } });
        }
        if (list.size() > rows) Draw.text(g, "scroll for more", x + 9, y + h - 12, Theme.SUB);
        // resize grip
        boolean gHov = resizePanel || Draw.in(mx, my, x + pw - 14, y + h - 14, 14, 14);
        int gc = gHov ? Theme.accent() : Theme.SUB;
        for (int i = 0; i < 3; i++) Draw.rect(g, x + pw - 4 - i * 4, y + h - 4, 2, 2, gc);
        for (int i = 0; i < 2; i++) Draw.rect(g, x + pw - 4, y + h - 8 - i * 4, 2, 2, gc);
        Draw.rect(g, x + pw - 8, y + h - 8, 2, 2, gc);
    }

    private void drawToolbar(GuiGraphics g, int mx, int my) {
        String[] labels = {"Center X", "Center Y", "Reset", "Background", "Grid", "Done"};
        int bw = 74, gap = 6, total = labels.length * bw + (labels.length - 1) * gap;
        int x = (width - total) / 2, y = height - 24;
        Draw.rounded(g, x - 8, y - 5, total + 16, TB_H + 10, 6, 0xE016161C);
        for (int i = 0; i < labels.length; i++) {
            int bx = x + i * (bw + gap);
            switch (i) {
                case 0 -> button(g, mx, my, bx, y, bw, labels[i], false, () -> {
                    if (selected != null) selected.x = (width - selected.width()) / 2;
                });
                case 1 -> button(g, mx, my, bx, y, bw, labels[i], false, () -> {
                    if (selected != null) selected.y = (height - selected.height()) / 2;
                });
                case 2 -> button(g, mx, my, bx, y, bw, labels[i], false, () -> {
                    if (selected != null) { selected.resetPos(); selected.resolve(); }
                });
                case 3 -> button(g, mx, my, bx, y, bw, labels[i], selected != null && selected.background.get(), () -> {
                    if (selected != null) selected.background.toggle();
                });
                case 4 -> button(g, mx, my, bx, y, bw, grid ? "Grid: On" : "Grid: Off", grid, () -> grid = !grid);
                default -> button(g, mx, my, bx, y, bw, labels[i], true, this::onClose);
            }
        }
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        double mx = event.x(), my = event.y();
        if (Draw.in(mx, my, panX + panW - 14, panY + panH - 14, 14, 14)) { resizePanel = true; return true; }
        if (Draw.in(mx, my, panX, panY, panW, TITLE_H)) { dragPanel = true; panOffX = (int) mx - panX; panOffY = (int) my - panY; return true; }
        for (int i = clickRects.size() - 1; i >= 0; i--) {
            int[] r = clickRects.get(i);
            if (Draw.in(mx, my, r[0], r[1], r[2], r[3])) { clickActions.get(i).run(); return true; }
        }
        if (inPanel(mx, my)) return true;
        List<HudModule> list = active();
        for (int i = list.size() - 1; i >= 0; i--) {
            HudModule h = list.get(i);
            if (Draw.in(mx, my, h.x, h.y, h.width(), h.height())) {
                drag = selected = h;
                offX = (int) mx - h.x;
                offY = (int) my - h.y;
                return true;
            }
        }
        selected = null;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragPanel) { panX = (int) event.x() - panOffX; panY = (int) event.y() - panOffY; clampPanel(); return true; }
        if (resizePanel) { panW = (int) event.x() - panX + 4; panH = (int) event.y() - panY + 4; clampPanel(); return true; }
        if (drag == null) return super.mouseDragged(event, dx, dy);
        int w = drag.width(), h = drag.height();
        int nx = (int) event.x() - offX, ny = (int) event.y() - offY;

        List<Integer> xs = new ArrayList<>(List.of(4, (width - w) / 2, width - w - 4));
        List<Integer> ys = new ArrayList<>(List.of(4, (height - h) / 2, height - h - 4));
        for (HudModule o : active()) {
            if (o == drag) continue;
            xs.add(o.x); xs.add(o.x + o.width() - w); xs.add(o.x + o.width() + 3); xs.add(o.x - w - 3);
            ys.add(o.y); ys.add(o.y + o.height() - h); ys.add(o.y + o.height() + 3); ys.add(o.y - h - 3);
        }
        if (grid) { nx = Math.round(nx / 8f) * 8; ny = Math.round(ny / 8f) * 8; }
        else { nx = snap(nx, xs); ny = snap(ny, ys); }
        drag.x = Math.max(0, Math.min(Math.max(0, width - w), nx));
        drag.y = Math.max(0, Math.min(Math.max(0, height - h), ny));
        return true;
    }

    private static int snap(int v, List<Integer> targets) {
        for (int t : targets) if (Math.abs(v - t) < 5) return t;
        return v;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        drag = null; dragPanel = false; resizePanel = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (inPanel(mx, my)) { listFirst -= (int) Math.signum(sy); return true; }
        HudModule target = null;
        for (HudModule h : active()) if (Draw.in(mx, my, h.x, h.y, h.width(), h.height())) target = h;
        if (target == null) target = selected;
        if (target != null) {
            target.scale.set(target.scale.get() + (sy > 0 ? 0.1f : -0.1f));
            target.resolve();
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (k == GLFW.GLFW_KEY_G) { grid = !grid; return true; }
        if (selected != null) {
            if (k == GLFW.GLFW_KEY_LEFT) { selected.x--; return true; }
            if (k == GLFW.GLFW_KEY_RIGHT) { selected.x++; return true; }
            if (k == GLFW.GLFW_KEY_UP) { selected.y--; return true; }
            if (k == GLFW.GLFW_KEY_DOWN) { selected.y++; return true; }
        }
        return super.keyPressed(event);
    }
}
