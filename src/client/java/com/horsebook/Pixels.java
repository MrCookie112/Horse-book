package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Optimisation des dessins en pixels : au lieu de dessiner chaque pixel séparément,
 * on regroupe les pixels voisins de la même couleur sur une même ligne en un seul rectangle.
 * Un cheval passe ainsi d'environ 120 rectangles à une trentaine.
 * Utilisation : px(...) pour chaque pixel, de gauche à droite, puis flush() à la fin.
 */
public final class Pixels {

    private final GuiGraphicsExtractor g;
    private final int size;
    private int rx, ry, rEnd, rc;
    private boolean open = false;

    public Pixels(GuiGraphicsExtractor g, int size) {
        this.g = g;
        this.size = size;
    }

    /** Un pixel (carré de « size ») dont le coin haut-gauche est en (x, y). */
    public void px(int x, int y, int color) {
        if (open && y == ry && x == rEnd && color == rc) {
            rEnd += size;
            return;
        }
        flush();
        rx = x;
        ry = y;
        rEnd = x + size;
        rc = color;
        open = true;
    }

    public void flush() {
        if (open && (rc >>> 24) != 0) g.fill(rx, ry, rEnd, ry + size, rc);
        open = false;
    }
}
