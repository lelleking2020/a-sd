package dev.winterpvp.module;

import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.modules.*;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

public final class ModuleManager {
    public static final List<Mod> ALL = new ArrayList<>();

    private ModuleManager() { }

    public static void register(Mod m) { ALL.add(m); }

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
