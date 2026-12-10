package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 1re de couverture : livre fermé en cuir vert et dorures, avec des rubans marque-pages. */
public class FrontCoverScreen extends BookScreen {

    private static final Section[] RIBBONS = BookScreen.TABS;

    public FrontCoverScreen() {
        super(null);
    }

    @Override
    protected Section section() {
        return Section.FRONT_COVER;
    }

    @Override
    protected boolean closedBook() {
        return true;
    }

    @Override
    protected void initPage() {
        // Rubans de tissu qui dépassent du bas du livre
        int start = coverX + 34, step = (coverW - 60) / RIBBONS.length;
        for (int i = 0; i < RIBBONS.length; i++) {
            Section s = RIBBONS[i];
            ribbon(start + i * step, by + bh - 2, 9, 24, i, () -> goTo(s, 1)).setMessage(L.c("tab." + s.name().toLowerCase()));
        }
    }

    /** Tête de cheval dessinée par Mr_Cookie_112, passée en or (L clair, G or, M or moyen, D or sombre, K encre). */
    static final String[] HEAD = {
            "................................",
            "................................",
            ".................L..............",
            "...........L.....LL.............",
            "...........LL...LGDL............",
            "...........MGL.MGGDM............",
            "...........MDGMDDGDK............",
            "............MDDDDDGKM...........",
            ".............MGDGDGKGMM.........",
            "............LGGDGDGKGGGMM.......",
            "...........LGGDGGDGGKGGDDM......",
            "..........LGGGGGGGGGKGGGDD......",
            ".........LGLGGMMMGGGKGGGDDM.....",
            ".........LLGGGMKGGGGKGGGGDDM....",
            ".........LLGGGKKGGGGKGGGGDDD....",
            ".........LLGGGGGGGGGMGGGGGDD....",
            "........LGGGGGGGGGGKKGGGGGDDMMMM",
            ".......KKKGGGGGGGGKGKGGGGGGDDDDD",
            ".......LGGKKGGGGKKGGKGGGGGGDDDDD",
            "......LGGGGGKKKKGGGGKGGGGGGGDDDD",
            "......LGGGGGGKMKGGGGKGGGGGGGGGGM",
            ".....LGGGGGGGGKKGGGKGGGGGGGGGGM.",
            "....LGMGGGGGGGGKGGKGGGGGGGGGGGM.",
            "....LMKMGGGGGGGKKKKGGGGGGGGGGGM.",
            "...LKKKMGGMGGGGK...LGGGGGGGGGM..",
            "...LKGKMGMKKKKK.....LGGGGGGGM...",
            "....LGGGMM..........LGGGGGGGM...",
            ".....MMMMM..........LGGGGGGM....",
            "......LMM...........LGGGGMM.....",
            "....................LGGGM.......",
            "....................LMMM........",
            "....................L..........."};

    static int headColor(char c) {
        return switch (c) {
            case 'L' -> 0xFFF2D876;
            case 'G' -> 0xFFCEA62C;
            case 'M' -> 0xFFB28C1E;
            case 'D' -> 0xFF8C6C12;
            case 'K' -> 0xFF543E08;
            default -> 0;
        };
    }

    private void goldHead(GuiGraphicsExtractor g, int x, int y, int scale) {
        // ombre portée (comme une dorure en relief), puis la tête
        for (int pass = 0; pass < 2; pass++) {
            Pixels pix = new Pixels(g, scale);
            for (int r = 0; r < HEAD.length; r++) {
                for (int c = 0; c < HEAD[r].length(); c++) {
                    int col = headColor(HEAD[r].charAt(c));
                    if (col == 0) continue;
                    int px = x + c * scale + (pass == 0 ? 1 : 0), py = y + r * scale + (pass == 0 ? 1 : 0);
                    pix.px(px, py, pass == 0 ? 0x66000000 : col);
                }
            }
            pix.flush();
        }
    }

    private void ring(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(cx - dx - 1, cy + dy, cx - dx + 1, cy + dy + 1, color);
            g.fill(cx + dx - 1, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        leather(g, coverX, by, coverW, bh, true);
        int cx = coverX + 12 + (coverW - 12) / 2;
        int fw = coverW - 50;

        // Titre doré
        String title = L.t("cover.title");
        float scale = Math.min(2f, fw / (float) Math.max(1, this.font.width(title)));
        bigText(g, title, cx + 1, by + 31, GOLD_DARK, scale);
        bigText(g, title, cx, by + 30, GOLD, scale);

        // Ornement sous le titre
        int oy = by + 30 + (int) (10 * scale) + 6;
        g.fill(cx - 50, oy, cx - 6, oy + 1, GOLD);
        g.fill(cx + 6, oy, cx + 50, oy + 1, GOLD);
        g.fill(cx - 2, oy - 2, cx + 3, oy + 3, GOLD);
        g.fill(cx - 1, oy - 1, cx + 2, oy + 2, GOLD_LIGHT);

        // Médaillon avec un cheval doré
        int my2 = by + bh / 2 + 6;
        ring(g, cx, my2, 39, GOLD_DARK);
        ring(g, cx, my2, 37, GOLD);
        ring(g, cx, my2, 34, GOLD_DARK);
        goldHead(g, cx - 32, my2 - 32, 2);

        // Sous-titre
        String owner = this.minecraft.player != null ? this.minecraft.player.getGameProfile().name() : "";
        String sub = fit(L.t("front.subtitle", owner), fw);
        centered(g, sub, cx, by + bh - 50, GOLD_LIGHT);
        g.fill(cx - 30, by + bh - 38, cx + 30, by + bh - 37, GOLD_DARK);
    }
}
