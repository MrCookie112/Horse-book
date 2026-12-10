package com.horsebook;

import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Page de garde d'une partie : « Le Guide », « Mon carnet », « Statistiques », « Archives » ou « Paramètres ».
 * À gauche : grand titre doré + illustration. À droite : présentation + liens vers les pages de la partie.
 */
public class PartTitleScreen extends BookScreen {

    public enum Kind { GUIDE, BOOK, BREEDING, STATS, ARCHIVES, SETTINGS }

    private final Kind kind;

    private static final String[] GUIDE_LINKS = {"toc.guide.0", "toc.guide.2", "toc.guide.3", "toc.guide.4", "toc.guide.5"};
    private static final int[] GUIDE_SPREADS = {0, 2, 3, 4, 5};
    private static final Section[] BOOK_SECTIONS = {Section.COLLECTION, Section.OTHERS, Section.LIST, Section.BREEDING, Section.STATS, Section.ARCHIVES, Section.SETTINGS};
    private static final String[] STATS_LINKS = {"part.stats.link0", "part.stats.link1", "part.stats.link2"};
    private static final String[] SETTINGS_LINKS = {"part.settings.link0", "part.settings.link1"};

    public PartTitleScreen(Kind kind) {
        super(null);
        this.kind = kind;
    }

    /** Ancien constructeur : true = le guide, false = mon carnet. */
    public PartTitleScreen(boolean guide) {
        this(guide ? Kind.GUIDE : Kind.BOOK);
    }

    @Override
    protected Section section() {
        return switch (kind) {
            case GUIDE -> Section.GUIDE_TITLE;
            case BOOK -> Section.BOOK_TITLE;
            case BREEDING -> Section.BREEDING_TITLE;
            case STATS -> Section.STATS_TITLE;
            case ARCHIVES -> Section.ARCHIVES_TITLE;
            case SETTINGS -> Section.SETTINGS_TITLE;
        };
    }

    private String key() {
        return kind.name().toLowerCase();
    }

    private int linkY(int i) {
        return top + 70 + i * 14;
    }

    /** Bas du grand titre (là où commence l'illustration). */
    private int titleBottom() {
        String t = L.t("part." + key() + ".title");
        float scale = Math.min(2.5f, (pageW - 20) / (float) Math.max(1, this.font.width(t)));
        return top + 42 + (int) (10 * scale) + 8;
    }

    private HorseRecord bestHorse() {
        Notebook nb = Notebook.get();
        HorseRecord best = null;
        if (nb != null) for (HorseRecord r : nb.active()) if (best == null || r.score() > best.score()) best = r;
        return best;
    }

    @Override
    protected void initPage() {
        switch (kind) {
            case GUIDE -> {
                for (int i = 0; i < GUIDE_LINKS.length; i++) {
                    int spread = GUIDE_SPREADS[i];
                    addLink(i, L.t(GUIDE_LINKS[i]), () -> {
                        if (riffleTo(Section.GUIDE, spread)) return;
                        startFlip(1, 1 + spread);
                        this.minecraft.gui.setScreen(new GuideScreen(spread));
                    });
                }
            }
            case BOOK -> {
                for (int i = 0; i < BOOK_SECTIONS.length; i++) {
                    Section s = BOOK_SECTIONS[i];
                    addLink(i, L.t("toc." + s.name().toLowerCase()), () -> goTo(s, 1));
                }
                // Clic sur le dessin de mon meilleur cheval = sa fiche
                HorseRecord best = bestHorse();
                if (best != null) {
                    int cx = leftX + pageW / 2, oy = titleBottom();
                    hiddenButton(cx - 34, oy + 16, 68, 52, () -> {
                        RecordListScreen.showInList(best);
                        goTo(Section.LIST, 1);
                    }).setMessage(L.c("part.book.open_best"));
                }
            }
            case STATS -> {
                for (int i = 0; i < STATS_LINKS.length; i++) {
                    int spread = i;
                    addLink(i, L.t(STATS_LINKS[i]), () -> {
                        if (riffleTo(Section.STATS, spread)) return;
                        startFlip(1, 1 + spread);
                        this.minecraft.gui.setScreen(new StatsScreen(spread));
                    });
                }
            }
            case SETTINGS -> {
                for (int i = 0; i < SETTINGS_LINKS.length; i++) {
                    int spread = i;
                    addLink(i, L.t(SETTINGS_LINKS[i]), () -> {
                        if (riffleTo(Section.SETTINGS, spread)) return;
                        startFlip(1, 1 + spread);
                        this.minecraft.gui.setScreen(new SettingsScreen(spread));
                    });
                }
            }
            case BREEDING -> {
                addLink(0, L.t("part.breeding.link0"), () -> goTo(Section.BREEDING, 1));
                addLink(1, L.t("part.breeding.link1"), () -> {
                    if (riffleTo(Section.GUIDE, 3)) return;
                    startFlip(-1, 7);
                    this.minecraft.gui.setScreen(new GuideScreen(3));
                });
            }
            case ARCHIVES -> addLink(archiveLinkRow(), L.t("part.archives.open"), () -> goTo(Section.ARCHIVES, 1));
        }
    }

