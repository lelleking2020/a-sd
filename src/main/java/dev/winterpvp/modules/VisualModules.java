package dev.winterpvp.modules;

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
}
