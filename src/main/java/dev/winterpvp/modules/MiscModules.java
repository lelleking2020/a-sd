package dev.winterpvp.modules;

import dev.winterpvp.hud.HudModule;
import dev.winterpvp.hud.TextHud;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class MiscModules {
    public static long sessionStart = System.currentTimeMillis();

    private MiscModules() { }

    public static void register() {
        ModuleManager.register(new ToggleSneak());
        ModuleManager.register(new QuickRespawn());
        ModuleManager.register(new DeathCoordinates());
        ModuleManager.register(new SessionTimer());
        ModuleManager.register(new DurabilityWarning());
    }

    public static class ToggleSneak extends Mod {
        private Boolean backup;

        ToggleSneak() { super("Toggle Sneak", "Sneak key becomes a toggle.", Category.MISC); }

        @Override public void onTick() {
            if (backup == null) backup = mc.options.toggleCrouch().get();
            if (!mc.options.toggleCrouch().get()) mc.options.toggleCrouch().set(true);
        }

        private void restore() { if (backup != null) { mc.options.toggleCrouch().set(backup); backup = null; } }
        @Override public void onDisable() { restore(); }
        @Override public void onShutdown() { restore(); }
    }

    public static class QuickRespawn extends Mod {
        final Setting.Num delay = add(new Setting.Num("Delay (ticks)", 0, 60, 5, 10));
        private int ticks;

        QuickRespawn() { super("Quick Respawn", "Skips the death screen automatically.", Category.MISC); }

        @Override public void onTick() {
            if (mc.screen instanceof DeathScreen) {
                if (++ticks >= delay.i()) { mc.player.respawn(); ticks = 0; }
            } else ticks = 0;
        }
    }

    public static class DeathCoordinates extends Mod {
        private boolean wasDead;

        DeathCoordinates() { super("Death Coordinates", "Prints where you died in chat.", Category.MISC); }

        @Override public void onTick() {
            boolean dead = mc.player.isDeadOrDying();
            if (dead && !wasDead) {
                mc.player.displayClientMessage(Component.literal(String.format(
                        "\u00a7b[WinterPvP] \u00a7fYou died at \u00a7e%d, %d, %d",
                        mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ())), false);
            }
            wasDead = dead;
        }
    }

    public static class SessionTimer extends TextHud {
        SessionTimer() { super("Session Timer", "Time since you joined this world or server.", Category.MISC, 6, 166); }

        @Override protected String text() {
            long s = (System.currentTimeMillis() - sessionStart) / 1000;
            return String.format("Session: %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
        }
    }

    public static class DurabilityWarning extends TextHud {
        final Setting.Num threshold = add(new Setting.Num("Warn Below %", 5, 50, 5, 15));
        private static final String[] NAMES = {"Helmet", "Chestplate", "Leggings", "Boots", "Held item"};
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        private boolean any;

        DurabilityWarning() {
            super("Durability Warning", "Warns when gear is about to break.", Category.MISC, CENTER_X, midY(108), 0xFFFCA5A5);
        }

        @Override protected boolean visible() { return any; }

        @Override protected String text() {
            StringBuilder sb = new StringBuilder();
            if (mc.player != null) {
                for (int i = 0; i < 5; i++) {
                    ItemStack st = i < 4 ? mc.player.getItemBySlot(SLOTS[i]) : mc.player.getMainHandItem();
                    if (st.isEmpty() || !st.isDamageableItem()) continue;
                    int pct = 100 - st.getDamageValue() * 100 / Math.max(1, st.getMaxDamage());
                    if (pct < threshold.i()) {
                        if (sb.length() > 0) sb.append('\n');
                        sb.append("! ").append(NAMES[i]).append(" at ").append(pct).append('%');
                    }
                }
            }
            any = sb.length() > 0;
            if (!any && HudModule.EDITING) return "! Durability warning";
            return sb.toString();
        }
    }
}
