package dev.winterpvp.module;

public enum Category {
    PVP("PVP", "X"), VISUAL("Visual", "V"), PERFORMANCE("Performance", "F"),
    GUI("GUI", "G"), SETTINGS("Settings", "S"), MISC("Miscellaneous", "M");

    public final String label, icon;

    Category(String label, String icon) { this.label = label; this.icon = icon; }
}
