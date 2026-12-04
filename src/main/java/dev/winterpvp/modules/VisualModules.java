package dev.winterpvp.modules;

import dev.winterpvp.Projection;
import dev.winterpvp.Tracker;
import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.gui.Draw;
import dev.winterpvp.gui.Snow;
import dev.winterpvp.gui.Theme;
import dev.winterpvp.hud.Overlay;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class VisualModules {
    public static CustomCrosshair CROSSHAIR;

    private VisualModules() { }

    public static void register() {
        CROSSHAIR = new CustomCrosshair();
        ModuleManager.register(CROSSHAIR);
        ModuleManager.register(new Fullbright());
        ModuleManager.register(new Zoom());
        ModuleManager.register(new DamageFlash());
        ModuleManager.register(new LowHealthFrost());
        ModuleManager.register(new Snowfall());
        ModuleManager.register(new HitMarker());
        ModuleManager.register(new DamageIndicators());
        ModuleManager.register(new PlayerTags());
    }

    // ------------------------------------------------------------------ Crosshair
    public static class CustomCrosshair extends Mod {
        final Setting.Mode style = add(new Setting.Mode("Style", "Cross", "Cross", "Dot", "Cross + Dot", "Square"));
        final Setting.Num length = add(new Setting.Num("Length", 1, 15, 1, 5));
        final Setting.Num gap = add(new Setting.Num("Gap", 0, 10, 1, 2));
        final Setting.Num thick = add(new Setting.Num("Thickness", 1, 4, 1, 1));
        final Setting.Color color = add(new Setting.Color("Color", Theme.PALETTE[5]));
        final Setting.Bool outline = add(new Setting.Bool("Outline", true));
        final Setting.Bool dynamic = add(new Setting.Bool("Dynamic Gap", false));
        final Setting.Bool hitFlash = add(new Setting.Bool("Hit Flash", true));

        CustomCrosshair() { super("Custom Crosshair", "Replaces the vanilla crosshair.", Category.VISUAL); }

        private void box(GuiGraphics g, int x1, int y1, int x2, int y2, int c, boolean line) {
            if (line) g.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF000000);
            else g.fill(x1, y1, x2, y2, c);
        }

        /** @return true when the vanilla crosshair should be suppressed. */
        public boolean render(GuiGraphics g) {
            if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return false;
            int cx = mc.getWindow().getGuiScaledWidth() / 2, cy = mc.getWindow().getGuiScaledHeight() / 2;
            int c = color.get();
            if (hitFlash.get() && System.currentTimeMillis() - Tracker.lastHitMs < 150) c = 0xFFEF4444;
            int t = thick.i(), a = t / 2, b = t - a, len = length.i(), gp = gap.i();
            if (dynamic.get()) {
                if (mc.player.isSprinting()) gp += 2;
                if (!mc.player.onGround()) gp += 3;
            }
            boolean cross = style.is("Cross") || style.is("Cross + Dot");
            boolean dot = style.is("Dot") || style.is("Cross + Dot");
            for (int pass = 0; pass < 2; pass++) {
                boolean line = pass == 0;
                if (!line || outline.get()) {
                    if (cross) {
                        box(g, cx - gp - len, cy - a, cx - gp, cy + b, c, line);
                        box(g, cx + gp, cy - a, cx + gp + len, cy + b, c, line);
                        box(g, cx - a, cy - gp - len, cx + b, cy - gp, c, line);
                        box(g, cx - a, cy + gp, cx + b, cy + gp + len, c, line);
                    }
                    if (dot) box(g, cx - a, cy - a, cx + b, cy + b, c, line);
                    if (style.is("Square")) {
                        int r = gp + len;
                        box(g, cx - r, cy - r, cx + r, cy - r + t, c, line);
                        box(g, cx - r, cy + r - t, cx + r, cy + r, c, line);
                        box(g, cx - r, cy - r, cx - r + t, cy + r, c, line);
                        box(g, cx + r - t, cy - r, cx + r, cy + r, c, line);
                    }
                }
            }
            return true;
        }
    }

    // ------------------------------------------------------------------ Fullbright
    public static class Fullbright extends Mod {
        Fullbright() { super("Fullbright", "See clearly in caves and at night.", Category.VISUAL); }

        @Override public void onTick() {
            MobEffectInstance cur = mc.player.getEffect(MobEffects.NIGHT_VISION);
            if (cur == null || cur.getDuration() < 230) {
                mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false));
            }
        }

        @Override public void onDisable() {
            if (mc.player == null) return;
            MobEffectInstance cur = mc.player.getEffect(MobEffects.NIGHT_VISION);
            if (cur != null && !cur.isVisible()) mc.player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    // ------------------------------------------------------------------ Zoom
    public static class Zoom extends Mod {
        final Setting.Num fov = add(new Setting.Num("Zoom FOV", 30, 70, 1, 30));
        final Setting.Bool sens = add(new Setting.Bool("Lower Sensitivity", true));
        private int savedFov = -1;
        private double savedSens;

        Zoom() { super("Zoom", "Hold C (rebindable in Controls) to zoom.", Category.VISUAL); }

        @Override public void onTick() {
            boolean zoom = WinterPvpClient.ZOOM_KEY.isDown() && mc.screen == null;
            if (zoom) {
                if (savedFov < 0) { savedFov = mc.options.fov().get(); savedSens = mc.options.sensitivity().get(); }
                mc.options.fov().set(fov.i());
                if (sens.get()) mc.options.sensitivity().set(Math.max(0.0, Math.min(1.0, savedSens * fov.i() / Math.max(30.0, savedFov))));
            } else restore();
        }

        private void restore() {
            if (savedFov < 0) return;
            mc.options.fov().set(savedFov);
            mc.options.sensitivity().set(savedSens);
            savedFov = -1;
        }

        @Override public void onDisable() { restore(); }
        @Override public void onShutdown() { restore(); }
    }

    // ------------------------------------------------------------------ Damage flash
    public static class DamageFlash extends Mod implements Overlay {
        final Setting.Num intensity = add(new Setting.Num("Intensity", 0.1f, 1f, 0.1f, 0.6f));
        final Setting.Color color = add(new Setting.Color("Color", Theme.PALETTE[6]));

        DamageFlash() { super("Damage Flash", "Screen edges flash when you take damage.", Category.VISUAL); }

        @Override public void renderOverlay(GuiGraphics g, int w, int h) {
            if (mc.player == null || mc.player.hurtTime <= 0) return;
            Draw.vignette(g, w, h, 70, color.get(), intensity.f() * mc.player.hurtTime / 10f);
        }
    }

    // ------------------------------------------------------------------ Low health frost
    public static class LowHealthFrost extends Mod implements Overlay {
        final Setting.Num hearts = add(new Setting.Num("Hearts Threshold", 1, 10, 1, 4));
        final Setting.Color color = add(new Setting.Color("Color", Theme.PALETTE[0]));

        LowHealthFrost() { super("Low Health Frost", "Icy pulsing border when your health is low.", Category.VISUAL); }

        @Override public void renderOverlay(GuiGraphics g, int w, int h) {
            if (mc.player == null) return;
            float limit = hearts.i() * 2f;
            float hp = mc.player.getHealth();
            if (hp > limit || hp <= 0) return;
            float urgency = 1f - hp / limit;
            float pulse = 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 220.0);
            Draw.vignette(g, w, h, 90, color.get(), (0.35f + 0.5f * urgency) * pulse);
        }
    }

    // ------------------------------------------------------------------ Snowfall
    public static class Snowfall extends Mod implements Overlay {
        final Setting.Num amount = add(new Setting.Num("Flakes", 20, 300, 10, 90));
        final Setting.Num speed = add(new Setting.Num("Speed", 0.3f, 3f, 0.1f, 1f));
        private final Snow snow = new Snow();

        Snowfall() { super("Snowfall", "Cosmetic snow drifting over your screen.", Category.VISUAL); }

        @Override public void renderOverlay(GuiGraphics g, int w, int h) {
            snow.render(g, w, h, amount.i(), speed.f(), 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ Hit marker
    public static class HitMarker extends Mod implements Overlay {
        final Setting.Color color = add(new Setting.Color("Color", Theme.PALETTE[5]));
        final Setting.Num size = add(new Setting.Num("Size", 3, 12, 1, 6));
        final Setting.Num gap = add(new Setting.Num("Gap", 2, 12, 1, 4));
        final Setting.Num duration = add(new Setting.Num("Duration (ms)", 100, 800, 50, 300));

        HitMarker() { super("Hit Marker", "Diagonal marker around the crosshair when you hit.", Category.VISUAL); }

        @Override public void renderOverlay(GuiGraphics g, int w, int h) {
            long age = System.currentTimeMillis() - Tracker.lastHitMs;
            if (age > duration.i() || Tracker.lastHitMs == 0) return;
            float f = 1f - age / duration.f();
            int c = Draw.alpha(color.get(), (int) (255 * f));
            int cx = w / 2, cy = h / 2, gp = gap.i(), len = size.i();
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    for (int i = gp; i < gp + len; i++) g.fill(cx + sx * i - (sx < 0 ? 1 : 0), cy + sy * i - (sy < 0 ? 1 : 0),
                            cx + sx * i + (sx > 0 ? 1 : 0), cy + sy * i + (sy > 0 ? 1 : 0), c);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Damage indicators
    public static class DamageIndicators extends Mod implements Overlay {
        private record Pop(Vec3 pos, float amount, long born) { }

        final Setting.Num duration = add(new Setting.Num("Duration (ms)", 400, 2500, 100, 1000));
        final Setting.Num scale = add(new Setting.Num("Text Scale", 0.8f, 2.5f, 0.1f, 1.2f));
        final Setting.Color color = add(new Setting.Color("Color", Theme.PALETTE[6]));
        private final Map<Integer, Float> last = new HashMap<>();
        private final List<Pop> pops = new ArrayList<>();

        DamageIndicators() { super("Damage Indicators", "Floating damage numbers above entities you fight.", Category.VISUAL); }

        @Override public void onTick() {
            if (last.size() > 400) last.clear();
            for (LivingEntity le : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(32))) {
                if (le == mc.player) continue;
                float hp = le.getHealth();
                Float prev = last.put(le.getId(), hp);
                if (prev != null && prev - hp >= 0.5f) {
                    pops.add(new Pop(le.position().add(0, le.getBbHeight() + 0.3, 0), prev - hp, System.currentTimeMillis()));
                }
            }
        }

        @Override public void renderOverlay(GuiGraphics g, int w, int h) {
            if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
            long now = System.currentTimeMillis();
            pops.removeIf(p -> now - p.born() > duration.i());
            for (Pop p : pops) {
                float age = (now - p.born()) / duration.f();
                int[] s = Projection.toScreen(mc, p.pos().add(0, age * 0.8, 0));
                if (s == null) continue;
                String t = String.format("-%.1f", p.amount());
                float sc = scale.f();
                Draw.textScaled(g, t, s[0] - (int) (Draw.width(t) * sc / 2), s[1], Draw.alpha(color.get(), (int) (255 * (1f - age * age))), sc, true);
            }
        }
    }

    // ------------------------------------------------------------------ Player tags
    public static class PlayerTags extends Mod implements Overlay {
        private static final EquipmentSlot[] GEAR = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        final Setting.Num range = add(new Setting.Num("Range", 8, 64, 4, 32));
        final Setting.Bool health = add(new Setting.Bool("Health Bar", true));
        final Setting.Bool gear = add(new Setting.Bool("Equipment", true));
        final Setting.Bool distance = add(new Setting.Bool("Distance", true));
        final Setting.Num scale = add(new Setting.Num("Scale", 0.7f, 1.6f, 0.1f, 1f));

        PlayerTags() { super("Player Tags", "Name, health and gear above players you can see (line of sight only).", Category.VISUAL); }

        @Override public void renderOverlay(GuiGraphics g, int w, int h) {
            if (mc.player == null || mc.level == null || !mc.options.getCameraType().isFirstPerson()) return;
            float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            for (Player p : mc.level.players()) {
                if (p == mc.player || p.isInvisible()) continue;
                float dist = mc.player.distanceTo(p);
                if (dist > range.f() || !mc.player.hasLineOfSight(p)) continue;
                int[] s = Projection.toScreen(mc, p.getPosition(pt).add(0, p.getBbHeight() + 0.55, 0));
                if (s == null) continue;
                float sc = scale.f() * Math.max(0.55f, Math.min(1.25f, 1.4f - dist / 40f));
                var pose = g.pose();
                pose.pushMatrix();
                try {
                    pose.translate((float) s[0], (float) s[1]);
                    pose.scale(sc, sc);
                    drawTag(g, p, dist);
                } finally {
                    pose.popMatrix();
                }
            }
        }

        private void drawTag(GuiGraphics g, Player p, float dist) {
            String name = p.getName().getString() + (distance.get() ? String.format("  %.0fm", dist) : "");
            int tw = Math.max(Draw.width(name) + 10, gear.get() ? 5 * 10 + 6 : 40);
            int th = 14 + (health.get() ? 8 : 0) + (gear.get() ? 11 : 0);
            int x = -tw / 2, y = -th;
            Draw.rounded(g, x, y, tw, th, 3, 0xB0101016);
            Draw.centered(g, name, 0, y + 3, Theme.TEXT);
            int cy = y + 13;
            if (health.get()) {
                float f = Math.max(0f, Math.min(1f, p.getHealth() / Math.max(1f, p.getMaxHealth())));
                Draw.rounded(g, x + 4, cy, tw - 8, 4, 2, 0xFF0A0A0E);
                Draw.rounded(g, x + 4, cy, Math.max(2, Math.round((tw - 8) * f)), 4, 2, Draw.mix(0xFFEF4444, 0xFF4ADE80, f));
                cy += 8;
            }
            if (gear.get()) {
                int gx = x + (tw - (5 * 10 - 2)) / 2;
                for (int i = 0; i < GEAR.length; i++) {
                    ItemStack st = p.getItemBySlot(GEAR[i]);
                    if (st.isEmpty()) continue;
                    var pose = g.pose();
                    pose.pushMatrix();
                    try {
                        pose.translate((float) (gx + i * 10), (float) cy);
                        pose.scale(0.5f, 0.5f);
                        g.renderItem(st, 0, 0);
                    } finally {
                        pose.popMatrix();
                    }
                }
            }
        }
    }
}
