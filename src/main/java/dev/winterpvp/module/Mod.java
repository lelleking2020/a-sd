package dev.winterpvp.module;

import dev.winterpvp.Notifications;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

public abstract class Mod {
    public final String name, description;
    public final Category category;
    public final boolean toggleable;
    public final List<Setting<?>> settings = new ArrayList<>();
    protected final Minecraft mc = Minecraft.getInstance();

    private boolean enabled;
    private boolean defaultEnabled;

    // GUI animation state
    public boolean expanded;
    public float expandAnim, toggleAnim, hoverAnim;
    public boolean favorite;
    public KeyMapping keyMapping;

    protected Mod(String name, String description, Category category, boolean toggleable) {
        this.name = name; this.description = description; this.category = category; this.toggleable = toggleable;
        if (!toggleable) { enabled = true; defaultEnabled = true; toggleAnim = 1f; }
    }

    protected Mod(String name, String description, Category category) { this(name, description, category, true); }

    protected void defaultOn() { defaultEnabled = true; enabled = true; toggleAnim = 1f; }

    protected <S extends Setting<?>> S add(S s) { settings.add(s); return s; }

    public boolean isEnabled() { return enabled; }
    public boolean isDefaultEnabled() { return defaultEnabled; }

    public void setEnabled(boolean v) {
        if (!toggleable || v == enabled) return;
        enabled = v;
        if (v) onEnable(); else onDisable();
        Notifications.toggled(this, v);
        dev.winterpvp.Sounds.toggle(v);
    }

    /** Used by the config loader: no callbacks fired. */
    public void loadEnabled(boolean v) { if (toggleable) enabled = v; }

    public void toggle() { setEnabled(!enabled); }

    public void onEnable() { }
    public void onDisable() { }
    public void onTick() { }
    /** Called when the game closes so modules can restore vanilla options. */
    public void onShutdown() { }
    /** Called after a config / profile was loaded. */
    public void onConfigLoaded() { }
}
