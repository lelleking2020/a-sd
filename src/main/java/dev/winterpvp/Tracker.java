package dev.winterpvp;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** Shared combat / input tracking used by several modules. */
public final class Tracker {
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static boolean lastL, lastR;

    public static double lastReach = -1;
    public static int combo;
    public static long lastHitMs;
    public static LivingEntity target;
    public static long targetMs;
    private static int lastHurt;
    public static int pops, kills, deaths;
    public static long lastHurtMs, lastKillMs;
    private static LivingEntity killCounted;
    private static boolean wasDead;
    public static ItemStack popItem = ItemStack.EMPTY;
    public static long popStartMs;
    private static int lastActTicks;

    private Tracker() { }

    public static void register() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide()) onAttack(player, entity, hit == null ? null : hit.getLocation());
            return InteractionResult.PASS;
        });
    }

    private static void onAttack(Entity attacker, Entity victim, Vec3 hitPos) {
        Vec3 eye = attacker.getEyePosition();
        lastReach = (hitPos != null ? hitPos : victim.getBoundingBox().getCenter()).distanceTo(eye);
        long now = System.currentTimeMillis();
        lastHitMs = now;
        if (victim instanceof LivingEntity le) {
            combo++;
            target = le;
            targetMs = now;
        }
    }

    /** Called every rendered frame so fast clicks are not missed. */
    public static void frame(Minecraft mc) {
        pollTotem(mc);
        long now = System.currentTimeMillis();
        boolean l = mc.options.keyAttack.isDown(), r = mc.options.keyUse.isDown();
        if (l && !lastL) LEFT.add(now);
        if (r && !lastR) RIGHT.add(now);
        lastL = l; lastR = r;
    }

    /** Detects the vanilla totem pop (item activation) so modules can replace the animation. */
    public static void pollTotem(Minecraft mc) {
        if (mc.gameRenderer == null) return;
        int t = mc.gameRenderer.itemActivationTicks;
        if (t > lastActTicks) {
            pops++;
            ItemStack st = mc.gameRenderer.itemActivationItem;
            popItem = st == null ? ItemStack.EMPTY : st.copy();
            popStartMs = System.currentTimeMillis();
        }
        lastActTicks = t;
    }

    public static void tick(Minecraft mc) {
        pollTotem(mc);
        if (mc.player == null) return;
        int ht = mc.player.hurtTime;
        if (ht > lastHurt) { combo = 0; lastHurtMs = System.currentTimeMillis(); }
        lastHurt = ht;
        boolean dead = mc.player.isDeadOrDying();
        if (dead && !wasDead) deaths++;
        wasDead = dead;
        LivingEntity victim = target;
        if (victim != null && victim != killCounted && victim.isDeadOrDying()
                && System.currentTimeMillis() - targetMs < 8000) {
            kills++;
            killCounted = victim;
            lastKillMs = System.currentTimeMillis();
        }
        if (combo > 0 && System.currentTimeMillis() - lastHitMs > 2500) combo = 0;
    }

    private static int count(ArrayDeque<Long> q) {
        long cutoff = System.currentTimeMillis() - 1000;
        while (!q.isEmpty() && q.peekFirst() < cutoff) q.pollFirst();
        return q.size();
    }

    public static int leftCps() { return count(LEFT); }
    public static int rightCps() { return count(RIGHT); }

    public static int countItems(Minecraft mc, Item... items) {
        if (mc.player == null) return 0;
        Inventory inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            for (Item it : items) if (st.is(it)) { n += st.getCount(); break; }
        }
        return n;
    }
}
