package dev.winterpvp.gui;

import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Config;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import dev.winterpvp.modules.SettingsModules;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ClickGuiScreen extends Screen {
    private static Category lastCategory = Category.PVP;
    private static final int SIDE = 116, ROW = 20;

    private Category category;
    private String search = "";
    private float scroll, targetScroll;
    private int contentH;
    private long lastNs = System.nanoTime();
    private final long openedAt = System.currentTimeMillis();
    private final Snow snow = new Snow();
    private final List<Hit> hits = new ArrayList<>();
    private int px, py, pw, ph, listTop, listBottom;
    private Setting.Num dragNum;
    private int dragX, dragW;

    @FunctionalInterface
    private interface Handler { void click(int button, double mx, double my); }

    private record Hit(int x, int y, int w, int h, boolean clipped, Handler handler) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    public ClickGuiScreen() {
        super(Component.literal("WinterPvP"));
        category = SettingsModules.THEME.remember.get() ? lastCategory : Category.PVP;
    }

    @Override protected void init() {
        pw = Math.min(width - 20, 560);
        ph = Math.min(height - 20, 350);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() { Config.save(); }

    private boolean inList(double my) { return my >= listTop && my < listBottom; }

    // ------------------------------------------------------------------ render
    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        hits.clear();

        float open = Math.min(1f, (System.currentTimeMillis() - openedAt) / 200f);
        open = 1f - (1f - open) * (1f - open) * (1f - open);
        int accent = Theme.accent();
        var theme = SettingsModules.THEME;

        int dim = (int) (theme.dim.f() * 255 * open);
        g.fillGradient(0, 0, width, height, Draw.alpha(0x06101F, dim), Draw.alpha(0x0C2547, Math.min(255, dim + 30)));
        if (theme.snow.get()) snow.render(g, width, height, theme.snowAmount.i(), 1f, 0xFFFFFFFF);

        Draw.rounded(g, px - 1, py - 1, pw + 2, ph + 2, 7, Draw.alpha(accent, (int) (0x55 * open)));
        Draw.rounded(g, px, py, pw, ph, 6, Theme.PANEL);
        Draw.rounded(g, px, py, SIDE, ph, 6, Theme.SIDEBAR);
        g.fill(px + SIDE - 6, py, px + SIDE, py + ph, Theme.SIDEBAR);

        Draw.snowflake(g, px + 16, py + 16, 5, accent);
        Draw.text(g, "WinterPvP", px + 27, py + 9, Theme.TEXT);
        Draw.text(g, "MC 1.21.11", px + 27, py + 20, Theme.SUB);
        drawCategories(g, mx, my, accent);
        Draw.text(g, "RShift: close", px + 10, py + ph - 14, Theme.SUB);

        int cx = px + SIDE + 10, cw = pw - SIDE - 20;
        String title = search.isEmpty() ? category.label : "Search";
        Draw.text(g, title, cx, py + 14, Theme.TEXT);
        Draw.rect(g, cx, py + 25, Draw.width(title), 1, accent);

        int sbw = Math.min(170, cw - 90), sbx = cx + cw - sbw;
        Draw.rounded(g, sbx, py + 8, sbw, 20, 4, Theme.CARD);
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        if (search.isEmpty()) Draw.text(g, "Type to search...", sbx + 7, py + 14, Theme.SUB);
        else Draw.text(g, Draw.trim(search, sbw - 18) + (blink ? "_" : ""), sbx + 7, py + 14, Theme.TEXT);
        hits.add(new Hit(sbx, py + 8, sbw, 20, false, (b, a, c) -> { if (b == 1) search = ""; }));

        listTop = py + 36;
        listBottom = py + ph - 22;
        List<Mod> mods = visibleMods();
        float maxScroll = Math.max(0, contentH - (listBottom - listTop));
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scroll += (targetScroll - scroll) * Math.min(1f, dt * 16f);

        g.enableScissor(cx - 2, listTop, cx + cw + 2, listBottom);
        int startY = listTop - Math.round(scroll);
        int y = startY;
        for (Mod m : mods) y = drawModule(g, m, cx, y, cw, mx, my, dt, accent) + 6;
        contentH = y - startY;
        g.disableScissor();

        if (mods.isEmpty()) Draw.centered(g, "No modules found", cx + cw / 2, listTop + 30, Theme.SUB);
        if (maxScroll > 0) {
            int trackH = listBottom - listTop;
            int barH = Math.max(16, (int) (trackH * (trackH / (float) contentH)));
            int barY = listTop + (int) ((trackH - barH) * (scroll / maxScroll));
            Draw.rounded(g, cx + cw + 3, barY, 3, barH, 1, Draw.alpha(accent, 0x90));
        }
        Draw.text(g, "Left click: toggle   Right click: settings", cx, py + ph - 14, Theme.SUB);
    }

    private List<Mod> visibleMods() {
        if (search.isEmpty()) return ModuleManager.in(category);
        String q = search.toLowerCase(Locale.ROOT);
        List<Mod> out = new ArrayList<>();
        for (Mod m : ModuleManager.ALL)
            if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)) out.add(m);
        return out;
    }

    private void drawCategories(GuiGraphics g, int mx, int my, int accent) {
        int y = py + 42;
        for (Category c : Category.values()) {
            boolean sel = c == category && search.isEmpty();
            boolean hov = Draw.in(mx, my, px + 8, y, SIDE - 16, 22);
            if (sel) Draw.rounded(g, px + 8, y, SIDE - 16, 22, 4, Draw.alpha(accent, 0x38));
            else if (hov) Draw.rounded(g, px + 8, y, SIDE - 16, 22, 4, 0x18FFFFFF);
            if (sel) Draw.rect(g, px + 8, y + 5, 2, 12, accent);
            Draw.text(g, c.label, px + 16, y + 7, sel ? accent : Theme.TEXT);
            int on = 0, tot = 0;
            for (Mod m : ModuleManager.in(c)) if (m.toggleable) { tot++; if (m.isEnabled()) on++; }
            if (tot > 0) Draw.right(g, on + "/" + tot, px + SIDE - 14, y + 7, Theme.SUB);
            hits.add(new Hit(px + 8, y, SIDE - 16, 22, false, (b, a, d) -> {
                category = c; search = ""; targetScroll = 0; scroll = 0; lastCategory = c;
            }));
            y += 25;
        }
    }

    private int drawModule(GuiGraphics g, Mod m, int x, int y, int w, int mx, int my, float dt, int accent) {
        float k = Math.min(1f, dt * 14f);
        float expandTarget = m.expanded ? 1f : 0f;
        m.expandAnim += (expandTarget - m.expandAnim) * k;
        if (Math.abs(m.expandAnim - expandTarget) < 0.005f) m.expandAnim = expandTarget;
        m.toggleAnim += ((m.isEnabled() ? 1f : 0f) - m.toggleAnim) * k;

        int rowH = 30;
        int setH = m.settings.isEmpty() ? 0 : m.settings.size() * ROW + 8;
        int extra = Math.round(setH * m.expandAnim);
        int cardH = rowH + extra;

        boolean hover = Draw.in(mx, my, x, y, w, rowH) && inList(my);
        Draw.rounded(g, x, y, w, cardH, 5, hover ? Theme.CARD_HOVER : Theme.CARD);
        if (m.toggleable && m.isEnabled()) Draw.rect(g, x, y + 7, 2, rowH - 14, accent);

        Draw.text(g, m.name, x + 10, y + 6, m.isEnabled() ? Theme.TEXT : 0xFFB8C7DD);
        Draw.text(g, Draw.trim(m.description, w - 90), x + 10, y + 17, Theme.SUB);

        if (m.toggleable) Draw.toggle(g, x + w - 34, y + 10, m.toggleAnim);
        int chevX = m.toggleable ? x + w - 54 : x + w - 22;
        if (!m.settings.isEmpty()) Draw.chevron(g, chevX, y + 11, m.expanded, Theme.SUB);

        hits.add(new Hit(x, y, w, rowH, true, (b, a, c) -> {
            if (b == 0 && m.toggleable) m.toggle();
            else if (!m.settings.isEmpty()) m.expanded = !m.expanded;
        }));
        if (!m.settings.isEmpty() && m.toggleable) {
            hits.add(new Hit(chevX - 5, y, 22, rowH, true, (b, a, c) -> m.expanded = !m.expanded));
        }

        if (extra > 2) {
            g.enableScissor(x, y + rowH, x + w, y + rowH + extra);
            int sy = y + rowH + 4;
            for (Setting<?> s : m.settings) {
                drawSetting(g, s, x, sy, w, mx, my, m.expandAnim > 0.9f);
                sy += ROW;
            }
            g.disableScissor();
        }
        return y + cardH;
    }

    private void drawSetting(GuiGraphics g, Setting<?> s, int x, int y, int w, int mx, int my, boolean active) {
        int accent = Theme.accent();
        int lx = x + 14, rx = x + w - 14;
        boolean hover = active && Draw.in(mx, my, x + 6, y, w - 12, ROW) && inList(my);
        if (hover) Draw.rounded(g, x + 6, y, w - 12, ROW - 2, 3, 0x20FFFFFF);

        if (s instanceof Setting.Bool b) {
            Draw.text(g, b.name, lx, y + 6, Theme.TEXT);
            Draw.toggle(g, rx - 22, y + 4, b.get() ? 1f : 0f);
            if (active) hits.add(new Hit(x + 6, y, w - 12, ROW, true, (bt, a, c) -> b.toggle()));
        } else if (s instanceof Setting.Num n) {
            int tw = 100, tx = rx - tw;
            Draw.text(g, n.name, lx, y + 6, Theme.TEXT);
            Draw.right(g, n.display(), tx - 8, y + 6, Theme.SUB);
            Draw.rounded(g, tx, y + 8, tw, 4, 2, Theme.OFF);
            int fw = Math.max(2, Math.round(tw * n.fraction()));
            Draw.rounded(g, tx, y + 8, fw, 4, 2, accent);
            Draw.rounded(g, tx + fw - 3, y + 5, 6, 10, 3, 0xFFFFFFFF);
            if (active) hits.add(new Hit(tx - 4, y, tw + 8, ROW, true, (bt, a, c) -> {
                if (bt == 0) { dragNum = n; dragX = tx; dragW = tw; setNum(n, a); }
            }));
        } else if (s instanceof Setting.Mode md) {
            int bw = 104, bx = rx - bw;
            Draw.text(g, md.name, lx, y + 6, Theme.TEXT);
            Draw.rounded(g, bx, y + 3, bw, 14, 3, Theme.OFF);
            Draw.centered(g, md.get(), bx + bw / 2, y + 6, Theme.TEXT);
            Draw.text(g, "<", bx + 5, y + 6, Theme.SUB);
            Draw.text(g, ">", bx + bw - 11, y + 6, Theme.SUB);
            if (active) hits.add(new Hit(bx, y, bw, ROW, true, (bt, a, c) -> md.cycle(bt == 1 ? -1 : 1)));
        } else if (s instanceof Setting.Color col) {
            Draw.text(g, col.name, lx, y + 6, Theme.TEXT);
            Draw.right(g, Theme.paletteName(col.get()), rx - 30, y + 6, Theme.SUB);
            Draw.rounded(g, rx - 24, y + 4, 24, 12, 3, col.get() | 0xFF000000);
            if (active) hits.add(new Hit(x + 6, y, w - 12, ROW, true, (bt, a, c) -> col.cycle(bt == 1 ? -1 : 1)));
        } else if (s instanceof Setting.Action act) {
            Draw.rounded(g, lx, y + 2, w - 28, 16, 3, hover ? Draw.alpha(accent, 0x60) : Theme.OFF);
            Draw.centered(g, act.name, x + w / 2, y + 6, Theme.TEXT);
            if (active) hits.add(new Hit(lx, y, w - 28, ROW, true, (bt, a, c) -> act.run.run()));
        }
    }

    private void setNum(Setting.Num n, double mouseX) {
        float f = (float) ((mouseX - dragX) / dragW);
        f = Math.max(0f, Math.min(1f, f));
        n.set(n.min + f * (n.max - n.min));
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.in(mx, my) && (!h.clipped() || inList(my))) {
                h.handler().click(event.button(), mx, my);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragNum != null) { setNum(dragNum, event.x()); return true; }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragNum = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        targetScroll -= scrollY * 28;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (!search.isEmpty()) { search = ""; return true; }
            onClose();
            return true;
        }
        if (key == KeyBindingHelper.getBoundKeyOf(WinterPvpClient.OPEN_KEY).getValue()) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            targetScroll = 0;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        int cp = event.codepoint();
        if (cp >= 32 && cp != 127 && search.length() < 24) {
            search += Character.toString(cp);
            targetScroll = 0;
            return true;
        }
        return super.charTyped(event);
    }
}
