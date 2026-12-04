package dev.winterpvp;

import dev.winterpvp.modules.SettingsModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Small UI click sounds. */
public final class Sounds {
    private Sounds() { }

    public static void toggle(boolean on) { play(on ? 1.45f : 0.8f); }

    public static void play(float pitch) {
        try {
            var e = SettingsModules.EFFECTS;
            if (e == null || !e.sounds.get() || e.volume.f() <= 0f) return;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, e.volume.f()));
        } catch (Throwable ignored) { }
    }
}
