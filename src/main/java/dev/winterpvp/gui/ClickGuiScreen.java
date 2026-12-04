package dev.winterpvp.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.winterpvp.Brand;
import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Config;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import dev.winterpvp.modules.SettingsModules;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The main menu. Tab 0 = Favorites, tabs 1..6 = categories. */
public class ClickGuiScreen extends Screen {
    private static int lastTab = 1;
    private static final int ROW = 20;

    private int tab;
    private String search = "";
    private float scroll, targetScroll;
    private int contentH;
    private long lastNs = System.nanoTime();
    private final long openedAt = System.currentTimeMillis();
    private long closeAt, tabChangedAt;
    private boolean closing;
    private float frameDt;
    private final Snow snow = new Snow();
    private final List<Hit> hits = new ArrayList<>();
    private final Map<Setting<?>, Float> anims = new HashMap<>();
    private int px, py, pw, ph, sidew, listTop, listBottom;
    private Setting.Num dragNum;
    private int dragX, dragW;
    private Mod listening;
    private Setting.Text editing;
    private String textBuf = "";

    @FunctionalInterface
    private interface Handler { void click(int button, double mx, double my); }

    private record Hit(int x, int y, int w, int h, boolean clipped, Handler handler) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    public ClickGuiScreen() {
        super(Component.literal(Brand.NAME));
        tab = SettingsModules.EFFECTS.remember.get() ? lastTab : 1;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() { Config.save(); Draw.fade = 1f; }
    @Override public void onClose() { requestClose(); }

    private void requestClose() {
        if (!closing) { closing = true; closeAt = System.currentTimeMillis(); }
    }

    private static String tabName(int i) { return i == 0 ? "Favorites" : Category.values()[i - 1].label; }

    private static int shapeR(int h) {
        return switch (SettingsModules.LAYOUT.shape.get()) {
            case "Pill" -> h / 2;
            case "Square" -> 0;
            default -> 3;
        };
    }

    private boolean inList(double my) { return my >= listTop && my < listBottom; }

    // ------------------------------------------------------------------ render
    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        var L = SettingsModules.LAYOUT;
        long nowNs = System.nanoTime();
        float speed = L.speed.f();
        frameDt = Math.min(0.1f, (nowNs - lastNs) / 1e9f) * speed;
        lastNs = nowNs;
        float dur = 230f / speed;
        float open;
        if (closing) {
            float t = (System.currentTimeMillis() - closeAt) / dur;
            if (t >= 1f) { minecraft.setScreen(null); return; }
            open = 1f - t;
        } else {
            open = Math.min(1f, (System.currentTimeMillis() - openedAt) / dur);
        }
        float e = 1f - (1f - open) * (1f - open) * (1f - open);
        try { renderInner(g, mx, my, e); }
        finally { Draw.fade = 1f; }
    }