    private void addLink(int row, String name, Runnable action) {
        int w = Math.min(pageW - 14, this.font.width(name) + 2);
        link(rightX + 12, linkY(row) - 2, w, 12, () -> name, action);
    }

    private int archiveLinkRow() {
        return RecordListScreen.reasons().length / 2 + 2;
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        // ----- Page de gauche : le grand titre -----
        int cx = leftX + pageW / 2;
        g.fill(leftX + 16, top + 30, leftX + pageW - 16, top + 31, GOLD);
        String t = L.t("part." + key() + ".title");
        float scale = Math.min(2.5f, (pageW - 20) / (float) Math.max(1, this.font.width(t)));
        bigText(g, t, cx, top + 42, COVER_DARK, scale);
        int oy = titleBottom();
        g.fill(leftX + 16, oy, leftX + pageW - 16, oy + 1, GOLD);
        g.fill(cx - 2, oy - 2, cx + 3, oy + 3, GOLD);
        drawIllustration(g, cx, oy, mx, my);

        // ----- Page de droite : présentation + chapitres -----
        title(g, L.t("part." + key() + ".subtitle"), rightX, top, pageW);
        paragraph(g, L.t("part." + key() + ".intro"), rightX, top + 20, pageW, INK, 11);
        int n = switch (kind) {
            case GUIDE -> GUIDE_LINKS.length;
            case BOOK -> BOOK_SECTIONS.length;
            case STATS -> STATS_LINKS.length;
            case BREEDING -> 2;
            case SETTINGS -> SETTINGS_LINKS.length;
            case ARCHIVES -> 0;
        };
        for (int i = 0; i < n; i++) bullet(g, linkY(i) + 3);
        if (kind == Kind.ARCHIVES) drawArchiveCounts(g);
    }

    private void bullet(GuiGraphicsExtractor g, int dy) {
        g.fill(rightX + 3, dy - 2, rightX + 4, dy + 3, GOLD_DARK);
        g.fill(rightX + 1, dy, rightX + 6, dy + 1, GOLD_DARK);
    }

    /** Archives : combien de montures par raison, sur 2 colonnes. */
    private void drawArchiveCounts(GuiGraphicsExtractor g) {
        Notebook nb = Notebook.get();
        String[] reasons = RecordListScreen.reasons();
        int colW = (pageW - 6) / 2;
        for (int i = 0; i < reasons.length; i++) {
            int count = 0;
            if (nb != null) for (HorseRecord r : nb.archivedList()) if (reasons[i].equals(r.archiveReason)) count++;
            int x = rightX + (i % 2) * (colW + 6), y = linkY(i / 2);
            text(g, fit(L.t("reason." + reasons[i]), colW - 20), x, y, INK);
            right(g, String.valueOf(count), x + colW, y, count > 0 ? COVER_DARK : INK_LIGHT);
            g.fill(x, y + 10, x + colW, y + 11, 0x18000000);
        }
        bullet(g, linkY(archiveLinkRow()) + 3);
    }

    // ---------- illustrations ----------

