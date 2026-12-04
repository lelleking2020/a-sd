package dev.winterpvp.modules;

import dev.winterpvp.gui.Draw;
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
        ModuleManager.register(new Coordinates());
        ModuleManager.register(new Direction());
        ModuleManager.register(new Speed());
        ModuleManager.register(new Clock());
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

        Clock() { super("Clock", "Real-world time.", Category.GUI, 6, 150); }

        @Override protected String text() {
            String pattern = (h24.get() ? "HH:mm" : "hh:mm") + (seconds.get() ? ":ss" : "") + (h24.get() ? "" : " a");
            return LocalTime.now().format(DateTimeFormatter.ofPattern(pattern));
        }
    }
}
