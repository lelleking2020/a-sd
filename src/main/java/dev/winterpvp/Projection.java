package dev.winterpvp;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Approximate world -> GUI-pixel projection for first-person overlays. */
public final class Projection {
    private Projection() { }

    /** @return {x, y} in GUI pixels, or null when the point is behind the camera. */
    public static int[] toScreen(Minecraft mc, Vec3 world) {
        if (mc.player == null) return null;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = mc.player.getEyePosition(pt);
        double yaw = Math.toRadians(mc.player.getViewYRot(pt)), pitch = Math.toRadians(mc.player.getViewXRot(pt));
        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
        double fx = -sy * cp, fy = -sp, fz = cy * cp;
        double rx = -cy, ry = 0, rz = -sy;
        double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
        double dx = world.x - eye.x, dy = world.y - eye.y, dz = world.z - eye.z;
        double zc = dx * fx + dy * fy + dz * fz;
        if (zc < 0.1) return null;
        double xc = dx * rx + dy * ry + dz * rz, yc = dx * ux + dy * uy + dz * uz;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        double fov = Math.toRadians(mc.options.fov().get());
        double scale = (h / 2.0) / Math.tan(fov / 2.0);
        return new int[]{(int) (w / 2.0 + xc / zc * scale), (int) (h / 2.0 - yc / zc * scale)};
    }
}
