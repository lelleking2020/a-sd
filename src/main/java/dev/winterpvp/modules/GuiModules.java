package dev.winterpvp.modules;

import dev.winterpvp.Brand;
import dev.winterpvp.gui.Draw;
import net.minecraft.client.gui.GuiGraphics;
import dev.winterpvp.gui.HudEditorScreen;
import dev.winterpvp.hud.HudModule;
import dev.winterpvp.hud.TextHud;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import net.minecraft.util.Mth;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class GuiModules {
    public static HudStyle STYLE;
    public static HudCleaner CLEANER;

    private GuiModules() { }

    public static void register() {
        STYLE = new HudStyle();
        CLEANER = new HudCleaner();
        ModuleManager.register(STYLE);
        ModuleManager.register(CLEANER);
        ModuleManager.register(new Watermark());
        ModuleManager.register(new Coordinates());
        ModuleManager.register(new Direction());
        ModuleManager.register(new Speed());
        ModuleManager.register(new Clock());
        ModuleManager.register(new ServerAddress());
    }

    public static int radius() { return STYLE == null ? 2 : STYLE.radius.i(); }
    public static int hudBg() { return Draw.alpha(0x0B1220, (int) ((STYLE == null ? 0.45f : STYLE.opacity.f()) * 255)); }

    // ------------------------------------------------------------------ Global HUD style
    public static class HudStyle extends Mod {
        final Setting.Num opacity = add(new Setting.Num("Background Opacity", 0f, 1f, 0.05f, 0.45f));
        final Setting.Num radius = add(new Setting.Num("Corner Radius", 0, 4, 1, 2));

        HudStyle() {
            super("HUD Style", "Look of every HUD widget, plus the layout editor.", Category.GUI, false);
            add(new Setting.Action("Edit HUD Layout (drag widgets)", () -> mc.setScreen(new HudEditorScreen(mc.screen))));
            add(new Setting.Action("Reset HUD Positions", () -> {
                for (Mod m : ModuleManager.ALL) if (m instanceof HudModule h) h.resetPos();
            }));
        }
    }

    // ------------------------------------------------------------------ Hide vanilla HUD parts
    public static class HudCleaner extends Mod {
        public final Setting.Bool scoreboard = add(new Setting.Bool("Hide Scoreboard", true));
        public final Setting.Bool bossBars = add(new Setting.Bool("Hide Boss Bars", false));
        public final Setting.Bool effects = add(new Setting.Bool("Hide Vanilla Effect Icons", false));
        public final Setting.Bool armor = add(new Setting.Bool("Hide Armor Bar", false));
        public final Setting.Bool food = add(new Setting.Bool("Hide Food Bar", false));

        HudCleaner() { super("HUD Cleaner", "Hide vanilla HUD parts you replaced with widgets.", Category.GUI); }

        public boolean hides(Setting.Bool option) { return isEnabled() && option.get(); }
    }

    // ------------------------------------------------------------------ Info widgets
    public static class Coordinates extends TextHud {
        final Setting.Bool decimals = add(new Setting.Bool("Decimals", false));

        Coordinates() { super("Coordinates", "Your XYZ position.", Category.GUI, 6, 102); }

        @Override protected String text() {
            if (mc.player == null) return "XYZ: -";
            return decimals.get()
                    ? String.format("XYZ: %.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ())
                    : String.format("XYZ: %d %d %d", mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
        }
    }

    public static class Direction extends TextHud {
        Direction() { super("Direction", "Facing direction and yaw.", Category.GUI, 6, 118); }

        @Override protected String text() {
            if (mc.player == null) return "Facing: -";
            String n = mc.player.getDirection().getName();
            return String.format("Facing: %s%s (%.0f)", Character.toUpperCase(n.charAt(0)), n.substring(1),
                    Mth.wrapDegrees(mc.player.getYRot()));
        }
    }

    public static class Speed extends TextHud {
        Speed() { super("Speed", "Horizontal speed in blocks per second.", Category.GUI, 6, 134); }

        @Override protected String text() {
            if (mc.player == null) return "Speed: -";
            double dx = mc.player.getX() - mc.player.xo, dz = mc.player.getZ() - mc.player.zo;
            return String.format("Speed: %.1f b/s", Math.sqrt(dx * dx + dz * dz) * 20.0);
        }
    }

    public static class Clock extends TextHud {
        final Setting.Bool h24 = add(new Setting.Bool("24 Hour", true));
        final Setting.Bool seconds = add(new Setting.Bool("Seconds", false));
        final Setting.Bool date = add(new Setting.Bool("Show Date", false));

        Clock() { super("Clock", "Real-world time.", Category.GUI, 6, 150); }

        @Override protected String text() {
            String pattern = (h24.get() ? "HH:mm" : "hh:mm") + (seconds.get() ? ":ss" : "") + (h24.get() ? "" : " a");
            return java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern((date.get() ? "dd MMM  " : "") + pattern));
        }
    }

    // ------------------------------------------------------------------ Branding watermark
    public static class Watermark extends HudModule {
        Watermark() {
            super("Watermark", "Small branded label with an animated gradient.", Category.GUI, RIGHT_X, 4, true);
            defaultOn();
        }

        @Override protected int contentWidth() { return Draw.width(Brand.NAME) + 12; }
        @Override protected int contentHeight() { return 15; }

        @Override protected void draw(GuiGraphics g) {
            Draw.gx = 0; Draw.gy = 0; Draw.gw = contentWidth(); Draw.gh = 1;
            String n = Brand.NAME;
            int x = 6;
            for (int i = 0; i < n.length(); i++) {
                String ch = String.valueOf(n.charAt(i));
                int c = dev.winterpvp.gui.Theme.accentAt(i / (float) Math.max(1, n.length() - 1));
                Draw.text(g, ch, x, 4, c | 0xFF000000);
                x += Draw.width(ch);
            }
            Draw.accentFill(g, 4, contentHeight() - 2, contentWidth() - 8, 1);
        }
    }

    public static class ServerAddress extends TextHud {
        ServerAddress() { super("Server Address", "IP of the server you are on.", Category.GUI, 6, 182); }

        @Override protected String text() {
            var sd = mc.getCurrentServer();
            return sd == null ? "Singleplayer" : sd.ip;
        }
    }
}