    private void drawIllustration(GuiGraphicsExtractor g, int cx, int oy, int mx, int my) {
        switch (kind) {
            case GUIDE -> centeredArt(g, OPEN_BOOK, cx, oy, 3); // un guide ouvert, avec son marque-page
            case BOOK -> {
                HorseRecord best = bestHorse();
                if (best != null) {
                    boolean hv = mx >= cx - 34 && mx < cx + 34 && my >= oy + 16 && my < oy + 68;
                    int hop = hv ? (int) Math.round(-Math.abs(Math.sin(System.currentTimeMillis() / 150.0)) * 3) : 0;
                    HorsePixelArt.drawRecord(g, cx - 32, oy + 18 + hop, 4, best);
                    centered(g, fit(L.t("part.book.best", best.displayName()), pageW), cx, oy + 70, hv ? GREEN : INK_LIGHT);
                } else {
                    // pas encore de cheval noté : un cheval bai par défaut, sans raccourci
                    HorsePixelArt.draw(g, cx - 32, oy + 18, 4, 3, 0);
                }
            }
            case STATS -> centeredArt(g, TROPHY, cx, oy, 3);
            case ARCHIVES -> centeredArt(g, CHEST, cx, oy, 3);
            case SETTINGS -> {
                // une seule grande roue dentée dorée, au centre, qui tourne doucement
                int r = 30;
                int gy = oy + Math.max(8, (bottom - oy - 2 * r) / 2 - 6) + r;
                gear(g, cx + 1, gy + 1, r, 0x30000000, 0x30000000, System.currentTimeMillis() / 1400.0);
                gear(g, cx, gy, r, 0xFFC9A227, 0xFF8E6E12, System.currentTimeMillis() / 1400.0);
            }
            case BREEDING -> {
                // deux chevaux face à face, un coeur entre eux, et le poulain devant
                int base = oy + Math.max(8, (bottom - oy - 60) / 2 - 6);
                HorsePixelArt.draw(g, cx - 70, base, 3, 2, 0);
                HorsePixelArt.drawMirrored(g, cx + 22, base, 3, 3, 1);
                Sprites.draw(g, Sprites.HEART, cx - 10, base + 2, 2);
                HorsePixelArt.draw(g, cx - 16, base + 38, 2, 2, 1);
            }
        }
    }

    private static final Map<Character, Integer> PAL = Map.ofEntries(
            Map.entry('y', 0xFFF2D876), Map.entry('g', 0xFFC9A227), Map.entry('G', 0xFF8E6E12),
            Map.entry('r', 0xFFC8322A), Map.entry('R', 0xFF8E1E19), Map.entry('w', 0xFFFFFFFF),
            Map.entry('b', 0xFF8A5A2E), Map.entry('B', 0xFF6B4423), Map.entry('d', 0xFF4A2E16),
            Map.entry('p', 0xFFF8F0DA), Map.entry('P', 0xFFD8C9A0), Map.entry('n', 0xFF3B2A1A),
            Map.entry('i', 0xFFC4C4C4), Map.entry('I', 0xFF8A8A8A), Map.entry('s', 0xFF4A4A4A),
            Map.entry('l', 0xFF6AAA44), Map.entry('L', 0xFF3E7A2A),
            Map.entry('m', 0xFF462814), Map.entry('h', 0xFFB0602A), Map.entry('k', 0xFF000000), Map.entry('c', 0xFF4F7A3A),
            Map.entry('v', 0xFF2F4A22), Map.entry('x', 0xFFC8B890), Map.entry('z', 0xFFE0D2AE));

