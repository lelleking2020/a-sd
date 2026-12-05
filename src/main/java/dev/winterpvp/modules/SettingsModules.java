package dev.winterpvp.modules;

import dev.winterpvp.Notifications;
import dev.winterpvp.gui.Theme;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Config;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;

import java.util.List;

public final class SettingsModules {
    public static ThemeStudio STUDIO;
    public static GuiLayout LAYOUT;
    public static Effects EFFECTS;
    public static ConfigManager CONFIGS;

    private SettingsModules() { }

    public static void register() {
        STUDIO = new ThemeStudio();
        LAYOUT = new GuiLayout();
        EFFECTS = new Effects();
        CONFIGS = new ConfigManager();
        ModuleManager.register(STUDIO);
        ModuleManager.register(LAYOUT);
        ModuleManager.register(EFFECTS);
        ModuleManager.register(CONFIGS);
    }

    // ------------------------------------------------------------------ Theme Studio
    public static class ThemeStudio extends Mod {
        public final Setting.Mode preset, tone, direction;
        public final Setting.Num r1, g1, b1, r2, g2, b2, intensity, speed, transparency;
        public final Setting.Text hex1, hex2;
        public final Setting.Bool animated;
        private boolean syncing;

        ThemeStudio() {
            super("Theme Studio", "Presets, RGB / HEX pickers and gradients for the whole client.", Category.SETTINGS, false);
            String[] names = new String[Theme.PRESETS.length + 1];
            for (int i = 0; i < Theme.PRESETS.length; i++) names[i] = Theme.PRESETS[i].name();
            names[names.length - 1] = "Custom";
            Theme.Preset p0 = Theme.PRESETS[0];

            preset = add(new Setting.Mode("Theme Preset", p0.name(), names));
            tone = add(new Setting.Mode("Panel Tone", p0.tone(), "Charcoal", "Slate", "Black", "Plum"));
            r1 = add(new Setting.Num("Primary Red", 0, 255, 1, p0.a1() >> 16 & 255));
            g1 = add(new Setting.Num("Primary Green", 0, 255, 1, p0.a1() >> 8 & 255));
            b1 = add(new Setting.Num("Primary Blue", 0, 255, 1, p0.a1() & 255));
            hex1 = add(new Setting.Text("Primary HEX", String.format("%06X", p0.a1()), 6, true));
            r2 = add(new Setting.Num("Secondary Red", 0, 255, 1, p0.a2() >> 16 & 255));
            g2 = add(new Setting.Num("Secondary Green", 0, 255, 1, p0.a2() >> 8 & 255));
            b2 = add(new Setting.Num("Secondary Blue", 0, 255, 1, p0.a2() & 255));
            hex2 = add(new Setting.Text("Secondary HEX", String.format("%06X", p0.a2()), 6, true));
            direction = add(new Setting.Mode("Gradient Direction", "Horizontal", "Horizontal", "Vertical", "Diagonal"));
            intensity = add(new Setting.Num("Gradient Intensity", 0f, 1f, 0.05f, 1f));
            animated = add(new Setting.Bool("Animated Gradient", true));
            speed = add(new Setting.Num("Gradient Speed", 0.2f, 4f, 0.1f, 1f));
            transparency = add(new Setting.Num("Accent Transparency", 0.3f, 1f, 0.05f, 1f));

            preset.onChange = v -> { if (!v.equals("Custom")) applyPreset(v); };
            for (Setting.Num n : new Setting.Num[]{r1, g1, b1, r2, g2, b2}) {
                n.onChange = v -> { if (!syncing) { updateHex(); preset.setSilent("Custom"); } };
            }
            hex1.onChange = v -> { if (!syncing) { fromHex(v, r1, g1, b1); preset.setSilent("Custom"); } };
            hex2.onChange = v -> { if (!syncing) { fromHex(v, r2, g2, b2); preset.setSilent("Custom"); } };
        }

        public int color1() { return 0xFF000000 | (r1.i() << 16) | (g1.i() << 8) | b1.i(); }
        public int color2() { return 0xFF000000 | (r2.i() << 16) | (g2.i() << 8) | b2.i(); }

        private void applyPreset(String name) {
            for (Theme.Preset p : Theme.PRESETS) {
                if (!p.name().equals(name)) continue;
                syncing = true;
                r1.set((float) (p.a1() >> 16 & 255)); g1.set((float) (p.a1() >> 8 & 255)); b1.set((float) (p.a1() & 255));
                r2.set((float) (p.a2() >> 16 & 255)); g2.set((float) (p.a2() >> 8 & 255)); b2.set((float) (p.a2() & 255));
                tone.set(p.tone());
                syncing = false;
                updateHex();
                return;
            }
        }

        private void updateHex() {
            hex1.setSilent(String.format("%06X", color1() & 0xFFFFFF));
            hex2.setSilent(String.format("%06X", color2() & 0xFFFFFF));
        }

        private void fromHex(String v, Setting.Num r, Setting.Num g, Setting.Num b) {
            if (v == null || v.length() != 6) return;
            try {
                int c = Integer.parseInt(v, 16);
                syncing = true;
                r.set((float) (c >> 16 & 255)); g.set((float) (c >> 8 & 255)); b.set((float) (c & 255));
                syncing = false;
            } catch (NumberFormatException ignored) { syncing = false; }
        }

        @Override public void onConfigLoaded() { updateHex(); }
    }

