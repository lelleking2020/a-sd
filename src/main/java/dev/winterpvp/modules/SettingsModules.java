package dev.winterpvp.modules;

import dev.winterpvp.gui.Theme;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Config;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import net.minecraft.network.chat.Component;

public final class SettingsModules {
    public static MenuTheme THEME;

    private SettingsModules() { }

    public static void register() {
        THEME = new MenuTheme();
        ModuleManager.register(THEME);
        ModuleManager.register(new Configuration());
    }

    public static class MenuTheme extends Mod {
        public final Setting.Color accent = add(new Setting.Color("Accent Color", Theme.PALETTE[0]));
        public final Setting.Bool snow = add(new Setting.Bool("Menu Snow", true));
        public final Setting.Num snowAmount = add(new Setting.Num("Snow Amount", 20, 300, 10, 110));
        public final Setting.Num dim = add(new Setting.Num("Backdrop Darkness", 0f, 1f, 0.05f, 0.6f));
        public final Setting.Bool remember = add(new Setting.Bool("Remember Last Tab", true));

        MenuTheme() { super("Menu Theme", "Colors and effects of this menu.", Category.SETTINGS, false); }
    }

    public static class Configuration extends Mod {
        Configuration() {
            super("Configuration", "Save, reload or reset everything. Auto-saves on close.", Category.SETTINGS, false);
            add(new Setting.Action("Save Now", () -> { Config.save(); say("Config saved."); }));
            add(new Setting.Action("Reload From Disk", () -> { Config.load(); say("Config reloaded."); }));
            add(new Setting.Action("Reset Everything To Default", () -> { Config.resetAll(); say("All modules reset."); }));
        }

        private void say(String s) {
            if (mc.player != null) mc.player.displayClientMessage(Component.literal("\u00a7b[WinterPvP] \u00a7f" + s), false);
        }
    }
}
