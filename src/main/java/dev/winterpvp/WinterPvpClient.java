package dev.winterpvp;

import com.mojang.blaze3d.platform.InputConstants;
import dev.winterpvp.gui.ClickGuiScreen;
import dev.winterpvp.hud.HudManager;
import dev.winterpvp.module.Config;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.modules.MiscModules;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WinterPvpClient implements ClientModInitializer {
    public static final String ID = "winterpvp";
    public static final Logger LOGGER = LoggerFactory.getLogger(ID);

    public static KeyMapping OPEN_KEY;
    public static KeyMapping ZOOM_KEY;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        OPEN_KEY = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.winterpvp.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        ZOOM_KEY = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.winterpvp.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, category));

        ModuleManager.init();
        Config.load();
        Tracker.register();
        HudManager.init();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (OPEN_KEY.consumeClick()) {
                if (mc.screen == null && mc.level != null) mc.setScreen(new ClickGuiScreen());
            }
            Tracker.tick(mc);
            ModuleManager.tick(mc);
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> MiscModules.sessionStart = System.currentTimeMillis());

        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            Config.save();
            ModuleManager.shutdown();
        });

        LOGGER.info("WinterPvP loaded - press Right Shift in-game to open the menu.");
    }
}
