package com.horsebook;

import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Petits dessins pixel pour illustrer le guide (aliments, selle, foudre…). */
public final class Sprites {

    private Sprites() {}

    private static final Map<Character, Integer> PAL = Map.ofEntries(
            Map.entry('r', 0xFFC8322A), Map.entry('R', 0xFF8E1E19), Map.entry('h', 0xFFF4A39E),
            Map.entry('g', 0xFFE8B52A), Map.entry('G', 0xFFB98612), Map.entry('y', 0xFFF8E27A),
            Map.entry('b', 0xFF6B4423), Map.entry('l', 0xFF4F9A3A), Map.entry('L', 0xFF2F6A22),
            Map.entry('w', 0xFFF8F8F8), Map.entry('W', 0xFFD6D6D6),
            Map.entry('k', 0xFFD9B44A), Map.entry('K', 0xFFA7852C), Map.entry('m', 0xFF8C2A1E),
            Map.entry('s', 0xFF5A3A1E), Map.entry('S', 0xFF3B2412), Map.entry('i', 0xFFB0B0B0),
            Map.entry('z', 0xFFFFE45A), Map.entry('Z', 0xFFFFFFC0),
            Map.entry('e', 0xFF8CF5A4), Map.entry('E', 0xFF26C251), Map.entry('f', 0xFF0F7A30), Map.entry('F', 0xFF075220),
            Map.entry('c', 0xFFB8875A), Map.entry('C', 0xFF7A5230));

    public static final String[] APPLE = {
            "....b.....", "....bl....", "..rrbrr...", ".rrrrrrrR.", "rhrrrrrrR.",
            "rhrrrrrrR.", "rrrrrrrrR.", ".rrrrrrR..", "..rRRRR...", ".........."};
    public static final String[] GOLDEN_APPLE = {
            "....b.....", "....bl....", "..ggbgg...", ".ggggggG..", "gyggggggG.",
            "gyggggggG.", "ggggggggG.", ".ggggggG..", "..gGGGG...", ".........."};
    public static final String[] GOLDEN_CARROT = {
            "......lL..", ".....llL..", "....ggl...", "...gyggG..", "..gygG....",
            ".ggggG....", "gygG......", "gG........", "..........", ".........."};
    public static final String[] SUGAR = {
            "..........", "..........", "..........", "....w.....", "...wWw....",
            "..wwwWw...", ".wWwwwww..", "wwwwWwwwW.", "WWWWWWWWW.", ".........."};
    public static final String[] WHEAT = {
            "..k.k.k...", ".kK.k.Kk..", "..kkkKk...", "...kKk....", "...kkk....",
            "....l.....", "....l.....", "...l.l....", "..l...l...", ".........."};
    public static final String[] HAY = {
            "kkkkkkkkkk", "kKkkkkkKkk", "mmmmmmmmmm", "kkkKkkkkkk", "kkkkkkKkkk",
            "mmmmmmmmmm", "kkKkkkkkkk", "kkkkkkkkKk", "KKKKKKKKKK", ".........."};
    public static final String[] LIGHTNING = {
            "......zz..", ".....zZ...", "....zZ....", "...zZ.....", "..zZzzzz..",
            ".....zZ...", "....zZ....", "...zZ.....", "..zZ......", ".z........"};
    public static final String[] SADDLE = {
            "..........", "..........", ".ssssss...", "sSSSSSSs..", "sSSSSSSSs.",
            ".s.....s..", ".s.....s..", ".i.....i..", "..........", ".........."};
    public static final String[] HEART = {
            ".rr..rr...", "rhrrrrrR..", "rrrrrrrR..", "rrrrrrrR..", ".rrrrrR...",
            "..rrrR....", "...rR.....", "....R.....", "..........", ".........."};

    public static final String[] EMERALD = {
            "...FFFF...", "..FeeEEF..", ".FeeEEEfF.", "FeeEEEEEfF", "FeEEEEEEfF",
            "FEEEEEEffF", ".FEEEEffF.", "..FEEffF..", "...FffF...", "....FF...."};
    public static final String[] LEAD = {
            "...cCCc...", "..cC..Cc..", "..c....c..", "..cC..Cc..", "...cCCiC..",
            "......iC..", ".......Cc.", "........Cc", ".........c", ".........."};

    public static void draw(GuiGraphicsExtractor g, String[] sprite, int x, int y, int scale) {
        Pixels pix = new Pixels(g, scale);
        for (int row = 0; row < sprite.length; row++) {
            for (int col = 0; col < sprite[row].length(); col++) {
                Integer c = PAL.get(sprite[row].charAt(col));
                if (c == null) continue;
                pix.px(x + col * scale, y + row * scale, c);
            }
        }
        pix.flush();
    }

    /** Barrière en bois de la largeur demandée. */
    public static void fence(GuiGraphicsExtractor g, int x, int y, int w) {
        for (int px = x; px < x + w; px += 12) g.fill(px, y, px + 3, y + 16, 0xFF8A5A2E);
        g.fill(x, y + 4, x + w, y + 6, 0xFF6B4423);
        g.fill(x, y + 10, x + w, y + 12, 0xFF6B4423);
    }

    /** Pile de couches de neige (mesure du saut). */
    public static void snow(GuiGraphicsExtractor g, int x, int y, int layers) {
        for (int i = 0; i < layers; i++) {
            int yy = y + (layers - 1 - i) * 3;
            g.fill(x, yy, x + 16, yy + 3, i % 2 == 0 ? 0xFFF8F8F8 : 0xFFE2E8EE);
        }
        g.fill(x + 18, y, x + 19, y + layers * 3, 0xFF3B2A1A);
    }
}
