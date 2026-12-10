package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Page de garde (à gauche) et sommaire en liens verts (à droite). */
public class CoverScreen extends BookScreen {

    /** Entrées du sommaire : chapitres du guide (n° de double page) puis sections. */
    private static final String[] KEYS = {
            "toc.guide.0", "toc.guide.2", "toc.guide.3", "toc.guide.4", "toc.guide.5",
            "toc.collection", "toc.others", "toc.list", "toc.breeding", "toc.stats", "toc.archives", "toc.settings"};
    private static final int[] GUIDE_SPREAD = {0, 2, 3, 4, 5};
    private static final Section[] SECTIONS = {
            Section.COLLECTION, Section.OTHERS, Section.LIST, Section.BREEDING, Section.STATS, Section.ARCHIVES, Section.SETTINGS};
    private static final int ROW = 14;

    public CoverScreen() {
        super(null);
    }

    @Override
    protected Section section() {
        return Section.COVER;
    }

    private int entryY(int i) {
        int y = top + 26 + i * ROW;
        return i >= GUIDE_SPREAD.length ? y + 14 : y; // place pour le titre « Carnet »
    }

    @Override
    protected void initPage() {
        for (int i = 0; i < KEYS.length; i++) {
            String name = L.t(KEYS[i]);
            int w = Math.min(pageW - 18, this.font.width(name) + 2);
            if (i < GUIDE_SPREAD.length) {
                int spread = GUIDE_SPREAD[i];
                link(rightX + 14, entryY(i) - 2, w, 12, () -> name, () -> {
                    if (riffleTo(Section.GUIDE, spread)) return; // on voit passer chaque page
                    startFlip(1, Section.GUIDE.ordinal() - Section.COVER.ordinal() + spread);
                    this.minecraft.gui.setScreen(new GuideScreen(spread));
                });
            } else {
                Section s = SECTIONS[i - GUIDE_SPREAD.length];
                link(rightX + 14, entryY(i) - 2, w, 12, () -> name, () -> goTo(s, 1));
            }
        }
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        Notebook nb = Notebook.get();

        // ----- Page de garde -----
        int cx = leftX + pageW / 2;
        int y = top + 6;
        g.fill(leftX + 10, y, leftX + pageW - 10, y + 1, GOLD);
        centered(g, L.t("cover.title"), cx, y + 8, COVER_DARK);
        g.fill(leftX + 10, y + 21, leftX + pageW - 10, y + 22, GOLD);

        int scale = 4;
        HorsePixelArt.draw(g, cx - HorsePixelArt.W * scale / 2, y + 32, scale, 2, 2);

        y += 32 + HorsePixelArt.H * scale + 10;
        if (this.minecraft.player != null) {
            centered(g, fit(L.t("cover.owner", this.minecraft.player.getGameProfile().name()), pageW), cx, y, INK);
        }
        centered(g, fit(Notebook.label(), pageW), cx, y + 11, INK_LIGHT);
        if (nb != null) {
            y += 30;
            centered(g, fit(L.t("cover.stats1", nb.activeCount(), nb.coatsOwned(), HorseInfo.TOTAL), pageW), cx, y, INK);
            centered(g, fit(L.t("cover.stats2", nb.favoriteCount(), nb.archivedList().size()), pageW), cx, y + 11, INK_LIGHT);
        }

        // ----- Sommaire -----
        title(g, L.t("toc.title"), rightX, top, pageW);
        text(g, L.t("toc.part_guide"), rightX, top + 14, INK_LIGHT);
        for (int i = 0; i < KEYS.length; i++) {
            if (i == GUIDE_SPREAD.length) text(g, L.t("toc.part_book"), rightX, entryY(i) - 13, INK_LIGHT);
            text(g, (i + 1) + ".", rightX, entryY(i), INK_LIGHT);
        }
    }
}
