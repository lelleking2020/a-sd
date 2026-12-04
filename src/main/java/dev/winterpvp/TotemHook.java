package dev.winterpvp;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Finds the vanilla totem-pop ("item activation") state by the TYPES of its fields, so it does not
 * depend on class or field names (which differ between versions and are obfuscated at runtime).
 */
public final class TotemHook {
    private static boolean tried, ok, hadItem;
    private static Object holder;
    private static Field itemField;

    private TotemHook() { }

    private static boolean matches(Object o) {
        Class<?> c = o.getClass();
        int items = 0, ints = 0, floats = 0, total = 0;
        for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            total++;
            Class<?> t = f.getType();
            if (t == ItemStack.class) items++;
            else if (t == int.class) ints++;
            else if (t == float.class) floats++;
        }
        return items == 1 && ints >= 1 && floats >= 2 && floats <= 4 && total <= 8;
    }

    private static void search(Minecraft mc) throws Exception {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Object[]> queue = new ArrayDeque<>();
        queue.add(new Object[]{mc, 0});
        seen.add(mc);
        int visited = 0;
        while (!queue.isEmpty() && visited++ < 6000) {
            Object[] e = queue.poll();
            Object o = e[0];
            int depth = (Integer) e[1];
            if (depth > 0 && matches(o)) {
                for (Field f : o.getClass().getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) && f.getType() == ItemStack.class) {
                        f.setAccessible(true);
                        itemField = f;
                    }
                }
                holder = o;
                ok = itemField != null;
                if (ok) return;
            }
            if (depth >= 3) continue;
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                if (!c.getName().startsWith("net.minecraft.")) break;
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                    try {
                        f.setAccessible(true);
                        Object v = f.get(o);
                        if (v == null || v instanceof ItemStack || v instanceof String || v instanceof Class) continue;
                        if (!v.getClass().getName().startsWith("net.minecraft.")) continue;
                        if (seen.add(v)) queue.add(new Object[]{v, depth + 1});
                    } catch (Throwable ignored) { }
                }
            }
        }
    }

    /** @return the item when a totem pop started since the last call, otherwise null. */
    public static ItemStack poll(Minecraft mc) {
        if (!tried) {
            tried = true;
            try { search(mc); } catch (Throwable t) { WinterPvpClient.LOGGER.warn("Totem hook not found", t); }
            WinterPvpClient.LOGGER.info("Totem animation hook: {}", ok ? "found" : "not found (totem features limited)");
        }
        if (!ok) return null;
        try {
            ItemStack it = (ItemStack) itemField.get(holder);
            boolean has = it != null && !it.isEmpty();
            boolean started = has && !hadItem;
            hadItem = has;
            return started ? it : null;
        } catch (Throwable t) {
            ok = false;
            return null;
        }
    }

    /** Hides the vanilla animation. */
    public static void suppress() {
        if (!ok) return;
        try { itemField.set(holder, null); hadItem = false; }
        catch (Throwable t) { ok = false; }
    }

    public static boolean available() { return ok; }
}