    private void renderInner(GuiGraphics g, int mx, int my, float e) {
        var L = SettingsModules.LAYOUT;
        var E = SettingsModules.EFFECTS;
        hits.clear();

        int bw = Math.min(Math.round(L.width.i() * L.scale.f()), width - 12);
        int bh = Math.min(Math.round(L.height.i() * L.scale.f()), height - 12);
        float sc = L.scaleFx.get() ? 0.93f + 0.07f * e : 1f;
        pw = Math.round(bw * sc);
        ph = Math.round(bh * sc);
        px = switch (L.position.get()) {
            case "Left" -> 12;
            case "Right" -> Math.max(12, width - pw - 12);
            default -> (width - pw) / 2;
        };
        py = (height - ph) / 2;
        sidew = Math.min(L.sidebar.i(), pw / 3);
        int r = L.radius.i();
        Draw.gx = px; Draw.gy = py; Draw.gw = pw; Draw.gh = ph;
        Draw.fade = L.fadeFx.get() ? e : 1f;
        int accent = Theme.accent();

        int dim = (int) (E.dim.f() * 255 * e);
        g.fillGradient(0, 0, width, height, Draw.alpha(0x05050A, dim), Draw.alpha(0x120A26, Math.min(255, dim + 30)));
        if (E.snow.get()) snow.render(g, width, height, E.snowAmount.i(), 1f, 0xFFFFFFFF);

        Draw.shadow(g, px, py, pw, ph, r, L.shadow.f());
        Draw.glow(g, px, py, pw, ph, r, L.glow.f(), accent);
        int bt = L.border.i();
        if (bt > 0) Draw.rounded(g, px - bt, py - bt, pw + 2 * bt, ph + 2 * bt, r + bt, Draw.alpha(Draw.gradColor(px + pw / 2, py), 0xE0));
        Draw.rounded(g, px, py, pw, ph, r, Theme.panel());
        if (L.topLine.get()) Draw.accentFill(g, px + r, py, Math.max(0, pw - 2 * r), 2);

        // sidebar
        Draw.rounded(g, px, py, sidew, ph, r, Theme.sidebar());
        Draw.rect(g, px + sidew - Math.max(r, 1), py, Math.max(r, 1), ph, Theme.sidebar());
        Draw.snowflake(g, px + 16, py + 17, 5, accent);
        Draw.text(g, Brand.NAME, px + 28, py + 9, Theme.TEXT);
        Draw.text(g, Brand.TAGLINE, px + 28, py + 20, Theme.SUB);
        drawTabs(g, mx, my);

        int hbY = py + ph - 46;
        boolean hbHover = Draw.in(mx, my, px + 10, hbY, sidew - 20, 18);
        Draw.rounded(g, px + 10, hbY, sidew - 20, 18, shapeR(18), Draw.alpha(Draw.gradColor(px + sidew / 2, hbY), hbHover ? 0xB0 : 0x70));
        Draw.centered(g, "HUD Designer", px + sidew / 2, hbY + 5, Theme.TEXT);
        hits.add(new Hit(px + 10, hbY, sidew - 20, 18, false, (b, a, c) -> minecraft.setScreen(new HudEditorScreen(this))));
        Draw.text(g, "RShift: close", px + 10, py + ph - 20, Theme.SUB);

        // header
        int cx = px + sidew + 10, cw = pw - sidew - 20;
        String title = search.isEmpty() ? tabName(tab) : "Search results";
        Draw.text(g, title, cx, py + 14, Theme.TEXT);
        Draw.accentFill(g, cx, py + 25, Draw.width(title), 1);

        int sbw = Math.min(170, cw - 100), sbx = cx + cw - sbw;
        Draw.rounded(g, sbx, py + 8, sbw, 20, shapeR(20), Theme.card());
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        if (search.isEmpty()) Draw.text(g, "Search all modules...", sbx + 8, py + 14, Theme.SUB);
        else Draw.text(g, Draw.trim(search, sbw - 20) + (blink ? "_" : ""), sbx + 8, py + 14, Theme.TEXT);
        hits.add(new Hit(sbx, py + 8, sbw, 20, false, (b, a, c) -> { if (b == 1) search = ""; }));

        // module list
        listTop = py + 36;
        listBottom = py + ph - 22;
        List<Mod> mods = visibleMods();
        float maxScroll = Math.max(0, contentH - (listBottom - listTop));
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scroll += (targetScroll - scroll) * Math.min(1f, frameDt * 16f);

        float tabT = tabChangedAt == 0 ? 1f : Math.min(1f, (System.currentTimeMillis() - tabChangedAt) / (200f / L.speed.f()));
        float te = 1f - (1f - tabT) * (1f - tabT) * (1f - tabT);
        int slide = Math.round((1f - te) * 16f);
        float prevFade = Draw.fade;
        Draw.fade = prevFade * te;

        g.enableScissor(cx - 4, listTop, cx + cw + 4, listBottom);
        int startY = listTop - Math.round(scroll);
        int y = startY;
        for (Mod m : mods) y = drawModule(g, m, cx + slide, y, cw - slide, mx, my, accent) + L.spacing.i();
        contentH = y - startY;
        g.disableScissor();

        if (mods.isEmpty()) {
            String msg = tab == 0 && search.isEmpty() ? "No favorites yet - click the star on any module" : "No modules found";
            Draw.centered(g, msg, cx + cw / 2, listTop + 30, Theme.SUB);
        }
        Draw.fade = prevFade;

        if (maxScroll > 0) {
            int trackH = listBottom - listTop;
            int barH = Math.max(16, (int) (trackH * (trackH / (float) contentH)));
            int barY = listTop + (int) ((trackH - barH) * (scroll / maxScroll));
            Draw.accentFill(g, cx + cw + 4, barY, 3, barH);
        }
        if (L.footer.get()) {
            int on = 0, tot = 0, fav = 0;
            for (Mod m : ModuleManager.ALL) {
                if (m.favorite) fav++;
                if (m.toggleable) { tot++; if (m.isEnabled()) on++; }
            }
            Draw.text(g, "Click: toggle   Right click: settings", cx, py + ph - 14, Theme.SUB);
            Draw.right(g, on + "/" + tot + " on   " + fav + " fav   " + minecraft.getFps() + " FPS", cx + cw, py + ph - 14, Theme.SUB);
        } else {
            Draw.text(g, "Left click: toggle   Right click / arrow: settings   Star: favorite", cx, py + ph - 14, Theme.SUB);
        }
    }

