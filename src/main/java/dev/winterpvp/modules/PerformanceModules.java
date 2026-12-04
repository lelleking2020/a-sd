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
        ModuleManager.register(new UnfocusedSaver());
        ModuleManager.register(new DisableVsync());
        ModuleManager.register(new FpsCounter());
        ModuleManager.register(new MemoryUsage());
        ModuleManager.register(new PingDisplay());
    }

    // ------------------------------------------------------------------ Video tuner
    public static class VideoTuner extends Mod {
        final Setting.Mode preset = add(new Setting.Mode("Preset", "Custom", "Custom", "Balanced", "Boost", "Extreme"));
        final Setting.Num render = add(new Setting.Num("Render Distance", 2, 32, 1, 12));
        final Setting.Num sim = add(new Setting.Num("Simulation Distance", 5, 32, 1, 8));
        final Setting.Num entity = add(new Setting.Num("Entity Distance", 0.5f, 5f, 0.25f, 1f));
        final Setting.Mode particles = add(new Setting.Mode("Particles", "Decreased", "All", "Decreased", "Minimal"));
        final Setting.Mode clouds = add(new Setting.Mode("Clouds", "Fast", "Off", "Fast", "Fancy"));
        final Setting.Bool shadows = add(new Setting.Bool("Entity Shadows", true));
        final Setting.Num blend = add(new Setting.Num("Biome Blend", 0, 7, 1, 1));
        final Setting.Num maxFps = add(new Setting.Num("Max FPS (260 = unlimited)", 30, 260, 10, 260));

        private record Vals(int render, int sim, double entity, String particles, String clouds, boolean shadows, int blend, int fps) { }

        private Vals backup;
        private boolean dirty = true;

        VideoTuner() {
            super("Video Tuner", "Tune render settings or pick an FPS preset. Restored when disabled.", Category.PERFORMANCE);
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

        private Vals wanted() {
            int fps = maxFps.i();
            return switch (preset.get()) {
                case "Balanced" -> new Vals(12, 8, 1.0, "Decreased", "Fast", true, 1, fps);
                case "Boost" -> new Vals(8, 6, 0.75, "Decreased", "Off", false, 1, fps);
                case "Extreme" -> new Vals(6, 5, 0.5, "Minimal", "Off", false, 0, fps);
                default -> new Vals(render.i(), sim.i(), entity.f(), particles.get(), clouds.get(), shadows.get(), blend.i(), fps);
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
