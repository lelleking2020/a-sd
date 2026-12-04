package dev.winterpvp.hud;

import dev.winterpvp.Notifications;
import dev.winterpvp.Tracker;
import dev.winterpvp.gui.ClickGuiScreen;
import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.modules.GuiModules;
import dev.winterpvp.modules.VisualModules;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

public final class HudManager {
    private HudManager() { }

    public static void init() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(WinterPvpClient.ID, "widgets"),
                (g, dt) -> render(g));

        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, prev -> (g, dt) -> {
            if (VisualModules.CROSSHAIR != null && VisualModules.CROSSHAIR.isEnabled()
                    && VisualModules.CROSSHAIR.render(g)) return;
            prev.render(g, dt);
        });

        wrap(VanillaHudElements.SCOREBOARD, () -> GuiModules.CLEANER.hides(GuiModules.CLEANER.scoreboard));
        wrap(VanillaHudElements.BOSS_BAR, () -> GuiModules.CLEANER.hides(GuiModules.CLEANER.bossBars));
        wrap(VanillaHudElements.STATUS_EFFECTS, () -> GuiModules.CLEANER.hides(GuiModules.CLEANER.effects));
        wrap(VanillaHudElements.ARMOR_BAR, () -> GuiModules.CLEANER.hides(GuiModules.CLEANER.armor));
        wrap(VanillaHudElements.FOOD_BAR, () -> GuiModules.CLEANER.hides(GuiModules.CLEANER.food));
    }

    private static void wrap(Identifier id, BooleanSupplier hide) {
        HudElementRegistry.replaceElement(id, prev -> (g, dt) -> {
            if (!hide.getAsBoolean()) prev.render(g, dt);
        });
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Tracker.frame(mc);
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();

        for (Mod m : new ArrayList<>(ModuleManager.ALL)) {
            if (!m.isEnabled() || !(m instanceof Overlay o)) continue;
            try { o.renderOverlay(g, w, h); }
            catch (Throwable t) { fail(m, t); }
        }
        for (Mod m : new ArrayList<>(ModuleManager.ALL)) {
            if (!m.isEnabled() || !(m instanceof HudModule hm)) continue;
            try { hm.render(g); }
            catch (Throwable t) { fail(m, t); }
        }
        if (!(mc.screen instanceof ClickGuiScreen)) Notifications.render(g, w, h);
    }

    private static void fail(Mod m, Throwable t) {
        WinterPvpClient.LOGGER.error("HUD module {} failed and was disabled", m.name, t);
        m.setEnabled(false);
    }
}