    // ------------------------------------------------------------------ GUI layout
    public static class GuiLayout extends Mod {
        public final Setting.Num width = add(new Setting.Num("GUI Width", 420, 1000, 10, 640));
        public final Setting.Num height = add(new Setting.Num("GUI Height", 260, 700, 10, 380));
        public final Setting.Num scale = add(new Setting.Num("GUI Scale", 0.8f, 1.3f, 0.05f, 1f));
        public final Setting.Num radius = add(new Setting.Num("Corner Radius", 0, 10, 1, 6));
        public final Setting.Num opacity = add(new Setting.Num("Panel Opacity", 0.5f, 1f, 0.05f, 0.97f));
        public final Setting.Num spacing = add(new Setting.Num("Module Spacing", 0, 12, 1, 6));
        public final Setting.Num sidebar = add(new Setting.Num("Sidebar Width", 96, 170, 2, 120));
        public final Setting.Num iconSize = add(new Setting.Num("Icon Size", 5, 10, 1, 7));
        public final Setting.Num shadow = add(new Setting.Num("Shadow Intensity", 0f, 1f, 0.1f, 0.7f));
        public final Setting.Num glow = add(new Setting.Num("Glow Intensity", 0f, 1f, 0.1f, 0.4f));
        public final Setting.Num border = add(new Setting.Num("Border Thickness", 0, 3, 1, 1));
        public final Setting.Mode shape = add(new Setting.Mode("Button Shape", "Rounded", "Rounded", "Pill", "Square"));
        public final Setting.Num speed = add(new Setting.Num("Animation Speed", 0.5f, 2.5f, 0.1f, 1f));
        public final Setting.Bool fadeFx = add(new Setting.Bool("Fade Effect", true));
        public final Setting.Bool scaleFx = add(new Setting.Bool("Scale Effect", true));
        public final Setting.Bool hoverFx = add(new Setting.Bool("Hover Scaling", true));
        public final Setting.Bool descriptions = add(new Setting.Bool("Show Descriptions", true));
        public final Setting.Bool tint = add(new Setting.Bool("Enabled Card Tint", true));
        public final Setting.Bool topLine = add(new Setting.Bool("Top Gradient Line", true));
        public final Setting.Bool footer = add(new Setting.Bool("Footer Stats", true));
        public final Setting.Bool chips = add(new Setting.Bool("Inline Option Chips", true));
        public final Setting.Mode sort = add(new Setting.Mode("Sort Modules", "Default", "Default", "A-Z", "Enabled First"));
        public final Setting.Mode position = add(new Setting.Mode("Menu Position", "Center", "Center", "Left", "Right"));

        GuiLayout() { super("GUI Layout", "Size, shape, shadows, glow and animation of this menu.", Category.SETTINGS, false); }
    }

    // ------------------------------------------------------------------ Effects & branding
    public static class Effects extends Mod {
        public final Setting.Bool snow = add(new Setting.Bool("Menu Snow", true));
        public final Setting.Num snowAmount = add(new Setting.Num("Snow Amount", 20, 300, 10, 110));
        public final Setting.Num dim = add(new Setting.Num("Backdrop Darkness", 0f, 1f, 0.05f, 0.6f));
        public final Setting.Bool notifications = add(new Setting.Bool("Notifications", true));
        public final Setting.Bool sounds = add(new Setting.Bool("Toggle Sounds", true));
        public final Setting.Num volume = add(new Setting.Num("Sound Volume", 0f, 1f, 0.05f, 0.6f));
        public final Setting.Bool customMenu = add(new Setting.Bool("Custom Main Menu", false));
        public final Setting.Bool loadingScreen = add(new Setting.Bool("Animated Loading Screen", true));
        public final Setting.Bool remember = add(new Setting.Bool("Remember Last Tab", true));

        Effects() { super("Effects & Branding", "Snow, backdrop, toast notifications and the optional custom main menu.", Category.SETTINGS, false); }
    }

    // ------------------------------------------------------------------ Config manager
    public static class ConfigManager extends Mod {
        public final Setting.Text profile = add(new Setting.Text("Profile Name", "default", 16, false));

        ConfigManager() {
            super("Config Manager", "Save, load and share complete setups.", Category.SETTINGS, false);
            add(new Setting.Action("Save Profile", () -> {
                Config.saveProfile(profile.get());
                Notifications.info("Profile saved", Config.cleanName(profile.get()));
            }));
            add(new Setting.Action("Load Profile", () -> {
                boolean ok = Config.loadProfile(profile.get());
                Notifications.push(ok ? "Profile loaded" : "No such profile", Config.cleanName(profile.get()),
                        ok ? 0xFF4ADE80 : 0xFFF87171);
            }));
            add(new Setting.Action("Delete Profile", () -> {
                boolean ok = Config.deleteProfile(profile.get());
                Notifications.push(ok ? "Profile deleted" : "No such profile", Config.cleanName(profile.get()),
                        ok ? 0xFFFACC15 : 0xFFF87171);
            }));
            add(new Setting.Action("Show Saved Profiles", () -> {
                List<String> l = Config.listProfiles();
                Notifications.info("Profiles", l.isEmpty() ? "none yet" : String.join(", ", l));
            }));
            add(new Setting.Action("Export Setup To Clipboard", () -> {
                Config.exportClipboard();
                Notifications.info("Exported", "Copied to clipboard");
            }));
            add(new Setting.Action("Import Setup From Clipboard", () -> {
                boolean ok = Config.importClipboard();
                Notifications.push(ok ? "Imported" : "Import failed", ok ? "Setup applied" : "Clipboard is not a setup",
                        ok ? 0xFF4ADE80 : 0xFFF87171);
            }));
            add(new Setting.Action("Save Now", () -> { Config.save(); Notifications.info("Saved", "Main config written"); }));
            add(new Setting.Action("Reset Everything To Default", () -> { Config.resetAll(); Notifications.info("Reset", "All modules defaulted"); }));
        }
    }
}
