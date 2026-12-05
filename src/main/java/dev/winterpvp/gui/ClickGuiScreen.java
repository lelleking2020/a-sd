package dev.winterpvp.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.winterpvp.Brand;
import dev.winterpvp.Sounds;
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
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The main menu: sidebar + stat cards + module card grid + per-module settings page. */
public class ClickGuiScreen extends Screen {
    private static int lastTab = 1;
    private static final int ROW = 20;
    private static final String[] TAB_SUB = {
            "Your starred modules, all in one place",
            "Combat utilities and fight overlays",
            "Visual tweaks, effects and indicators",
            "Settings that raise your FPS",
            "HUD widgets and interface options",
            "Theme, layout, profiles and branding",
            "Quality-of-life extras"};

    private static float offX, offY;
    private boolean dragging, resizing;
    private int tab;
    private Mod page;
    private String search = "";
    private float scroll, targetScroll, savedScroll;
    private int contentH;
    private long lastNs = System.nanoTime();
    private final long openedAt = System.currentTimeMillis();
    private long closeAt, tabChangedAt;
    private boolean closing, failed;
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
        tab = SettingsModules.EFFECTS.remember.get() ? Math.max(0, Math.min(6, lastTab)) : 1;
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
            default -> 4;
        };
    }

    private boolean inList(double my) { return my >= listTop && my < listBottom; }

    private void openPage(Mod m) {
        if (m == null) return;
        savedScroll = targetScroll;
        page = m;
        scroll = 0; targetScroll = 0;
        tabChangedAt = System.currentTimeMillis();
        Sounds.play(0.9f);
    }

    private void closePage() {
        page = null;
        scroll = savedScroll; targetScroll = savedScroll;
        tabChangedAt = System.currentTimeMillis();
        Sounds.play(0.9f);
    }

    // ------------------------------------------------------------------ render
    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (failed) { minecraft.setScreen(null); return; }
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
        try {
            renderInner(g, mx, my, e);
        } catch (Throwable t) {
            // never take the whole game down because of a menu bug
            failed = true;
            WinterPvpClient.LOGGER.error("Menu render failed", t);
        } finally {
            Draw.fade = 1f;
            try { g.disableScissor(); } catch (Throwable ignored) { }
        }
    }

    private String pingText() {
        try {
            if (minecraft.player == null || minecraft.getConnection() == null) return "-";
            PlayerInfo i = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
            return i == null ? "-" : i.getLatency() + " ms";
        } catch (Throwable t) {
            return "-";
        }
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
        int basePx = switch (L.position.get()) {
            case "Left" -> 12;
            case "Right" -> Math.max(12, width - pw - 12);
            default -> (width - pw) / 2;
        };
        int basePy = (height - ph) / 2;
        px = Math.max(2, Math.min(Math.max(2, width - pw - 2), Math.round(basePx + offX)));
        py = Math.max(2, Math.min(Math.max(2, height - ph - 2), Math.round(basePy + offY)));
        offX = px - basePx; offY = py - basePy;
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

        // ---- sidebar
        Draw.rounded(g, px, py, sidew, ph, r, Theme.sidebar());
        Draw.rect(g, px + sidew - Math.max(r, 1), py, Math.max(r, 1), ph, Theme.sidebar());
        Draw.rect(g, px + sidew - 1, py + 8, 1, ph - 16, 0x14FFFFFF);
        int lcx = px + 22, lcy = py + 24;
        Draw.rounded(g, lcx - 10, lcy - 10, 20, 20, 10, Draw.gradColor(lcx, lcy));
        Draw.snowflake(g, lcx, lcy, 5, 0xFFFFFFFF);
        Draw.text(g, Brand.NAME, px + 38, py + 15, Theme.TEXT);
        Draw.textScaled(g, "CLIENT V" + Brand.VERSION, px + 38, py + 27, accent, 0.75f, false);

        int ty = py + 48;
        for (int i = 0; i < 7; i++) {
            if (i == 5) {
                Draw.textScaled(g, "SYSTEM", px + 14, ty + 3, Theme.SUB, 0.7f, false);
                ty += 14;
            }
            drawTab(g, i, ty, mx, my);
            ty += 23;
        }

        // user card
        int ucY = py + ph - 38;
        Draw.rounded(g, px + 8, ucY, sidew - 16, 28, shapeR(28), Theme.card());
        String user = "Player";
        try { user = minecraft.getUser().getName(); } catch (Throwable ignored) { }
        Draw.rounded(g, px + 14, ucY + 6, 16, 16, 8, Draw.alpha(accent, 0x55));
        Draw.centered(g, user.isEmpty() ? "P" : user.substring(0, 1).toUpperCase(Locale.ROOT), px + 22, ucY + 10, Theme.TEXT);
        Draw.text(g, Draw.trim(user, sidew - 50), px + 36, ucY + 6, Theme.TEXT);
        Draw.textScaled(g, "RShift: close", px + 36, ucY + 17, Theme.SUB, 0.75f, false);

        // ---- header
        int cx = px + sidew + 12, cw = pw - sidew - 24;
        int hy = py + 10;
        int sbw = Math.min(130, cw / 3), sbx = cx + cw - sbw;
        Draw.rounded(g, sbx, hy, sbw, 18, shapeR(18), Theme.card());
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        if (search.isEmpty()) Draw.text(g, "Search...", sbx + 8, hy + 5, Theme.SUB);
        else Draw.text(g, Draw.trim(search, sbw - 20) + (blink ? "_" : ""), sbx + 8, hy + 5, Theme.TEXT);
        hits.add(new Hit(sbx, hy, sbw, 18, false, (b, a, c) -> { if (b == 1) search = ""; }));

        int hbw = 80, hbx = sbx - hbw - 6;
        boolean hbHover = Draw.in(mx, my, hbx, hy, hbw, 18);
        Draw.rounded(g, hbx, hy, hbw, 18, shapeR(18), Draw.alpha(Draw.gradColor(hbx + hbw / 2, hy), hbHover ? 0xFF : 0xB8));
        Draw.centered(g, "HUD Designer", hbx + hbw / 2, hy + 5, 0xFFFFFFFF);
        hits.add(new Hit(hbx, hy, hbw, 18, false, (b, a, c) -> { Sounds.play(1.0f); minecraft.setScreen(new HudEditorScreen(this)); }));

        int active = 0, total = 0, favs = 0;
        for (Mod m : ModuleManager.ALL) {
            if (m.favorite) favs++;
            if (m.toggleable) { total++; if (m.isEnabled()) active++; }
        }
        String[] chips = {
                "Res: " + minecraft.getWindow().getWidth() + "x" + minecraft.getWindow().getHeight(),
                active + " active"};
        int chipX = cx;
        for (String s : chips) {
            int cwid = Draw.width(s) + 14;
            if (chipX + cwid > hbx - 6) break;
            Draw.rounded(g, chipX, hy, cwid, 18, 9, Theme.card());
            Draw.rounded(g, chipX + 5, hy + 7, 4, 4, 2, 0xFF4ADE80);
            Draw.text(g, s, chipX + 12, hy + 5, Theme.SUB);
            chipX += cwid + 6;
        }

        // ---- hero
        int heroY = py + 38;
        String title = page != null ? page.name : search.isEmpty() ? tabName(tab) : "Search results";
        String sub = page != null ? page.description : search.isEmpty() ? TAB_SUB[tab] : "Matching module names and descriptions";
        int titleW = page != null ? cw - 130 : cw;
        Draw.textScaled(g, Draw.trim(title, (int) (titleW / 1.5f)), cx, heroY, Theme.TEXT, 1.5f, true);
        Draw.text(g, Draw.trim(sub, titleW), cx, heroY + 18, Theme.SUB);
        if (page != null) {
            final Mod pm = page;
            int bkw = 52, bkx = cx + cw - bkw;
            boolean bh2 = Draw.in(mx, my, bkx, heroY, bkw, 18);
            Draw.rounded(g, bkx, heroY, bkw, 18, shapeR(18), bh2 ? Theme.cardHover() : Theme.card());
            Draw.centered(g, "< Back", bkx + bkw / 2, heroY + 5, Theme.TEXT);
            hits.add(new Hit(bkx, heroY, bkw, 18, false, (b, a, c) -> closePage()));
            if (pm.toggleable) {
                pm.toggleAnim += ((pm.isEnabled() ? 1f : 0f) - pm.toggleAnim) * Math.min(1f, frameDt * 14f);
                int tx = bkx - 32;
                Draw.toggle(g, tx, heroY + 4, pm.toggleAnim);
                hits.add(new Hit(tx - 4, heroY, 30, 18, false, (b, a, c) -> pm.toggle()));
            }
        }

        // ---- stat cards
        int top = heroY + 32;
        if (page == null && ph >= 330) {
            String[][] stats = {
                    {"ACTIVE MODULES", String.valueOf(active)},
                    {"FAVORITES", String.valueOf(favs)},
                    {"FPS", String.valueOf(minecraft.getFps())},
                    {"PING", pingText()}};
            int gap = 6, sw = (cw - 3 * gap) / 4;
            for (int i = 0; i < 4; i++) {
                int sx = cx + i * (sw + gap);
                Draw.rounded(g, sx, top, sw, 32, shapeR(32) > 8 ? 8 : Math.max(2, r - 1), Theme.card());
                Draw.textScaled(g, stats[i][0], sx + 8, top + 6, Theme.SUB, 0.7f, false);
                Draw.textScaled(g, stats[i][1], sx + 8, top + 16, i >= 2 ? 0xFF4ADE80 : Theme.TEXT, 1.25f, true);
            }
            top += 40;
        }

        // ---- content
        listTop = top;
        listBottom = py + ph - 26;
        float maxScroll = Math.max(0, contentH - (listBottom - listTop));
        targetScroll = Math.max(0, Math.min(maxScroll, targetScroll));
        scroll += (targetScroll - scroll) * Math.min(1f, frameDt * 16f);

        float tabT = tabChangedAt == 0 ? 1f : Math.min(1f, (System.currentTimeMillis() - tabChangedAt) / (200f / L.speed.f()));
        float te = 1f - (1f - tabT) * (1f - tabT) * (1f - tabT);
        int slide = Math.round((1f - te) * 14f);
        float prevFade = Draw.fade;
        Draw.fade = prevFade * te;

        g.enableScissor(cx - 4, listTop, cx + cw + 4, listBottom);
        int startY = listTop - Math.round(scroll);
        if (page != null) {
            contentH = drawPage(g, page, cx + slide, startY, cw - slide, mx, my);
        } else {
            contentH = drawGrid(g, visibleMods(), cx + slide, startY, cw - slide, mx, my);
        }
        g.disableScissor();

        if (page == null && visibleMods().isEmpty()) {
            String msg = tab == 0 && search.isEmpty() ? "No favorites yet - click the star on any module" : "No modules found";
            Draw.centered(g, msg, cx + cw / 2, listTop + 30, Theme.SUB);
        }
        Draw.fade = prevFade;

        if (maxScroll > 0) {
            int trackH = listBottom - listTop;
            int barH = Math.max(16, (int) (trackH * (trackH / (float) Math.max(1, contentH))));
            int barY = listTop + (int) ((trackH - barH) * (scroll / maxScroll));
            Draw.accentFill(g, cx + cw + 4, barY, 3, barH);
        }
        boolean gHov = resizing || Draw.in(mx, my, px + pw - 14, py + ph - 14, 14, 14);
        int gc = gHov ? accent : Draw.alpha(Theme.SUB, 0xB0);
        for (int i = 0; i < 3; i++) Draw.rect(g, px + pw - 5 - i * 4, py + ph - 5, 2, 2, gc);
        for (int i = 0; i < 2; i++) Draw.rect(g, px + pw - 5, py + ph - 9 - i * 4, 2, 2, gc);
        Draw.rect(g, px + pw - 9, py + ph - 9, 2, 2, gc);
        if (L.footer.get()) {
            Draw.text(g, page != null ? "Esc: back" : "Click: toggle   Right click / arrow: settings   Star: favorite", cx, py + ph - 16, Theme.SUB);
            Draw.right(g, active + "/" + total + " on   " + favs + " fav", cx + cw, py + ph - 16, Theme.SUB);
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
        if (tab <= 0) {
            for (Mod m : ModuleManager.ALL) if (m.favorite) out.add(m);
            return sorted(out);
        }
        return sorted(ModuleManager.in(Category.values()[Math.min(tab, 6) - 1]));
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

    private void drawTab(GuiGraphics g, int i, int y, int mx, int my) {
        int accent = Theme.accent();
        int tx = px + 8, tw = sidew - 16, th = 20;
        boolean sel = i == tab && search.isEmpty() && page == null || (i == tab && page != null);
        boolean hov = Draw.in(mx, my, tx, y, tw, th);
        if (sel) Draw.rounded(g, tx, y, tw, th, shapeR(th), Draw.gradColor(tx + tw / 2, y));
        else if (hov) Draw.rounded(g, tx, y, tw, th, shapeR(th), 0x18FFFFFF);
        Icons.draw(g, i, tx + 11, y + 10, sel ? 0xFFFFFFFF : Theme.SUB);
        String name = tabName(i);
        Draw.text(g, name, tx + 22, y + 6, sel ? 0xFFFFFFFF : hov ? Theme.TEXT : Theme.SUB);
        if (i > 0) {
            int on = 0;
            for (Mod m : ModuleManager.in(Category.values()[i - 1])) if (m.toggleable && m.isEnabled()) on++;
            String cnt = String.valueOf(on);
            int cw2 = Draw.width(cnt) + 8, cx2 = tx + tw - 4 - cw2;
            if (on > 0 && tx + 22 + Draw.width(name) + 6 < cx2) {
                Draw.rounded(g, cx2, y + 4, cw2, 12, 6, sel ? 0x40FFFFFF : Draw.alpha(accent, 0x55));
                Draw.centered(g, cnt, cx2 + cw2 / 2, y + 6, Theme.TEXT);
            }
        }
        final int idx = i;
        hits.add(new Hit(tx, y, tw, th, false, (bt, a, c) -> {
            tab = idx; search = ""; page = null; targetScroll = 0; scroll = 0;
            tabChangedAt = System.currentTimeMillis();
            lastTab = idx;
            Sounds.play(1.1f);
        }));
    }

    private static boolean hasBind(Mod m) { return m.keyMapping != null && m.toggleable; }

    private static String[] wrap2(String s, int w1, int w2) {
        if (Draw.width(s) <= w1) return new String[]{s, ""};
        String[] words = s.split(" ");
        StringBuilder a = new StringBuilder();
        int i = 0;
        while (i < words.length) {
            String next = a.length() == 0 ? words[i] : a + " " + words[i];
            if (Draw.width(next) > w1) break;
            a = new StringBuilder(next);
            i++;
        }
        if (a.length() == 0) return new String[]{Draw.trim(s, w1), ""};
        StringBuilder b = new StringBuilder();
        for (; i < words.length; i++) b.append(b.length() == 0 ? "" : " ").append(words[i]);
        return new String[]{a.toString(), Draw.trim(b.toString(), w2)};
    }

    /** Module card grid. Returns content height. */
    private int drawGrid(GuiGraphics g, List<Mod> mods, int x, int startY, int w, int mx, int my) {
        var L = SettingsModules.LAYOUT;
        int gap = Math.max(5, L.spacing.i());
        int cols = Math.max(1, (w + gap) / (150 + gap));
        int cardW = (w - (cols - 1) * gap) / cols;
        int cardH = 58;
        int accent = Theme.accent();
        int n = mods.size();
        for (int i = 0; i < n; i++) {
            int col = i % cols, row = i / cols;
            drawCard(g, mods.get(i), x + col * (cardW + gap), startY + row * (cardH + gap), cardW, cardH, mx, my, accent);
        }
        int rows = (n + cols - 1) / cols;
        return rows == 0 ? 0 : rows * (cardH + gap) - gap;
    }

    private void drawCard(GuiGraphics g, Mod m, int x, int y, int w, int h, int mx, int my, int accent) {
        var L = SettingsModules.LAYOUT;
        float k = Math.min(1f, frameDt * 14f);
        m.toggleAnim += ((m.isEnabled() ? 1f : 0f) - m.toggleAnim) * k;
        boolean hover = Draw.in(mx, my, x, y, w, h) && inList(my);
        m.hoverAnim += ((hover ? 1f : 0f) - m.hoverAnim) * k;
        int grow = L.hoverFx.get() ? Math.round(m.hoverAnim * 1.5f) : 0;
        int r = Math.max(2, L.radius.i());
        int cx = x - grow, cy = y - grow, cw = w + 2 * grow, ch = h + 2 * grow;
        if (m.toggleable && m.toggleAnim > 0.02f) {
            Draw.rounded(g, cx - 1, cy - 1, cw + 2, ch + 2, r + 1, Draw.alpha(Draw.gradColor(x + w / 2, y), Math.round(0xA0 * m.toggleAnim)));
        } else {
            Draw.rounded(g, cx - 1, cy - 1, cw + 2, ch + 2, r + 1, 0x14FFFFFF);
        }
        Draw.rounded(g, cx, cy, cw, ch, r, Draw.mix(Theme.card(), Theme.cardHover(), m.hoverAnim));
        if (L.tint.get() && m.toggleable && m.toggleAnim > 0.02f) {
            Draw.rounded(g, cx, cy, cw, ch, r, Draw.alpha(Draw.gradColor(x + w / 2, y), Math.round(0x22 * m.toggleAnim)));
        }
        // icon badge
        int ib = 18;
        Draw.rounded(g, x + 8, y + 8, ib, ib, 5, Draw.alpha(accent, m.isEnabled() ? 0x60 : 0x30));
        Icons.draw(g, m.category.ordinal() + 1, x + 8 + ib / 2, y + 8 + ib / 2, m.isEnabled() ? 0xFFFFFFFF : Theme.SUB);
        int nameMax = w - 32 - (m.toggleable ? 34 : 10);
        Draw.text(g, Draw.trim(m.name, nameMax), x + 32, y + 13, m.isEnabled() ? Theme.TEXT : 0xFFC4C4D4);
        if (m.toggleable) Draw.toggle(g, x + w - 30, y + 11, m.toggleAnim);

        String[] d = wrap2(m.description, w - 16, w - 46);
        Draw.textScaled(g, d[0], x + 8, y + 31, Theme.SUB, 0.85f, false);
        if (!d[1].isEmpty()) Draw.textScaled(g, d[1], x + 8, y + 41, Theme.SUB, 0.85f, false);

        int n = m.settings.size() + (hasBind(m) ? 1 : 0);
        int starX = x + w - 15, chevX = x + w - 29, by = y + h - 13;
        if (n > 0) Draw.chevron(g, chevX, by + 1, false, Theme.SUB);
        Draw.star(g, starX, by, m.favorite ? 0xFFFACC15 : Draw.alpha(Theme.SUB, 0x80));

        hits.add(new Hit(x, y, w, h, true, (b, a, c) -> {
            if (b == 0 && m.toggleable) m.toggle();
            else if (n > 0) openPage(m);
        }));
        if (n > 0) hits.add(new Hit(chevX - 5, by - 3, 14, 16, true, (b, a, c) -> openPage(m)));
        hits.add(new Hit(starX - 4, by - 3, 14, 16, true, (b, a, c) -> {
            m.favorite = !m.favorite;
            Sounds.play(m.favorite ? 1.5f : 0.8f);
        }));
    }

    /** Settings page of one module. Returns content height. */
    private int drawPage(GuiGraphics g, Mod m, int x, int startY, int w, int mx, int my) {
        int n = m.settings.size() + (hasBind(m) ? 1 : 0);
        int total = n * ROW + 8;
        int r = Math.max(2, SettingsModules.LAYOUT.radius.i());
        Draw.rounded(g, x, startY, w, total, r, Theme.card());
        if (n == 0) {
            Draw.centered(g, "This module has no settings", x + w / 2, startY + 14, Theme.SUB);
            return 30;
        }
        int sy = startY + 4;
        for (Setting<?> s : m.settings) { drawSetting(g, s, x, sy, w, mx, my, true); sy += ROW; }
        if (hasBind(m)) drawBind(g, m, x, sy, w, mx, my, true);
        return total;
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
            int tw = 110, tx = rx - tw;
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
        if (event.button() == 0 && Draw.in(mx, my, px + pw - 14, py + ph - 14, 14, 14)) { resizing = true; return true; }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.in(mx, my) && (!h.clipped() || inList(my))) {
                try { h.handler().click(event.button(), mx, my); }
                catch (Throwable t) { WinterPvpClient.LOGGER.error("Menu click failed", t); }
                return true;
            }
        }
        if (event.button() == 0 && (Draw.in(mx, my, px, py, sidew, ph) || Draw.in(mx, my, px, py, pw, 36))) dragging = true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragNum != null) { setNum(dragNum, event.x()); return true; }
        if (dragging) { offX += (float) dx; offY += (float) dy; return true; }
        if (resizing) {
            var L = SettingsModules.LAYOUT;
            int oldW = pw, oldH = ph;
            L.width.set((float) ((event.x() - px) / L.scale.f()));
            L.height.set((float) ((event.y() - py) / L.scale.f()));
            int nw = Math.min(Math.round(L.width.i() * L.scale.f()), width - 12);
            int nh = Math.min(Math.round(L.height.i() * L.scale.f()), height - 12);
            offX += (nw - oldW) / 2f;
            offY += (nh - oldH) / 2f;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragNum = null; dragging = false; resizing = false;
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
            if (page != null) { closePage(); return true; }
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
            if (page != null) { page = null; scroll = 0; }
            search += Character.toString(cp);
            targetScroll = 0;
            return true;
        }
        return super.charTyped(event);
    }
}
