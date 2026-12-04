package dev.winterpvp.modules;

import dev.winterpvp.Tracker;
import dev.winterpvp.gui.Draw;
import dev.winterpvp.gui.Theme;
import dev.winterpvp.hud.HudModule;
import dev.winterpvp.hud.TextHud;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.winterpvp.hud.Overlay;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class PvpModules {
    private PvpModules() { }

    public static void register() {
        ModuleManager.register(new Keystrokes());
        ModuleManager.register(new CpsCounter());
        ModuleManager.register(new ReachDisplay());
        ModuleManager.register(new ComboCounter());
        ModuleManager.register(new TargetHud());
        ModuleManager.register(new ArmorStatus());
        ModuleManager.register(new ItemCounter());
        ModuleManager.register(new PotionStatus());
        ModuleManager.register(new CooldownBar());
        ModuleManager.register(new PearlCooldown());
        ModuleManager.register(new HitSound());
        ModuleManager.register(new KillDeathStats());
        ModuleManager.register(new CombatTimer());
        ModuleManager.register(new AutoGG());
        ModuleManager.register(new TotemAnimation());
        ModuleManager.register(new TotemPopCounter());
        ModuleManager.register(new ToggleSprint());
    }

    // ------------------------------------------------------------------ Keystrokes
    public static class Keystrokes extends HudModule {
        final Setting.Num size = add(new Setting.Num("Key Size", 18, 32, 2, 22));
        final Setting.Bool mouse = add(new Setting.Bool("Mouse Buttons", true));
        final Setting.Bool space = add(new Setting.Bool("Space Bar", true));
        final Setting.Bool showCps = add(new Setting.Bool("Show CPS", true));
        final Setting.Color pressed = add(new Setting.Color("Pressed Color", Theme.PALETTE[0]));

        Keystrokes() {
            super("Keystrokes", "WASD, jump and mouse buttons with live CPS.", Category.PVP, 6, 150, false);
            defaultOn();
        }

        private int k() { return size.i(); }
        private int mh() { return Math.max(k(), 22); }

        @Override protected int contentWidth() { return k() * 3 + 4; }
        @Override protected int contentHeight() {
            int h = 2 * k() + 2;
            if (mouse.get()) h += 2 + mh();
            if (space.get()) h += 2 + 12;
            return h;
        }

        private void key(GuiGraphics g, int x, int y, int w, int h, boolean down, String label, String sub) {
            Draw.rounded(g, x, y, w, h, 2, down ? Draw.alpha(pressed.get(), 0xCC) : 0x90101828);
            int tc = down ? 0xFF0B1220 : 0xFFEAF4FF;
            if (sub == null) {
                if (!label.isEmpty()) Draw.text(g, label, x + (w - Draw.width(label)) / 2, y + (h - 8) / 2, tc, false);
                else Draw.rect(g, x + w / 2 - 8, y + h / 2 - 1, 16, 2, tc);
            } else {
                Draw.text(g, label, x + (w - Draw.width(label)) / 2, y + (h - 17) / 2, tc, false);
                Draw.text(g, sub, x + (w - Draw.width(sub)) / 2, y + (h - 17) / 2 + 9, tc, false);
            }
        }

        @Override protected void draw(GuiGraphics g) {
            int k = k();
            var o = mc.options;
            key(g, k + 2, 0, k, k, o.keyUp.isDown(), "W", null);
            key(g, 0, k + 2, k, k, o.keyLeft.isDown(), "A", null);
            key(g, k + 2, k + 2, k, k, o.keyDown.isDown(), "S", null);
            key(g, 2 * k + 4, k + 2, k, k, o.keyRight.isDown(), "D", null);
            int y = 2 * k + 4;
            if (mouse.get()) {
                int w = (3 * k + 2) / 2;
                key(g, 0, y, w, mh(), o.keyAttack.isDown(), "LMB", showCps.get() ? String.valueOf(Tracker.leftCps()) : null);
                key(g, w + 2, y, 3 * k + 4 - w - 2, mh(), o.keyUse.isDown(), "RMB", showCps.get() ? String.valueOf(Tracker.rightCps()) : null);
                y += mh() + 2;
            }
            if (space.get()) key(g, 0, y, 3 * k + 4, 12, o.keyJump.isDown(), "", null);
        }
    }

    // ------------------------------------------------------------------ CPS
    public static class CpsCounter extends TextHud {
        final Setting.Mode mode = add(new Setting.Mode("Display", "Both", "Both", "Left", "Right"));

        CpsCounter() {
            super("CPS Counter", "Clicks per second (left | right).", Category.PVP, 6, 6);
            defaultOn();
        }

        @Override protected String text() {
            int l = Tracker.leftCps(), r = Tracker.rightCps();
            return switch (mode.get()) {
                case "Left" -> l + " CPS";
                case "Right" -> r + " CPS";
                default -> l + " | " + r + " CPS";
            };
        }
    }

    // ------------------------------------------------------------------ Reach
    public static class ReachDisplay extends TextHud {
        ReachDisplay() { super("Reach Display", "Distance of your last hit.", Category.PVP, 6, 22); }

        @Override protected String text() {
            return Tracker.lastReach < 0 ? "Reach: -" : String.format("Reach: %.2f", Tracker.lastReach);
        }
    }

    // ------------------------------------------------------------------ Combo
    public static class ComboCounter extends TextHud {
        ComboCounter() { super("Combo Counter", "Consecutive hits without being hit back.", Category.PVP, 6, 38); }

        @Override protected String text() { return "Combo: " + Tracker.combo; }
    }

    // ------------------------------------------------------------------ Target HUD
    public static class TargetHud extends HudModule {
        final Setting.Num hold = add(new Setting.Num("Hold Time (s)", 1, 10, 1, 3));
        final Setting.Bool info = add(new Setting.Bool("Distance & Armor", true));

        TargetHud() {
            super("Target HUD", "Health of the player you are fighting.", Category.PVP, CENTER_X, midY(36), true);
            defaultOn();
        }

        private LivingEntity target() {
            Entity e = mc.crosshairPickEntity;
            if (e instanceof LivingEntity le && le != mc.player) return le;
            LivingEntity t = Tracker.target;
            if (t != null && t.isAlive() && !t.isRemoved()
                    && System.currentTimeMillis() - Tracker.targetMs < hold.i() * 1000L) return t;
            return null;
        }

        @Override protected boolean visible() { return target() != null; }
        @Override protected int contentWidth() { return 122; }
        @Override protected int contentHeight() { return info.get() ? 36 : 26; }

        @Override protected void draw(GuiGraphics g) {
            LivingEntity t = target();
            String name = "Target";
            float hp = 20, max = 20;
            if (t != null) { name = t.getName().getString(); hp = t.getHealth(); max = Math.max(1f, t.getMaxHealth()); }
            Draw.text(g, Draw.trim(name, 66), 5, 4, 0xFFEAF4FF);
            String hs = String.format("%.1f/%.0f", hp, max);
            Draw.right(g, hs, 117, 4, 0xFF8FA6C4);
            float f = Math.max(0f, Math.min(1f, hp / max));
            Draw.rounded(g, 5, 16, 112, 5, 2, 0xFF0A101C);
            Draw.rounded(g, 5, 16, Math.max(2, Math.round(112 * f)), 5, 2, Draw.mix(0xFFEF4444, 0xFF4ADE80, f));
            if (info.get()) {
                String d = t == null ? "-" : String.format("%.1f", t.distanceTo(mc.player));
                String a = t == null ? "-" : String.valueOf(t.getArmorValue());
                Draw.text(g, "Dist " + d + "   Armor " + a, 5, 25, 0xFF8FA6C4);
            }
        }
    }

    // ------------------------------------------------------------------ Armor status
    public static class ArmorStatus extends HudModule {
        static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        final Setting.Mode layout = add(new Setting.Mode("Layout", "Vertical", "Vertical", "Horizontal"));
        final Setting.Bool held = add(new Setting.Bool("Show Held Item", true));
        final Setting.Bool text = add(new Setting.Bool("Durability %", true));

        ArmorStatus() {
            super("Armor Status", "Armor and held item with durability.", Category.PVP, RIGHT_X, 90, true);
            defaultOn();
        }

        private int slots() { return 4 + (held.get() ? 1 : 0); }
        private boolean vertical() { return layout.is("Vertical"); }

        @Override protected int contentWidth() {
            return vertical() ? 24 + (text.get() ? 34 : 0) : slots() * 18 + 4;
        }
        @Override protected int contentHeight() {
            return vertical() ? slots() * 18 + 2 : 20 + (text.get() ? 10 : 0);
        }

        private ItemStack stackAt(int i) {
            if (mc.player == null) return ItemStack.EMPTY;
            return i < 4 ? mc.player.getItemBySlot(SLOTS[i]) : mc.player.getMainHandItem();
        }

        @Override protected void draw(GuiGraphics g) {
            for (int i = 0; i < slots(); i++) {
                ItemStack st = stackAt(i);
                int x = vertical() ? 2 : 2 + i * 18;
                int y = vertical() ? 1 + i * 18 : 2;
                if (!st.isEmpty()) {
                    g.renderItem(st, x, y);
                    g.renderItemDecorations(Draw.font(), st, x, y);
                    if (text.get() && st.isDamageableItem()) {
                        int pct = 100 - st.getDamageValue() * 100 / Math.max(1, st.getMaxDamage());
                        int col = Draw.mix(0xFFEF4444, 0xFF4ADE80, pct / 100f);
                        if (vertical()) Draw.text(g, pct + "%", 24, y + 5, col);
                        else Draw.text(g, pct + "%", x + 8 - Draw.width(pct + "%") / 2, 20, col);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ Item counter
    public static class ItemCounter extends HudModule {
        final Setting.Bool totems = add(new Setting.Bool("Totems", true));
        final Setting.Bool gapples = add(new Setting.Bool("Golden Apples", true));
        final Setting.Bool crystals = add(new Setting.Bool("End Crystals", true));
        final Setting.Bool pearls = add(new Setting.Bool("Ender Pearls", true));
        final Setting.Bool obsidian = add(new Setting.Bool("Obsidian", false));
        final Setting.Bool cobwebs = add(new Setting.Bool("Cobwebs", false));
        final Setting.Mode layout = add(new Setting.Mode("Layout", "Vertical", "Vertical", "Horizontal"));

        private ItemStack[] icons;

        ItemCounter() { super("Item Counter", "Counts key PvP items in your inventory.", Category.PVP, RIGHT_X, 190, true); }

        private int n() {
            int n = 0;
            for (Setting.Bool b : new Setting.Bool[]{totems, gapples, crystals, pearls, obsidian, cobwebs}) if (b.get()) n++;
            return n;
        }

        @Override protected int contentWidth() { return layout.is("Vertical") ? 38 : Math.max(1, n()) * 30 + 4; }
        @Override protected int contentHeight() { return layout.is("Vertical") ? Math.max(1, n()) * 18 + 2 : 32; }

        @Override protected void draw(GuiGraphics g) {
            if (icons == null) icons = new ItemStack[]{
                    new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.END_CRYSTAL),
                    new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.OBSIDIAN), new ItemStack(Items.COBWEB)};
            int[] counts = {
                    Tracker.countItems(mc, Items.TOTEM_OF_UNDYING),
                    Tracker.countItems(mc, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE),
                    Tracker.countItems(mc, Items.END_CRYSTAL),
                    Tracker.countItems(mc, Items.ENDER_PEARL),
                    Tracker.countItems(mc, Items.OBSIDIAN),
                    Tracker.countItems(mc, Items.COBWEB)};
            boolean[] on = {totems.get(), gapples.get(), crystals.get(), pearls.get(), obsidian.get(), cobwebs.get()};
            boolean vert = layout.is("Vertical");
            int idx = 0;
            for (int i = 0; i < 6; i++) {
                if (!on[i]) continue;
                int x = vert ? 2 : 2 + idx * 30;
                int y = vert ? 1 + idx * 18 : 2;
                g.renderItem(icons[i], x, y);
                String c = String.valueOf(counts[i]);
                int col = counts[i] == 0 ? 0xFF6B7C97 : 0xFFEAF4FF;
                if (vert) Draw.text(g, c, 22, y + 5, col);
                else Draw.text(g, c, x + 8 - Draw.width(c) / 2, 20, col);
                idx++;
            }
        }
    }

    // ------------------------------------------------------------------ Potion status
    public static class PotionStatus extends HudModule {
        private static final String[] ROMAN = {"", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        private String[] lines = new String[0];
        private int[] colors = new int[0];

        PotionStatus() {
            super("Potion Status", "Active effects with timers.", Category.PVP, 6, 230, true);
            defaultOn();
        }

        @Override protected void prepare() {
            var list = mc.player == null ? java.util.List.<MobEffectInstance>of() : mc.player.getActiveEffects();
            java.util.List<String> l = new java.util.ArrayList<>();
            java.util.List<Integer> c = new java.util.ArrayList<>();
            for (MobEffectInstance e : list) {
                if (!e.isVisible()) continue;
                String name = e.getEffect().value().getDisplayName().getString();
                int amp = e.getAmplifier();
                if (amp > 0) name += " " + (amp < ROMAN.length ? ROMAN[amp] : String.valueOf(amp + 1));
                String time;
                if (e.isInfiniteDuration()) time = "**:**";
                else { int s = e.getDuration() / 20; time = String.format("%d:%02d", s / 60, s % 60); }
                l.add(name + "  " + time);
                c.add(0xFF000000 | e.getEffect().value().getColor());
            }
            if (l.isEmpty()) { l.add("No effects"); c.add(0xFF6B7C97); }
            lines = l.toArray(new String[0]);
            colors = c.stream().mapToInt(Integer::intValue).toArray();
        }

        @Override protected int contentWidth() {
            int w = 0;
            for (String s : lines) w = Math.max(w, Draw.width(s));
            return w + 18;
        }
        @Override protected int contentHeight() { return lines.length * 11 + 4; }

        @Override protected void draw(GuiGraphics g) {
            for (int i = 0; i < lines.length; i++) {
                Draw.rect(g, 4, 5 + i * 11, 4, 4, colors[i]);
                Draw.text(g, lines[i], 12, 3 + i * 11, 0xFFEAF4FF);
            }
        }
    }

    // ------------------------------------------------------------------ Attack cooldown bar
    public static class CooldownBar extends HudModule {
        final Setting.Bool hideFull = add(new Setting.Bool("Hide When Full", true));

        CooldownBar() { super("Cooldown Bar", "Attack cooldown under the crosshair.", Category.PVP, CENTER_X, midY(12), false); }

        private float frac() { return mc.player == null ? 1f : Math.min(1f, mc.player.getAttackStrengthScale(0f)); }

        @Override protected boolean visible() { return !hideFull.get() || frac() < 1f; }
        @Override protected int contentWidth() { return 62; }
        @Override protected int contentHeight() { return 6; }

        @Override protected void draw(GuiGraphics g) {
            float f = frac();
            Draw.rounded(g, 0, 0, 62, 6, 2, 0xA00B1220);
            Draw.rounded(g, 1, 1, Math.max(2, Math.round(60 * f)), 4, 1, f >= 1f ? 0xFF4ADE80 : Theme.accent());
        }
    }

    // ------------------------------------------------------------------ Pearl cooldown
    public static class PearlCooldown extends HudModule {
        private ItemStack pearl;

        PearlCooldown() { super("Pearl Cooldown", "Ender pearl cooldown timer.", Category.PVP, CENTER_X, midY(80), true); }

        private ItemStack pearl() { if (pearl == null) pearl = new ItemStack(Items.ENDER_PEARL); return pearl; }

        @Override protected boolean visible() { return mc.player != null && mc.player.getCooldowns().isOnCooldown(pearl()); }
        @Override protected int contentWidth() { return 64; }
        @Override protected int contentHeight() { return 22; }

        @Override protected void draw(GuiGraphics g) {
            g.renderItem(pearl(), 3, 3);
            float f = mc.player == null ? 0.6f : mc.player.getCooldowns().getCooldownPercent(pearl(), 0f);
            Draw.rounded(g, 24, 9, 36, 5, 2, 0xFF0A101C);
            Draw.rounded(g, 24, 9, Math.max(2, Math.round(36 * f)), 5, 2, Theme.accent());
        }
    }

    // ------------------------------------------------------------------ Toggle sprint
    public static class ToggleSprint extends Mod {
        final Setting.Mode mode = add(new Setting.Mode("Mode", "Always Sprint", "Always Sprint", "Toggle Key"));
        private Boolean backup;
        private boolean forced;

        ToggleSprint() { super("Toggle Sprint", "Always sprint, or make the sprint key a toggle.", Category.PVP); }

        @Override public void onTick() {
            if (mode.is("Toggle Key")) {
                release();
                if (backup == null) backup = mc.options.toggleSprint().get();
                if (!mc.options.toggleSprint().get()) mc.options.toggleSprint().set(true);
                return;
            }
            restoreOption();
            boolean fwd = mc.options.keyUp.isDown();
            if (fwd && !mc.player.isShiftKeyDown() && !mc.player.isUsingItem()) {
                mc.options.keySprint.setDown(true);
                forced = true;
            } else release();
        }

        private void release() { if (forced) { mc.options.keySprint.setDown(false); forced = false; } }
        private void restoreOption() { if (backup != null) { mc.options.toggleSprint().set(backup); backup = null; } }

        @Override public void onDisable() { release(); restoreOption(); }
        @Override public void onShutdown() { restoreOption(); }
    }

    // ------------------------------------------------------------------ Totem animation
    public static class TotemAnimation extends Mod implements Overlay {
        final Setting.Mode mode = add(new Setting.Mode("Animation", "Custom", "Custom", "Off", "Vanilla"));
        final Setting.Num scale = add(new Setting.Num("Scale", 0.5f, 5f, 0.25f, 2.5f));
        final Setting.Num offX = add(new Setting.Num("Offset X", -300, 300, 10, 0));
        final Setting.Num offY = add(new Setting.Num("Offset Y (positive = lower)", -200, 300, 10, 70));
        final Setting.Num seconds = add(new Setting.Num("Duration (s)", 0.4f, 3f, 0.1f, 1.1f));
        final Setting.Bool wobble = add(new Setting.Bool("Wobble", true));
        final Setting.Bool test = add(new Setting.Bool("Test Pop (toggle to preview)", false));
        private boolean lastTest;

        TotemAnimation() { super("Totem Animation", "Lower, resize, move or hide the totem pop (replaces the vanilla one).", Category.PVP); }

        private void suppressVanilla() {
            if (mode.is("Vanilla") || mc.gameRenderer == null) return;
            mc.gameRenderer.itemActivationTicks = 0;
            mc.gameRenderer.itemActivationItem = null;
        }

        @Override public void onTick() { suppressVanilla(); }

        @Override public void renderOverlay(GuiGraphics g, int w, int h) {
            if (test.get() != lastTest) {
                lastTest = test.get();
                Tracker.popItem = new ItemStack(Items.TOTEM_OF_UNDYING);
                Tracker.popStartMs = System.currentTimeMillis();
            }
            suppressVanilla();
            if (!mode.is("Custom") || Tracker.popItem.isEmpty()) return;
            float dur = seconds.f() * 1000f;
            float t = (System.currentTimeMillis() - Tracker.popStartMs) / dur;
            if (t < 0f || t > 1f) return;

            float sc;
            if (t < 0.15f) {
                float k = t / 0.15f, c1 = 1.70158f, c3 = c1 + 1f;
                sc = 1f + c3 * (float) Math.pow(k - 1f, 3) + c1 * (float) Math.pow(k - 1f, 2);
            } else if (t > 0.75f) sc = 1f - (t - 0.75f) / 0.25f;
            else sc = 1f;
            sc = Math.max(0f, sc) * scale.f();

            float bob = (float) Math.sin(t * Math.PI) * -10f;
            var pose = g.pose();
            pose.pushMatrix();
            try {
                pose.translate(w / 2f + offX.f(), h / 2f + offY.f() + bob);
                if (wobble.get()) pose.rotate((float) Math.sin(t * 14f) * 0.22f * (1f - t));
                pose.scale(sc, sc);
                g.renderItem(Tracker.popItem, -8, -8);
            } finally {
                pose.popMatrix();
            }
        }
    }

    public static class TotemPopCounter extends TextHud {
        TotemPopCounter() { super("Totem Pop Counter", "How many totems you have popped this session.", Category.PVP, 6, 262); }

        @Override protected String text() { return "Totems popped: " + Tracker.pops; }
    }

    // ------------------------------------------------------------------ Hit sound
    public static class HitSound extends Mod {
        final Setting.Mode sound = add(new Setting.Mode("Sound", "Orb", "Orb", "Ding", "Level Up", "Anvil"));
        final Setting.Num pitch = add(new Setting.Num("Pitch", 0.5f, 2f, 0.1f, 1.2f));
        private long seen;

        HitSound() { super("Hit Sound", "Plays a sound every time you hit something.", Category.PVP); }

        @Override public void onTick() {
            if (Tracker.lastHitMs == seen) return;
            seen = Tracker.lastHitMs;
            SoundEvent ev = switch (sound.get()) {
                case "Ding" -> SoundEvents.ARROW_HIT_PLAYER;
                case "Level Up" -> SoundEvents.PLAYER_LEVELUP;
                case "Anvil" -> SoundEvents.ANVIL_LAND;
                default -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            };
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch.f()));
        }
    }

    // ------------------------------------------------------------------ Kill / death stats
    public static class KillDeathStats extends TextHud {
        KillDeathStats() { super("Kill / Death Stats", "Kills, deaths and K/D for this session.", Category.PVP, 6, 278); }

        @Override protected String text() {
            float kdr = Tracker.deaths == 0 ? Tracker.kills : (float) Tracker.kills / Tracker.deaths;
            return String.format("K %d   D %d   KDR %.2f", Tracker.kills, Tracker.deaths, kdr);
        }
    }

    // ------------------------------------------------------------------ Combat timer
    public static class CombatTimer extends TextHud {
        final Setting.Num seconds = add(new Setting.Num("Combat Length (s)", 5, 30, 1, 15));

        CombatTimer() { super("Combat Timer", "Countdown since you last hit or got hit.", Category.PVP, 6, 294); }

        @Override protected String text() {
            long last = Math.max(Tracker.lastHitMs, Tracker.lastHurtMs);
            float left = seconds.f() - (System.currentTimeMillis() - last) / 1000f;
            return left > 0 && last > 0 ? String.format("In combat: %.1fs", left) : "Not in combat";
        }
    }

    // ------------------------------------------------------------------ Auto GG
    public static class AutoGG extends Mod {
        final Setting.Mode message = add(new Setting.Mode("Message", "gg", "gg", "GG", "gf", "gg wp", "good fight"));
        final Setting.Num delay = add(new Setting.Num("Delay (ticks)", 10, 100, 5, 20));
        private int seenKills;
        private int countdown = -1;

        AutoGG() { super("Auto GG", "Sends a short message in chat after you get a kill.", Category.PVP); }

        @Override public void onTick() {
            if (Tracker.kills != seenKills) { seenKills = Tracker.kills; countdown = delay.i(); }
            if (countdown >= 0 && countdown-- == 0 && mc.player != null && mc.player.connection != null) {
                mc.player.connection.sendChat(message.get());
            }
        }
    }
}
