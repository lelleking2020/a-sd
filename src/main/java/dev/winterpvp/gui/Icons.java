package dev.winterpvp.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Tiny 9x9 pixel icons for the sidebar. Index 0 = favorites, then the categories in enum order. */
public final class Icons {
    private static final String[][] MAP = {
            { // 0 favorites (star)
                    "....#....",
                    "....#....",
                    "...###...",
                    "#########",
                    ".#######.",
                    "..#####..",
                    "..##.##..",
                    ".##...##.",
                    ".#.....#."},
            { // 1 pvp (crossed blades)
                    "##.....##",
                    "###...###",
                    ".###.###.",
                    "..#####..",
                    "...###...",
                    "..#####..",
                    ".###.###.",
                    "###...###",
                    "##.....##"},
            { // 2 visual (eye)
                    ".........",
                    "..#####..",
                    ".#.....#.",
                    "#..###..#",
                    "#.#####.#",
                    "#..###..#",
                    ".#.....#.",
                    "..#####..",
                    "........."},
            { // 3 performance (bolt)
                    ".....###.",
                    "....###..",
                    "...###...",
                    "..######.",
                    "....###..",
                    "...###...",
                    "..###....",
                    "..##.....",
                    "..#......"},
            { // 4 gui (grid)
                    ".........",
                    ".###.###.",
                    ".###.###.",
                    ".###.###.",
                    ".........",
                    ".###.###.",
                    ".###.###.",
                    ".###.###.",
                    "........."},
            { // 5 settings (sliders)
                    ".........",
                    "#########",
                    "..###....",
                    ".........",
                    "#########",
                    ".....###.",
                    ".........",
                    "#########",
                    ".###....."},
            { // 6 misc (dots)
                    ".........",
                    ".........",
                    ".........",
                    ".##.##.##",
                    ".##.##.##",
                    ".........",
                    ".........",
                    ".........",
                    "........."},
    };

    private Icons() { }

    public static void draw(GuiGraphics g, int id, int cx, int cy, int color) {
        String[] m = MAP[Math.max(0, Math.min(MAP.length - 1, id))];
        int x0 = cx - 4, y0 = cy - 4;
        for (int r = 0; r < m.length; r++) {
            String row = m[r];
            int c = 0;
            while (c < row.length()) {
                if (row.charAt(c) == '#') {
                    int start = c;
                    while (c < row.length() && row.charAt(c) == '#') c++;
                    Draw.rect(g, x0 + start, y0 + r, c - start, 1, color);
                } else {
                    c++;
                }
            }
        }
    }
}
