package dev.winterpvp.module;

import com.google.gson.*;
import dev.winterpvp.WinterPvpClient;
import dev.winterpvp.hud.HudModule;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Config() { }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("winterpvp.json"); }

    public static void save() {
        try {
            JsonObject mods = new JsonObject();
            for (Mod m : ModuleManager.ALL) {
                JsonObject o = new JsonObject();
                if (m.toggleable) o.addProperty("enabled", m.isEnabled());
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
            Files.writeString(file(), GSON.toJson(root));
        } catch (Exception e) {
            WinterPvpClient.LOGGER.error("Could not save config", e);
        }
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            JsonObject mods = root.getAsJsonObject("modules");
            if (mods == null) return;
            for (Mod m : ModuleManager.ALL) {
                if (!mods.has(m.name)) continue;
                JsonObject o = mods.getAsJsonObject(m.name);
                if (o.has("enabled")) m.loadEnabled(o.get("enabled").getAsBoolean());
                if (m instanceof HudModule h && o.has("x") && o.has("y")) {
                    h.x = o.get("x").getAsInt();
                    h.y = o.get("y").getAsInt();
                }
                JsonObject s = o.has("settings") ? o.getAsJsonObject("settings") : null;
                if (s == null) continue;
                for (Setting<?> st : m.settings) if (s.has(st.name)) st.load(s.get(st.name));
            }
        } catch (Exception e) {
            WinterPvpClient.LOGGER.error("Could not load config", e);
        }
    }

    public static void resetAll() {
        for (Mod m : ModuleManager.ALL) {
            for (Setting<?> s : m.settings) s.reset();
            if (m.toggleable) m.setEnabled(m.isDefaultEnabled());
            if (m instanceof HudModule h) h.resetPos();
        }
    }
}
