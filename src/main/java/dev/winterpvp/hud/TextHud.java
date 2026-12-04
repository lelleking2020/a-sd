package dev.winterpvp.hud;

import dev.winterpvp.gui.Draw;
import dev.winterpvp.gui.Theme;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Setting;
import net.minecraft.client.gui.GuiGraphics;

/** Simple multi-line text widget. */
public abstract class TextHud extends HudModule {
    public final Setting.Color color;
    public final Setting.Bool shadow = add(new Setting.Bool("Text Shadow", true));
    private String[] lines;
    private int w = 8, h = 12;

    protected TextHud(String name, String desc, Category cat, int x, int y) {
        this(name, desc, cat, x, y, Theme.PALETTE[5]);
    }

    protected TextHud(String name, String desc, Category cat, int x, int y, int textColor) {
        super(name, desc, cat, x, y, true);
        this.color = add(new Setting.Color("Text Color", textColor));
    }

    protected abstract String text();

    @Override protected void prepare() {
        lines = text().split("\n", -1);
        w = 0;
        for (String l : lines) w = Math.max(w, Draw.width(l));
        w += 8;
        h = lines.length * 10 + 3;
    }

    @Override protected int contentWidth() { if (lines == null) prepare(); return w; }
    @Override protected int contentHeight() { if (lines == null) prepare(); return h; }

    @Override protected void draw(GuiGraphics g) {
        for (int i = 0; i < lines.length; i++) Draw.text(g, lines[i], 4, 3 + i * 10, color.get(), shadow.get());
    }
}
