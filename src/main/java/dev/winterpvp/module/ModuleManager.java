package dev.winterpvp.module;

import com.mojang.blaze3d.platform.InputConstants;
import dev.winterpvp.Brand;
import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.modules.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ModuleManager {
    public static final List<Mod> ALL = new ArrayList<>();

    private ModuleManager() { }

    public static String slug(String name) { return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"); }

    public static void register(Mod m) {
        ALL.add(m);
        if (m.toggleable && Brand.keyCategory != null) {
            m.keyMapping = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.winterpvp.toggle." + slug(m.name), InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, Brand.keyCategory));
        }
    }

    public static void init() {
        PvpModules.register();
        VisualModules.register();
        PerformanceModules.register();
        GuiModules.register();
        SettingsModules.register();
        MiscModules.register();
    }

    public static List<Mod> in(Category c) {
        List<Mod> out = new ArrayList<>();
        for (Mod m : ALL) if (m.category == c) out.add(m);
        return out;
    }

    public static void pollKeys(Minecraft mc) {
        for (Mod m : ALL) {
            if (m.keyMapping == null) continue;
            while (m.keyMapping.consumeClick()) {
                if (mc.screen == null && mc.level != null && m.toggleable) m.toggle();
            }
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        for (Mod m : new ArrayList<>(ALL)) {
            if (!m.isEnabled()) continue;
            try { m.onTick(); }
            catch (Throwable t) {
                WinterPvpClient.LOGGER.error("Module {} crashed and was disabled", m.name, t);
                m.setEnabled(false);
            }
        }
    }

    public static void shutdown() {
        for (Mod m : ALL) { try { m.onShutdown(); } catch (Throwable ignored) { } }
    }
}
