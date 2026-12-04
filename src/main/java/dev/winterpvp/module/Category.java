package dev.winterpvp.module;

public enum Category {
    PVP("PVP"), VISUAL("Visual"), PERFORMANCE("Performance"), GUI("GUI"), SETTINGS("Settings"), MISC("Miscellaneous");

    public final String label;

    Category(String label) { this.label = label; }
}
