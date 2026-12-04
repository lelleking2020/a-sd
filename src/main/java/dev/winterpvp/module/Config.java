package dev.winterpvp.module;

import com.google.gson.*;
import dev.winterpvp.Notifications;
import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.hud.HudModule;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Config() { }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("winterpvp.json"); }
    private static Path profilesDir() { return FabricLoader.getInstance().getConfigDir().resolve("winterpvp-profiles"); }

    // ------------------------------------------------------------------ (de)serialisation
    public static JsonObject toJson() {
        JsonObject mods = new JsonObject();
        for (Mod m : ModuleManager.ALL) {
            JsonObject o = new JsonObject();
            if (m.toggleable) o.addProperty("enabled", m.isEnabled());
            if (m.favorite) o.addProperty("favorite", true);
            if (m instanceof HudModule h) { o.addProperty("x", h.x); o.addProperty("y", h.y); }
            JsonObject s = new JsonObject();
            for (Setting<?> st : m.settings) {
                JsonElement e = st.save();
                if (e != null) s.add(st.name, e);
            }
            o.add("settings", s);
            mods.add(m.name, o);
        }
        JsonObject root = new JsonObject();
        root.add("modules", mods);
        return root;
    }

    /** @param live true = apply enable/disable callbacks (profile loaded in game). */
    public static void fromJson(JsonObject root, boolean live) {
        JsonObject mods = root.getAsJsonObject("modules");
        if (mods == null) return;
        boolean wasMuted = Notifications.mute;
        Notifications.mute = true;
        try {
            for (Mod m : ModuleManager.ALL) {
                if (!mods.has(m.name)) continue;
                JsonObject o = mods.getAsJsonObject(m.name);
                if (o.has("enabled")) {
                    boolean v = o.get("enabled").getAsBoolean();
                    if (live) m.setEnabled(v); else m.loadEnabled(v);
                }
                m.favorite = o.has("favorite") && o.get("favorite").getAsBoolean();
                if (m instanceof HudModule h && o.has("x") && o.has("y")) {
                    h.x = o.get("x").getAsInt();
                    h.y = o.get("y").getAsInt();
                }
                JsonObject s = o.has("settings") ? o.getAsJsonObject("settings") : null;
                if (s != null) for (Setting<?> st : m.settings) if (s.has(st.name)) st.load(s.get(st.name));
            }
            for (Mod m : ModuleManager.ALL) m.onConfigLoaded();
        } finally {
            Notifications.mute = wasMuted;
        }
    }

    // ------------------------------------------------------------------ main config
    public static void save() {
        try { Files.writeString(file(), GSON.toJson(toJson())); }
        catch (Exception e) { WinterPvpClient.LOGGER.error("Could not save config", e); }
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        try { fromJson(JsonParser.parseString(Files.readString(f)).getAsJsonObject(), false); }
        catch (Exception e) { WinterPvpClient.LOGGER.error("Could not load config", e); }
    }

    // ------------------------------------------------------------------ profiles
    public static String cleanName(String n) {
        String c = n == null ? "" : n.replaceAll("[^A-Za-z0-9_-]", "");
        return c.isEmpty() ? "default" : c;
    }

    public static List<String> listProfiles() {
        List<String> out = new ArrayList<>();
        Path dir = profilesDir();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> s = Files.list(dir)) {
            s.forEach(p -> {
                String n = p.getFileName().toString();
                if (n.endsWith(".json")) out.add(n.substring(0, n.length() - 5));
            });
        } catch (IOException ignored) { }
        Collections.sort(out);
        return out;
    }

    public static void saveProfile(String name) {
        try {
            Files.createDirectories(profilesDir());
            Files.writeString(profilesDir().resolve(cleanName(name) + ".json"), GSON.toJson(toJson()));
        } catch (Exception e) { WinterPvpClient.LOGGER.error("Could not save profile", e); }
    }

    public static boolean loadProfile(String name) {
        Path f = profilesDir().resolve(cleanName(name) + ".json");
        if (!Files.exists(f)) return false;
        try { fromJson(JsonParser.parseString(Files.readString(f)).getAsJsonObject(), true); save(); return true; }
        catch (Exception e) { WinterPvpClient.LOGGER.error("Could not load profile", e); return false; }
    }

    public static boolean deleteProfile(String name) {
        try { return Files.deleteIfExists(profilesDir().resolve(cleanName(name) + ".json")); }
        catch (IOException e) { return false; }
    }

    // ------------------------------------------------------------------ clipboard sharing
    public static void exportClipboard() {
        Minecraft.getInstance().keyboardHandler.setClipboard(GSON.toJson(toJson()));
    }

    public static boolean importClipboard() {
        try {
            JsonObject root = JsonParser.parseString(Minecraft.getInstance().keyboardHandler.getClipboard()).getAsJsonObject();
            if (!root.has("modules")) return false;
            fromJson(root, true);
            save();
            return true;
        } catch (Exception e) { return false; }
    }

    public static void resetAll() {
        boolean wasMuted = Notifications.mute;
        Notifications.mute = true;
        try {
            for (Mod m : ModuleManager.ALL) {
                for (Setting<?> s : m.settings) s.reset();
                if (m.toggleable) m.setEnabled(m.isDefaultEnabled());
                m.favorite = false;
                if (m instanceof HudModule h) h.resetPos();
            }
            for (Mod m : ModuleManager.ALL) m.onConfigLoaded();
        } finally {
            Notifications.mute = wasMuted;
        }
    }
}
