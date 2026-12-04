package dev.winterpvp.modules;

import dev.winterpvp.hud.TextHud;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.ModuleManager;
import dev.winterpvp.module.Setting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.server.level.ParticleStatus;

public final class PerformanceModules {
    private PerformanceModules() { }

    public static void register() {
        ModuleManager.register(new VideoTuner());
        ModuleManager.register(new ReducedEffects());
        ModuleManager.register(new UnfocusedSaver());
        ModuleManager.register(new DisableVsync());
        ModuleManager.register(new FpsCounter());
        ModuleManager.register(new MemoryUsage());
        ModuleManager.register(new PingDisplay());
    }

    // ------------------------------------------------------------------ Video tuner
    public static class VideoTuner extends Mod {
        final Setting.Mode profile = add(new Setting.Mode("Performance Profile", "Custom", "Custom", "Quality", "Balanced", "Boost", "Extreme", "Potato"));
        final Setting.Mode renderPreset = add(new Setting.Mode("Render Distance Preset", "Custom", "Custom", "Tiny (6)", "Short (8)", "Normal (12)", "Far (16)", "Ultra (24)"));
        final Setting.Mode simPreset = add(new Setting.Mode("Simulation Distance Preset", "Custom", "Custom", "Minimum (5)", "Low (6)", "Normal (8)", "High (12)"));
        final Setting.Mode graphicsPreset = add(new Setting.Mode("Graphics Preset", "Custom", "Custom", "Fast", "Balanced", "Fancy"));
        final Setting.Num render = add(new Setting.Num("Render Distance", 2, 32, 1, 12));
        final Setting.Num sim = add(new Setting.Num("Simulation Distance", 5, 32, 1, 8));
        final Setting.Num entity = add(new Setting.Num("Entity Render Distance", 0.5f, 5f, 0.25f, 1f));
        final Setting.Mode particles = add(new Setting.Mode("Particle Preset", "Decreased", "All", "Decreased", "Minimal"));
        final Setting.Mode clouds = add(new Setting.Mode("Clouds", "Fast", "Off", "Fast", "Fancy"));
        final Setting.Bool shadows = add(new Setting.Bool("Entity Shadows", true));
        final Setting.Num blend = add(new Setting.Num("Biome Blend", 0, 7, 1, 1));
        final Setting.Num maxFps = add(new Setting.Num("FPS Limit (260 = unlimited)", 30, 260, 10, 260));

        private record Vals(int render, int sim, double entity, String particles, String clouds, boolean shadows, int blend, int fps) { }

        private Vals backup;
        private boolean dirty = true;

        VideoTuner() {
            super("Video Tuner", "FPS limit, distance, graphics and particle presets. Restored when disabled.", Category.PERFORMANCE);
            for (Setting<?> s : settings) s.listen(() -> dirty = true);
        }

        private Vals read() {
            Options o = mc.options;
            return new Vals(o.renderDistance().get(), o.simulationDistance().get(), o.entityDistanceScaling().get(),
                    name(o.particles().get().name()), name(o.cloudStatus().get().name()),
                    o.entityShadows().get(), o.biomeBlendRadius().get(), o.framerateLimit().get());
        }

        private static String name(String enumName) {
            return enumName.charAt(0) + enumName.substring(1).toLowerCase();
        }

        private static int digits(String s) {
            int a = s.indexOf('('), b = s.indexOf(')');
            return Integer.parseInt(s.substring(a + 1, b));
        }

        private Vals wanted() {
            int fps = maxFps.i();
            Vals v = new Vals(render.i(), sim.i(), entity.f(), particles.get(), clouds.get(), shadows.get(), blend.i(), fps);
            switch (graphicsPreset.get()) {
                case "Fast" -> v = new Vals(v.render(), v.sim(), v.entity(), v.particles(), "Off", false, 0, fps);
                case "Balanced" -> v = new Vals(v.render(), v.sim(), v.entity(), v.particles(), "Fast", true, 1, fps);
                case "Fancy" -> v = new Vals(v.render(), v.sim(), v.entity(), v.particles(), "Fancy", true, 3, fps);
                default -> { }
            }
            if (!renderPreset.is("Custom")) v = new Vals(digits(renderPreset.get()), v.sim(), v.entity(), v.particles(), v.clouds(), v.shadows(), v.blend(), fps);
            if (!simPreset.is("Custom")) v = new Vals(v.render(), digits(simPreset.get()), v.entity(), v.particles(), v.clouds(), v.shadows(), v.blend(), fps);
            return switch (profile.get()) {
                case "Quality" -> new Vals(16, 10, 1.5, "All", "Fancy", true, 2, fps);
                case "Balanced" -> new Vals(12, 8, 1.0, "Decreased", "Fast", true, 1, fps);
                case "Boost" -> new Vals(8, 6, 0.75, "Decreased", "Off", false, 1, fps);
                case "Extreme" -> new Vals(6, 5, 0.5, "Minimal", "Off", false, 0, fps);
                case "Potato" -> new Vals(4, 5, 0.5, "Minimal", "Off", false, 0, fps);
                default -> v;
            };
        }

