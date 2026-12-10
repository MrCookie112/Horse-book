package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * 4e de couverture : résumé du livre signé par le joueur, mention de l'éditeur
 * et le médaillon de la couverture frappé en relief dans le cuir. Pas de marque-pages.
 */
public class BackCoverScreen extends BookScreen {

    public BackCoverScreen() {
        super(null);
    }

    @Override
    protected Section section() {
        return Section.BACK_COVER;
    }

    @Override
    protected boolean closedBook() {
        return true;
    }

    // Petit secret : cliquer sur le nom de l'auteur lance la grosse fête (avec des cookies !)

    @Override
    protected void initPage() {
        int x0 = coverX + 22;
        String author = L.t("back.author");
        PaperButton egg = clickArea(x0 + 2, by + bh - 24, (int) (this.font.width(author) * 0.75f) + 2, 8, b -> {
            Party.beginSecret();
        });
        egg.silent = true; // pas de bruit, pas d'info-bulle : c'est un secret
    }

    private void heartLine(GuiGraphicsExtractor g, String line, int x, int y) {
        String[] parts = line.split("♥", -1);
        int cx = x;
        for (int i = 0; i < parts.length; i++) {
            text(g, parts[i], cx, y, GOLD_LIGHT);
            cx += this.font.width(parts[i]);
            if (i < parts.length - 1) {
                heart(g, cx, y + 1, 0xFFE0607A);
                cx += this.font.width("♥");
            }
        }
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        leather(g, coverX, by, coverW, bh, false);
        int x0 = coverX + 22, w = coverW - 48;

        // Résumé, comme au dos d'un vrai livre, signé par le joueur ; les ♥ deviennent de petits coeurs roses
        int y = by + 28;
        for (String para : L.t("back.summary").split("\n")) {
            for (String line : wrap(para, w)) {
                heartLine(g, line, x0 + (w - this.font.width(line)) / 2, y);
                y += 11;
            }
            y += 5;
        }
        String owner = this.minecraft.player != null ? this.minecraft.player.getGameProfile().name() : "";
        String sign = "— " + owner;
        text(g, sign, x0 + w - this.font.width(sign) - 6, y + 2, GOLD);

        // Le médaillon de la couverture, frappé en relief dans le cuir (vert sur vert)
        int areaTop = y + 14, areaBottom = by + bh - 34;
        int diameter = Math.min(84, areaBottom - areaTop);
        if (diameter > 30) {
            float f = diameter / 84f;
            int mcx = x0 + w / 2, mcy = areaTop + diameter / 2;
            g.pose().pushMatrix();
            g.pose().translate(mcx, mcy);
            g.pose().scale(f);
            embossedRing(g, 39);
            embossedRing(g, 34);
            embossedHead(g, -32, -32, 2);
            g.pose().popMatrix();
        }

        // Mention discrète de l'éditeur
        small(g, fitSmall(L.t("back.publisher"), w), x0 + 2, by + bh - 30, GOLD_DARK);
        small(g, fitSmall(L.t("back.author"), w), x0 + 2, by + bh - 23, GOLD_DARK);
    }

    private static final int EMBOSS_LIGHT = 0xFF35552D, EMBOSS_SHADOW = 0xFF223B1C;

    private static int greenOf(char c) {
        return switch (c) {
            case 'L' -> 0xFF33522B;
            case 'G' -> 0xFF2F4D28;
            case 'M' -> 0xFF2D4A26;
            case 'D' -> 0xFF284322;
            case 'K' -> 0xFF203819;
            default -> 0;
        };
    }

    /** Tête de cheval de la couverture, en relief : reflet en haut à gauche, ombre en bas à droite. */
    private void embossedHead(GuiGraphicsExtractor g, int x, int y, int sc) {
        String[] head = FrontCoverScreen.HEAD;
        for (int pass = 0; pass < 3; pass++) {
            Pixels pix = new Pixels(g, sc);
            for (int r = 0; r < head.length; r++) {
                for (int c = 0; c < head[r].length(); c++) {
                    int col = greenOf(head[r].charAt(c));
                    if (col == 0) continue;
                    int off = pass == 0 ? -1 : pass == 1 ? 1 : 0;
                    int px = x + c * sc + off, py = y + r * sc + off;
                    pix.px(px, py, pass == 0 ? EMBOSS_LIGHT : pass == 1 ? EMBOSS_SHADOW : col);
                }
            }
            pix.flush();
        }
    }

    /** Cercle creusé dans le cuir : ombre en haut à gauche, reflet en bas à droite. */
    private void embossedRing(GuiGraphicsExtractor g, int r) {
        int steps = (int) (Math.PI * 2 * r * 2);
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            int px = (int) Math.round(Math.cos(a) * r), py = (int) Math.round(Math.sin(a) * r);
            boolean upperLeft = px + py < 0;
            int ix = (int) Math.round(Math.cos(a) * (r - 1)), iy = (int) Math.round(Math.sin(a) * (r - 1));
            g.fill(px, py, px + 1, py + 1, upperLeft ? EMBOSS_SHADOW : EMBOSS_LIGHT);
            g.fill(ix, iy, ix + 1, iy + 1, upperLeft ? EMBOSS_LIGHT : EMBOSS_SHADOW);
        }
    }
}