    private List<Mod> visibleMods() {
        List<Mod> out = new ArrayList<>();
        if (!search.isEmpty()) {
            String q = search.toLowerCase(Locale.ROOT);
            for (Mod m : ModuleManager.ALL)
                if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)) out.add(m);
            return out;
        }
        if (tab == 0) {
            for (Mod m : ModuleManager.ALL) if (m.favorite) out.add(m);
            return sorted(out);
        }
        return sorted(ModuleManager.in(Category.values()[tab - 1]));
    }

    private List<Mod> sorted(List<Mod> in) {
        List<Mod> out = new ArrayList<>(in);
        switch (SettingsModules.LAYOUT.sort.get()) {
            case "A-Z" -> out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            case "Enabled First" -> out.sort((a, b) -> Boolean.compare(b.isEnabled(), a.isEnabled()));
            default -> { }
        }
        return out;
    }

    private void drawTabs(GuiGraphics g, int mx, int my) {
        int accent = Theme.accent();
        int ic = SettingsModules.LAYOUT.iconSize.i();
        int y = py + 40;
        for (int i = 0; i < 7; i++) {
            boolean sel = i == tab && search.isEmpty();
            boolean hov = Draw.in(mx, my, px + 8, y, sidew - 16, 22);
            if (sel) {
                Draw.rounded(g, px + 8, y, sidew - 16, 22, shapeR(22), Draw.alpha(Draw.gradColor(px + sidew / 2, y), 0x40));
                Draw.accentFill(g, px + 8, y + 5, 2, 12);
            } else if (hov) {
                Draw.rounded(g, px + 8, y, sidew - 16, 22, shapeR(22), 0x18FFFFFF);
            }
            int icx = px + 14 + ic, icy = y + 11;
            Draw.rounded(g, icx - ic, icy - ic, 2 * ic, 2 * ic, ic, Draw.alpha(sel ? accent : Theme.SUB, sel ? 0x40 : 0x22));
            Icons.draw(g, i, icx, icy, sel ? 0xFFFFFFFF : Theme.SUB);
            String name = tabName(i);
            int textX = px + 22 + 2 * ic;
            Draw.text(g, name, textX, y + 7, sel ? Theme.TEXT : Theme.SUB);
            if (i > 0) {
                int on = 0, tot = 0;
                for (Mod m : ModuleManager.in(Category.values()[i - 1])) if (m.toggleable) { tot++; if (m.isEnabled()) on++; }
                String cnt = String.valueOf(on);
                if (on > 0 && textX + Draw.width(name) + Draw.width(cnt) + 14 < px + sidew - 8) {
                    int cw2 = Draw.width(cnt) + 8, cx2 = px + sidew - 12 - cw2;
                    Draw.rounded(g, cx2, y + 5, cw2, 12, 6, Draw.alpha(accent, 0x55));
                    Draw.centered(g, cnt, cx2 + cw2 / 2, y + 7, Theme.TEXT);
                }
            }
            final int idx = i;
            hits.add(new Hit(px + 8, y, sidew - 16, 22, false, (bt, a2, c2) -> {
                tab = idx; search = ""; targetScroll = 0; scroll = 0;
                tabChangedAt = System.currentTimeMillis();
                lastTab = idx;
            }));
            y += 24;
        }
    }

    private static boolean hasBind(Mod m) { return m.keyMapping != null && m.toggleable; }

    private int drawModule(GuiGraphics g, Mod m, int x, int y, int w, int mx, int my, int accent) {
        var L = SettingsModules.LAYOUT;
        float k = Math.min(1f, frameDt * 14f);
        float expandTarget = m.expanded ? 1f : 0f;
        m.expandAnim += (expandTarget - m.expandAnim) * k;
        if (Math.abs(m.expandAnim - expandTarget) < 0.005f) m.expandAnim = expandTarget;
        m.toggleAnim += ((m.isEnabled() ? 1f : 0f) - m.toggleAnim) * k;

        boolean desc = L.descriptions.get();
        int rowH = desc ? 30 : 22;
        int n = m.settings.size() + (hasBind(m) ? 1 : 0);
        int setH = n == 0 ? 0 : n * ROW + 8;
        int extra = Math.round(setH * m.expandAnim);
        int cardH = rowH + extra;

        boolean hover = Draw.in(mx, my, x, y, w, rowH) && inList(my);
        m.hoverAnim += ((hover ? 1f : 0f) - m.hoverAnim) * k;
        int grow = L.hoverFx.get() ? Math.round(m.hoverAnim * 2f) : 0;
        int r = Math.max(0, L.radius.i() - 1);
        Draw.rounded(g, x - grow, y, w + 2 * grow, cardH, r, Draw.mix(Theme.card(), Theme.cardHover(), m.hoverAnim));
        if (L.tint.get() && m.toggleable && m.toggleAnim > 0.02f) {
            Draw.rounded(g, x - grow, y, w + 2 * grow, rowH, r, Draw.alpha(Draw.gradColor(x + w / 2, y), Math.round(0x26 * m.toggleAnim)));
        }
        if (m.toggleable && m.isEnabled()) Draw.accentFill(g, x - grow, y + 6, 2, rowH - 12);

        int nameY = desc ? y + 6 : y + (rowH - 8) / 2;
        Draw.text(g, m.name, x + 10, nameY, m.isEnabled() ? Theme.TEXT : 0xFFB9B9C9);
        if (desc) Draw.text(g, Draw.trim(m.description, w - 112), x + 10, y + 17, Theme.SUB);

        int toggleX = x + w - 34;
        if (m.toggleable) Draw.toggle(g, toggleX, y + (rowH - 10) / 2, m.toggleAnim);
        int chevX = m.toggleable ? x + w - 54 : x + w - 22;
        if (n > 0) Draw.chevron(g, chevX, y + rowH / 2 - 3, m.expanded, Theme.SUB);
        int starX = chevX - 20;
        Draw.star(g, starX, y + rowH / 2 - 3, m.favorite ? 0xFFFACC15 : Draw.alpha(Theme.SUB, 0x80));

        final int rh = rowH;
        hits.add(new Hit(x, y, w, rh, true, (b, a, c) -> {
            if (b == 0 && m.toggleable) m.toggle();
            else if (!m.settings.isEmpty() || hasBind(m)) m.expanded = !m.expanded;
        }));
        if (n > 0) hits.add(new Hit(chevX - 5, y, 20, rh, true, (b, a, c) -> m.expanded = !m.expanded));
        hits.add(new Hit(starX - 4, y, 16, rh, true, (b, a, c) -> m.favorite = !m.favorite));

        if (extra > 2) {
            g.enableScissor(x, y + rowH, x + w, y + rowH + extra);
            Draw.rounded(g, x + 4, y + rowH, w - 8, Math.max(0, extra - 4), Math.max(0, r - 1), 0x30000000);
            int sy = y + rowH + 4;
            boolean active = m.expandAnim > 0.9f;
            for (Setting<?> s : m.settings) { drawSetting(g, s, x, sy, w, mx, my, active); sy += ROW; }
            if (hasBind(m)) drawBind(g, m, x, sy, w, mx, my, active);
            g.disableScissor();
        }
        return y + cardH;
    }

    private float animTo(Setting<?> s, float target) {
        float shown = anims.getOrDefault(s, target);
        shown += (target - shown) * Math.min(1f, frameDt * 18f);
        anims.put(s, shown);
        return shown;
    }

    private void drawBind(GuiGraphics g, Mod m, int x, int y, int w, int mx, int my, boolean active) {
        int lx = x + 14, rx = x + w - 14, bw = 104, bx = rx - bw;
        boolean hover = active && Draw.in(mx, my, x + 6, y, w - 12, ROW) && inList(my);
        if (hover) Draw.rounded(g, x + 6, y, w - 12, ROW - 2, 3, 0x20FFFFFF);
        Draw.text(g, "Keybind", lx, y + 6, Theme.TEXT);
        boolean waiting = listening == m;
        Draw.rounded(g, bx, y + 3, bw, 14, shapeR(14), waiting ? Draw.alpha(Theme.accent(), 0x80) : Theme.OFF);
        String label = waiting ? "Press a key..." : (m.keyMapping.isUnbound() ? "None" : m.keyMapping.getTranslatedKeyMessage().getString());
        Draw.centered(g, Draw.trim(label, bw - 8), bx + bw / 2, y + 6, Theme.TEXT);
        if (active) hits.add(new Hit(bx, y, bw, ROW, true, (b, a, c) -> { commitEdit(); listening = m; }));
    }

    private void drawSetting(GuiGraphics g, Setting<?> s, int x, int y, int w, int mx, int my, boolean active) {
        int accent = Theme.accent();
        int lx = x + 14, rx = x + w - 14;
        boolean hover = active && Draw.in(mx, my, x + 6, y, w - 12, ROW) && inList(my);
        if (hover) Draw.rounded(g, x + 6, y, w - 12, ROW - 2, 3, 0x20FFFFFF);

        if (s instanceof Setting.Bool b) {
            Draw.text(g, b.name, lx, y + 6, Theme.TEXT);
            Draw.toggle(g, rx - 22, y + 4, animTo(b, b.get() ? 1f : 0f));
            if (active) hits.add(new Hit(x + 6, y, w - 12, ROW, true, (bt, a, c) -> b.toggle()));
        } else if (s instanceof Setting.Num n) {
            int tw = 100, tx = rx - tw;
            Draw.text(g, n.name, lx, y + 6, Theme.TEXT);
            Draw.right(g, n.display(), tx - 8, y + 6, Theme.SUB);
            Draw.rounded(g, tx, y + 8, tw, 4, 2, Theme.OFF);
            float shown = animTo(n, n.fraction());
            int fw = Math.max(2, Math.round(tw * shown));
            Draw.accentFill(g, tx, y + 8, fw, 4);
            Draw.rounded(g, tx + fw - 3, y + 5, 6, 10, 3, 0xFFFFFFFF);
            if (active) hits.add(new Hit(tx - 4, y, tw + 8, ROW, true, (bt, a, c) -> {
                if (bt == 0) { dragNum = n; dragX = tx; dragW = tw; setNum(n, a); }
            }));
        } else if (s instanceof Setting.Mode md) {
            int segW = 0;
            for (String o : md.options) segW += Draw.width(o) + 12;
            boolean seg = SettingsModules.LAYOUT.chips.get() && md.options.length <= 5 && segW <= 210
                    && (w - 28 - segW) > Draw.width(md.name) + 10;
            Draw.text(g, md.name, lx, y + 6, Theme.TEXT);
            if (seg) {
                int bx = rx - segW;
                Draw.rounded(g, bx, y + 2, segW, 16, shapeR(16), Theme.OFF);
                int sx = bx;
                for (int i = 0; i < md.options.length; i++) {
                    final String opt = md.options[i];
                    int sw = Draw.width(opt) + 12;
                    boolean sel = i == md.index();
                    if (sel) Draw.rounded(g, sx + 1, y + 3, sw - 2, 14, shapeR(14), Draw.alpha(Draw.gradColor(sx + sw / 2, y), 0xD0));
                    Draw.centered(g, opt, sx + sw / 2, y + 6, sel ? 0xFFFFFFFF : Theme.SUB);
                    if (active) hits.add(new Hit(sx, y, sw, ROW, true, (bt, a, c) -> md.set(opt)));
                    sx += sw;
                }
            } else {
                int bw = 112, bx = rx - bw;
                Draw.rounded(g, bx, y + 3, bw, 14, shapeR(14), Theme.OFF);
                Draw.centered(g, Draw.trim(md.get(), bw - 22), bx + bw / 2, y + 6, Theme.TEXT);
                Draw.text(g, "<", bx + 5, y + 6, Theme.SUB);
                Draw.text(g, ">", bx + bw - 11, y + 6, Theme.SUB);
                if (active) hits.add(new Hit(bx, y, bw, ROW, true, (bt, a, c) -> md.cycle(bt == 1 ? -1 : 1)));
            }
        } else if (s instanceof Setting.Color col) {
            Draw.text(g, col.name, lx, y + 6, Theme.TEXT);
            int sw = 12, gap = 3, count = Theme.PALETTE.length;
            int start = rx - (count * sw + (count - 1) * gap);
            for (int i = 0; i < count; i++) {
                final int pc = Theme.PALETTE[i];
                int x0 = start + i * (sw + gap);
                Draw.rounded(g, x0, y + 4, sw, 12, 3, pc);
                if (col.get() == pc) {
                    Draw.rect(g, x0 - 1, y + 3, sw + 2, 1, 0xFFFFFFFF);
                    Draw.rect(g, x0 - 1, y + 16, sw + 2, 1, 0xFFFFFFFF);
                    Draw.rect(g, x0 - 1, y + 3, 1, 14, 0xFFFFFFFF);
                    Draw.rect(g, x0 + sw, y + 3, 1, 14, 0xFFFFFFFF);
                }
                if (active) hits.add(new Hit(x0, y, sw + gap, ROW, true, (bt, a, c) -> col.set(pc)));
            }
        } else if (s instanceof Setting.Text t) {
            int bw = 110, bx = rx - bw;
            boolean ed = editing == t;
            Draw.text(g, t.name, lx, y + 6, Theme.TEXT);
            Draw.rounded(g, bx, y + 3, bw, 14, shapeR(14), ed ? Draw.alpha(accent, 0x70) : Theme.OFF);
            String shown = (t.hexOnly ? "#" : "") + (ed ? textBuf : t.get());
            boolean blink = ed && (System.currentTimeMillis() / 500) % 2 == 0;
            Draw.text(g, Draw.trim(shown, bw - 14) + (blink ? "_" : ""), bx + 6, y + 6, Theme.TEXT);
            if (t.hexOnly) {
                try {
                    int c = Integer.parseInt((ed ? textBuf : t.get()).length() == 6 ? (ed ? textBuf : t.get()) : "000000", 16);
                    Draw.rounded(g, bx - 18, y + 4, 12, 12, 3, 0xFF000000 | c);
                } catch (NumberFormatException ignored) { }
            }
            if (active) hits.add(new Hit(bx, y, bw, ROW, true, (bt, a, c) -> { commitEdit(); editing = t; textBuf = t.get(); }));
        } else if (s instanceof Setting.Action act) {
            Draw.rounded(g, lx, y + 2, w - 28, 16, shapeR(16), hover ? Draw.alpha(accent, 0x70) : Theme.OFF);
            Draw.centered(g, act.name, x + w / 2, y + 6, Theme.TEXT);
            if (active) hits.add(new Hit(lx, y, w - 28, ROW, true, (bt, a, c) -> act.run.run()));
        }
    }

    private void setNum(Setting.Num n, double mouseX) {
        float f = (float) ((mouseX - dragX) / dragW);
        f = Math.max(0f, Math.min(1f, f));
        n.set(n.min + f * (n.max - n.min));
    }

    private void commitEdit() {
        if (editing == null) return;
        Setting.Text t = editing;
        editing = null;
        t.set(textBuf);
        if (t.hexOnly) SettingsModules.STUDIO.onConfigLoaded();
    }

    private void applyBind(Mod m, int key) {
        InputConstants.Key k = key < 0 ? InputConstants.UNKNOWN : InputConstants.Type.KEYSYM.getOrCreate(key);
        m.keyMapping.setKey(k);
        KeyMapping.resetMapping();
        minecraft.options.save();
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (closing) return true;
        double mx = event.x(), my = event.y();
        listening = null;
        commitEdit();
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
        if (listening != null) {
            applyBind(listening, key == GLFW.GLFW_KEY_ESCAPE ? -1 : key);
            listening = null;
            return true;
        }
        if (editing != null) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) commitEdit();
            else if (key == GLFW.GLFW_KEY_ESCAPE) editing = null;
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !textBuf.isEmpty()) textBuf = textBuf.substring(0, textBuf.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (!search.isEmpty()) { search = ""; return true; }
            requestClose();
            return true;
        }
        if (key == KeyBindingHelper.getBoundKeyOf(WinterPvpClient.OPEN_KEY).getValue()) { requestClose(); return true; }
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
        if (editing != null) {
            if (editing.accepts(cp) && textBuf.length() < editing.maxLen) {
                textBuf += editing.hexOnly ? Character.toString(Character.toUpperCase(cp)) : Character.toString(cp);
            }
            return true;
        }
        if (listening != null) return true;
        if (cp >= 32 && cp != 127 && search.length() < 24) {
            search += Character.toString(cp);
            targetScroll = 0;
            return true;
        }
        return super.charTyped(event);
    }
}