        private void write(Vals v) {
            Options o = mc.options;
            o.renderDistance().set(v.render());
            o.simulationDistance().set(v.sim());
            o.entityDistanceScaling().set(v.entity());
            o.particles().set(ParticleStatus.valueOf(v.particles().toUpperCase()));
            o.cloudStatus().set(CloudStatus.valueOf(v.clouds().toUpperCase()));
            o.entityShadows().set(v.shadows());
            o.biomeBlendRadius().set(v.blend());
            o.framerateLimit().set(v.fps());
        }

        @Override public void onTick() {
            if (!dirty) return;
            dirty = false;
            if (backup == null) backup = read();
            write(wanted());
        }

        private void restore() {
            if (backup != null) { write(backup); backup = null; }
            dirty = true;
        }

        @Override public void onEnable() { dirty = true; }
        @Override public void onDisable() { restore(); }
        @Override public void onShutdown() { restore(); }
    }

    // ------------------------------------------------------------------ Reduced visual effects
    public static class ReducedEffects extends Mod {
        final Setting.Bool distortion = add(new Setting.Bool("No Nausea / Portal Wobble", true));
        final Setting.Bool fovFx = add(new Setting.Bool("No FOV Speed Effects", true));
        final Setting.Bool darkness = add(new Setting.Bool("No Darkness Pulse", true));
        final Setting.Bool bobbing = add(new Setting.Bool("No View Bobbing", false));
        private double bDist, bFov, bDark;
        private boolean bBob, saved;

        ReducedEffects() { super("Reduced Visual Effects", "Turns off distracting screen animations.", Category.PERFORMANCE); }

        @Override public void onTick() {
            Options o = mc.options;
            if (!saved) {
                bDist = o.screenEffectScale().get(); bFov = o.fovEffectScale().get();
                bDark = o.darknessEffectScale().get(); bBob = o.bobView().get();
                saved = true;
            }
            o.screenEffectScale().set(distortion.get() ? 0.0 : bDist);
            o.fovEffectScale().set(fovFx.get() ? 0.0 : bFov);
            o.darknessEffectScale().set(darkness.get() ? 0.0 : bDark);
            o.bobView().set(bobbing.get() ? false : bBob);
        }

        private void restore() {
            if (!saved) return;
            Options o = mc.options;
            o.screenEffectScale().set(bDist); o.fovEffectScale().set(bFov);
            o.darknessEffectScale().set(bDark); o.bobView().set(bBob);
            saved = false;
        }

        @Override public void onDisable() { restore(); }
        @Override public void onShutdown() { restore(); }
    }

    // ------------------------------------------------------------------ Unfocused FPS saver
    public static class UnfocusedSaver extends Mod {
        final Setting.Num limit = add(new Setting.Num("Background FPS", 10, 60, 10, 20));
        private int saved = -1;

        UnfocusedSaver() { super("Unfocused FPS Saver", "Drops FPS when the game window is not focused.", Category.PERFORMANCE); }

        @Override public void onTick() {
            if (!mc.isWindowActive()) {
                if (saved < 0) saved = mc.options.framerateLimit().get();
                mc.options.framerateLimit().set(limit.i());
            } else restore();
        }

        private void restore() { if (saved >= 0) { mc.options.framerateLimit().set(saved); saved = -1; } }
        @Override public void onDisable() { restore(); }
        @Override public void onShutdown() { restore(); }
    }

    // ------------------------------------------------------------------ VSync off
    public static class DisableVsync extends Mod {
        private Boolean saved;

        DisableVsync() { super("Disable VSync", "Turns VSync off for lower input latency.", Category.PERFORMANCE); }

        @Override public void onTick() {
            if (saved == null) saved = mc.options.enableVsync().get();
            if (mc.options.enableVsync().get()) mc.options.enableVsync().set(false);
        }

        private void restore() { if (saved != null) { mc.options.enableVsync().set(saved); saved = null; } }
        @Override public void onDisable() { restore(); }
        @Override public void onShutdown() { restore(); }
    }

    // ------------------------------------------------------------------ HUD readouts
    public static class FpsCounter extends TextHud {
        FpsCounter() { super("FPS Counter", "Current frames per second.", Category.PERFORMANCE, 6, 54); defaultOn(); }
        @Override protected String text() { return mc.getFps() + " FPS"; }
    }

    public static class MemoryUsage extends TextHud {
        MemoryUsage() { super("Memory Usage", "Java memory in use.", Category.PERFORMANCE, 6, 70); }
        @Override protected String text() {
            Runtime r = Runtime.getRuntime();
            long used = (r.totalMemory() - r.freeMemory()) >> 20, max = r.maxMemory() >> 20;
            return "Mem: " + used + "/" + max + " MB";
        }
    }

    public static class PingDisplay extends TextHud {
        PingDisplay() { super("Ping Display", "Latency to the server.", Category.PERFORMANCE, 6, 86); }
        @Override protected String text() {
            if (mc.player == null || mc.getConnection() == null) return "Ping: -";
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            return info == null ? "Ping: -" : "Ping: " + info.getLatency() + " ms";
        }
    }
}
