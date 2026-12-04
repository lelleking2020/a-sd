package dev.winterpvp.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.winterpvp.gui.Theme;

import java.util.function.Consumer;

public abstract class Setting<T> {
    public final String name;
    protected T value;
    protected final T def;
    public Consumer<T> onChange;

    protected Setting(String name, T def) { this.name = name; this.def = def; this.value = def; }

    public T get() { return value; }
    public void set(T v) { this.value = v; if (onChange != null) onChange.accept(v); }
    public void reset() { set(def); }
    public void setSilent(T v) { this.value = v; }
    public void listen(Runnable r) { this.onChange = v -> r.run(); }
    public abstract JsonElement save();
    public abstract void load(JsonElement e);

    public static class Bool extends Setting<Boolean> {
        public Bool(String name, boolean def) { super(name, def); }
        public void toggle() { set(!value); }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsBoolean(); }
    }

    public static class Num extends Setting<Float> {
        public final float min, max, step;
        public Num(String name, float min, float max, float step, float def) {
            super(name, def); this.min = min; this.max = max; this.step = step;
        }
        @Override public void set(Float v) {
            float c = Math.max(min, Math.min(max, v));
            if (step > 0) c = Math.round((c - min) / step) * step + min;
            c = Math.max(min, Math.min(max, c));
            super.set(Math.round(c * 1000f) / 1000f);
        }
        public float f() { return value; }
        public int i() { return Math.round(value); }
        public float fraction() { return (value - min) / (max - min); }
        public String display() {
            if (step >= 1f) return String.valueOf(Math.round(value));
            return String.format(step < 0.1f ? "%.2f" : "%.1f", value);
        }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) {
            if (e != null && e.isJsonPrimitive()) value = Math.max(min, Math.min(max, e.getAsFloat()));
        }
    }

    public static class Mode extends Setting<String> {
        public final String[] options;
        public Mode(String name, String def, String... options) { super(name, def); this.options = options; }
        public int index() {
            for (int i = 0; i < options.length; i++) if (options[i].equals(value)) return i;
            return 0;
        }
        public void cycle(int dir) { set(options[(index() + dir + options.length) % options.length]); }
        public boolean is(String s) { return value.equals(s); }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) {
            if (e != null && e.isJsonPrimitive()) {
                String s = e.getAsString();
                for (String o : options) if (o.equals(s)) { value = s; return; }
            }
        }
    }

    public static class Color extends Setting<Integer> {
        public Color(String name, int def) { super(name, def); }
        public void cycle(int dir) {
            int n = Theme.PALETTE.length;
            set(Theme.PALETTE[(Theme.paletteIndex(value) + dir + n) % n]);
        }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsInt(); }
    }

    public static class Action extends Setting<Boolean> {
        public final Runnable run;
        public Action(String name, Runnable run) { super(name, false); this.run = run; }
        @Override public void set(Boolean v) { }
        @Override public void reset() { }
        @Override public JsonElement save() { return null; }
        @Override public void load(JsonElement e) { }
    }

    public static class Text extends Setting<String> {
        public final int maxLen;
        public final boolean hexOnly;
        public Text(String name, String def, int maxLen, boolean hexOnly) { super(name, def); this.maxLen = maxLen; this.hexOnly = hexOnly; }
        public boolean accepts(int cp) {
            if (cp < 32 || cp == 127) return false;
            if (hexOnly) return "0123456789abcdefABCDEF".indexOf(cp) >= 0;
            return Character.isLetterOrDigit(cp) || cp == '_' || cp == '-';
        }
        @Override public JsonElement save() { return new JsonPrimitive(value); }
        @Override public void load(JsonElement e) { if (e != null && e.isJsonPrimitive()) value = e.getAsString(); }
    }
}