    private static final String[] OPEN_BOOK = {
            "....................r.......",
            "...ppppppp...xz...pprpppp...",
            ".ppppppppppppxzppppprpppppp.",
            "cppppppppppppxzpppprrrpppppc",
            "cppppppppppppxzpnnnnrnnnnppc",
            "cpppmmpppppppxzppppppppppppc",
            "cpphhmpppppppxzpnnnnnnnppppc",
            "cphkhmhhhhmppxzppppppppppppc",
            "cppphhhhhhpmpxzpnnnnnnnnnppc",
            "cpppphppphpppxzppppppppppppc",
            "cpppphppphpppxzpnnnnnnnppppc",
            "cppppppppppppxzppppppppppppc",
            "cpnnnnnnnnnnpxzpnnnnnnnnnppc",
            "cppppppppppppxzppppppppppppc",
            "cpnnnnnnnnpppxzpnnnnnnnppppc",
            "cppppppppppppxzppppppppppppc",
            "cppppppppppppxzppppppppppppc",
            "cPPPPPPPPPPPPxzPPPPPPPPPPPPc",
            "vvvvvvvvvvvvvvvvvvvvvvvvvvvv"};
    private static final String[] TROPHY = {
            "................................",
            ".........gggggggggggGGGG........",
            "......gg.ggyyygggggggGGGGG......",
            "....lgg..ggyyygggggggGGG.GGl....",
            ".lLL.g...ggyyygggggggGGG..G.LLl.",
            "..lLlg....ggyyggggggGGG...GlLl..",
            ".lLL.gg...ggyyggggggGGG..GG.LLl.",
            "..lLl.gg...gyyggggggGG..GG.lLl..",
            "..lL........gggggggGG.......LLl.",
            "...lLl.......gggggGG......l.Ll..",
            "..lLL.........gggGG........LLl..",
            "...lL.l........gG........l.Ll...",
            "...lLL.........gG.........LLl...",
            "....lL.l.......gG.......l.Ll....",
            "....lLL......ggggGG......LLl....",
            ".....lL.l.BBBBBBBBBBBB.l.Ll.....",
            "......lL..BbbbbbbbbbbB..Ll......",
            ".......lL.BbyyyyyyyybB.Ll.......",
            ".........LBbbbbbbbbbbBL.........",
            "..........BBBBBBBBBBBBL.........",
            "................................",
            "................................"};
    private static final String[] CHEST = {
            "..........r.r.........",
            "...PppppppprppppppP...",
            "...PPpppppprpppppPP...",
            "...PPPPPPPPrPPPPPPP...",
            ".BBBBBBBBBRBRBBBBBBBB.",
            ".BbbbbBbbbbbbbbBbbbbB.",
            ".BIIIIBIIIIIIIIBIIIIB.",
            ".BbbbbBbbbbbbbbBbbbbB.",
            ".BbbbbBbbgGGgbbBbbbbB.",
            ".ddddddddgyggdddddddd.",
            ".BbbbbBbbggngbbBbbbbB.",
            ".BbbbbBbbggggbbBbbbbB.",
            ".BbbbbBbbbbbbbbBbbbbB.",
            ".BIIIIBIIIIIIIIBIIIIB.",
            ".BbbbbBbbbbbbbbBbbbbB.",
            ".BbbbbBbbbbbbbbBbbbbB.",
            ".BBBBBBBBBBBBBBBBBBBB."};

    /** Dessin centré dans la page, au milieu de la place qui reste sous le titre ; renvoie son y. */
    private int centeredArt(GuiGraphicsExtractor g, String[] px, int cx, int oy, int sc) {
        int w = px[0].length() * sc, h = px.length * sc;
        int y = oy + Math.max(8, (bottom - oy - h) / 2 - 6);
        art(g, px, cx - w / 2, y, sc);
        return y;
    }

    private void art(GuiGraphicsExtractor g, String[] px, int x, int y, int sc) {
        for (int pass = 0; pass < 2; pass++) {
            Pixels pix = new Pixels(g, sc);
            for (int r = 0; r < px.length; r++) {
                for (int c = 0; c < px[r].length(); c++) {
                    Integer col = PAL.get(px[r].charAt(c));
                    if (col == null) continue;
                    int ox = x + c * sc + (pass == 0 ? 1 : 0), oy = y + r * sc + (pass == 0 ? 1 : 0);
                    pix.px(ox, oy, pass == 0 ? 0x30000000 : col);
                }
            }
            pix.flush();
        }
    }

    /** Roue dentée qui tourne doucement (dessinée pixel par pixel). */
    private void gear(GuiGraphicsExtractor g, int cx, int cy, int r, int light, int dark, double angle) {
        int teeth = 8;
        int inner = r * 3 / 4, hole = r / 3;
        Pixels pix = new Pixels(g, 1);
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                double d = Math.sqrt(dx * dx + dy * dy);
                if (d < hole || d > r) continue;
                double a = Math.atan2(dy, dx) - angle;
                double tooth = Math.cos(a * teeth);
                double outer = tooth > 0.3 ? r : inner;
                if (d > outer) continue;
                int col = d > outer - 1.5 || d < hole + 1.5 ? dark : light;
                pix.px(cx + dx, cy + dy, col);
            }
        }
        pix.flush();
    }
}
