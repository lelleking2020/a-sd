package dev.winterpvp.hud;

import dev.winterpvp.gui.Draw;
import dev.winterpvp.module.Category;
import dev.winterpvp.module.Mod;
import dev.winterpvp.module.Setting;
import dev.winterpvp.modules.GuiModules;
import net.minecraft.client.gui.GuiGraphics;

/** A draggable HUD widget. */
public abstract class HudModule extends Mod {
    public static final int CENTER_X = -5000, RIGHT_X = -6000, MID_Y = -2000;
    /** True while the HUD editor is open (hidden widgets show a preview). */
    public static boolean EDITING = false;

    public int x, y;
    private final int defX, defY;
    public final Setting.Num scale = add(new Setting.Num("Scale", 0.5f, 2.0f, 0.1f, 1.0f));
    public final Setting.Bool background;

    public static int midY(int offset) { return MID_Y - offset; }

    protected HudModule(String name, String desc, Category cat, int x, int y, boolean bg) {
        super(name, desc, cat);
        this.x = this.defX = x;
        this.y = this.defY = y;
        this.background = add(new Setting.Bool("Background", bg));
    }

    protected abstract int contentWidth();
    protected abstract int contentHeight();
    protected abstract void draw(GuiGraphics g);
    protected void prepare() { }
    protected boolean visible() { return true; }

    public float s() { return scale.get(); }
    public int width() { return Math.round(contentWidth() * s()); }
    public int height() { return Math.round(contentHeight() * s()); }
    public void resetPos() { x = defX; y = defY; }

    public void resolve() {
        var w = mc.getWindow();
        int sw = w.getGuiScaledWidth(), sh = w.getGuiScaledHeight();
        int cw = width(), ch = height();
        if (x == CENTER_X) x = (sw - cw) / 2;
        else if (x == RIGHT_X) x = sw - cw - 6;
        if (y <= MID_Y) y = sh / 2 + (MID_Y - y);
        x = Math.max(0, Math.min(Math.max(0, sw - cw), x));
        y = Math.max(0, Math.min(Math.max(0, sh - ch), y));
    }

    public final void render(GuiGraphics g) {
        prepare();
        if (!EDITING && !visible()) return;
        resolve();
        int w = contentWidth(), h = contentHeight();
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate((float) x, (float) y);
            pose.scale(s(), s());
            if (background.get()) Draw.rounded(g, 0, 0, w, h, GuiModules.radius(), GuiModules.hudBg());
            draw(g);
        } finally {
            pose.popMatrix();
        }
    }
}
