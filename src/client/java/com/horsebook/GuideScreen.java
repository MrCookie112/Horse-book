package com.horsebook;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Le guide des équidés : 6 doubles pages aérées et illustrées.
 * Les textes peuvent contenir des liens [[texte|cible]] :
 *   cible « g3 » = double page 3 du guide, « s:BREEDING » = une section du carnet.
 */
public class GuideScreen extends BookScreen {

    public static final int SPREADS = 6;
    private static final int LINE = 11;
    private static final int PARA = 5;
    private static final Pattern LINK = Pattern.compile("\\[\\[(.+?)\\|(.+?)]]");

    private int spread;

    public GuideScreen(int spread) {
        super(null);
        this.spread = Math.max(0, Math.min(SPREADS - 1, spread));
    }

    @Override
    protected Section section() {
        return Section.GUIDE;
    }

    @Override
    protected int internalPageCount() {
        return SPREADS;
    }

    @Override
    protected int internalPage() {
        return spread;
    }

    @Override
    protected void setInternalPage(int p) {
        spread = p;
        this.rebuildWidgets(); // les liens changent de place
    }

    // ---------- texte avec liens ----------

    /** glue = collé au mot précédent, sans espace (ex. le point juste après un lien). */
    private record Tok(String word, String target, boolean glue) {}

    private record Placed(String word, String target, int x, int y) {}

    /** Découpe un paragraphe en mots, en gardant la cible des mots qui font partie d'un lien. */
    private static List<Tok> tokens(String para) {
        List<Tok> out = new ArrayList<>();
        Matcher m = LINK.matcher(para);
        int last = 0;
        while (m.find()) {
            addWords(out, para.substring(last, m.start()), null, last > 0);
            addWords(out, m.group(1), m.group(2), last > 0 && m.start() == last);
            last = m.end();
        }
        addWords(out, para.substring(last), null, last > 0);
        return out;
    }

    private static void addWords(List<Tok> out, String chunk, String target, boolean afterLink) {
        boolean first = true;
        boolean glueFirst = afterLink && !chunk.startsWith(" ");
        for (String w : chunk.split(" ")) {
            if (w.isEmpty()) {
                first = false;
                continue;
            }
            // le chinois n'a pas d'espaces : chaque caractère devient un petit mot « collé » au précédent
            List<String> pieces = BookScreen.splitCjk(w);
            for (int i = 0; i < pieces.size(); i++) {
                boolean glue = i > 0 || (first && glueFirst && !out.isEmpty());
                out.add(new Tok(pieces.get(i), target, glue));
            }
            first = false;
        }
    }

    /** Place tous les mots d'une page (même calcul pour le dessin et pour les zones cliquables). */
    private List<Placed> layout(String text, int x, int y, int w, int[] endY) {
        List<Placed> out = new ArrayList<>();
        int space = this.font.width(" ");
        for (String para : text.split("\n")) {
            int cx = x;
            for (Tok t : tokens(para)) {
                int tw = this.font.width(t.word());
                if (t.glue() && cx > x) cx -= space;
                if (cx > x && cx + tw > x + w) {
                    cx = x;
                    y += LINE;
                }
                out.add(new Placed(t.word(), t.target(), cx, y));
                cx += tw + space;
            }
            y += LINE + PARA;
        }
        endY[0] = y;
        return out;
    }

    private boolean customLeft() {
        return spread == 4; // la page des aliments est une liste illustrée
    }

    private String pageText(String side) {
        return L.t("guide." + spread + "." + side + ".text");
    }

    @Override
    protected void initPage() {
        if (openAtEnd) {
            spread = SPREADS - 1;
            openAtEnd = false;
        }
        // Zones cliquables des liens
        for (int side = 0; side < 2; side++) {
            if (side == 0 && customLeft()) continue;
            int x = side == 0 ? leftX : rightX;
            List<Placed> placed = layout(pageText(side == 0 ? "left" : "right"), x, top + 19, pageW, new int[1]);
            for (Placed p : placed) {
                if (p.target() == null) continue;
                String target = p.target();
                clickArea(p.x(), p.y() - 1, this.font.width(p.word()) + 3, LINE, b -> follow(target));
            }
        }
    }

    private void follow(String target) {
        if (target.startsWith("g")) {
            int to = Integer.parseInt(target.substring(1));
            if (to == spread) return;
            if (riffleTo(Section.GUIDE, to)) return; // on voit passer chaque double page
            startFlip(to > spread ? 1 : -1, Math.abs(to - spread));
            setInternalPage(to);
            updateCorners();
        } else if (target.startsWith("s:")) {
            goTo(Section.valueOf(target.substring(2)), 1);
        }
    }

    private int drawText(GuiGraphicsExtractor g, String text, int x, int y, int mx, int my) {
        int[] end = new int[1];
        for (Placed p : layout(text, x, y, pageW, end)) {
            if (p.target() == null) {
                text(g, p.word(), p.x(), p.y(), INK);
            } else {
                int w = this.font.width(p.word());
                boolean hover = mx >= p.x() && mx < p.x() + w + 3 && my >= p.y() - 1 && my < p.y() + LINE - 1;
                int c = hover ? 0xFF1F5A14 : GREEN;
                text(g, p.word(), p.x(), p.y(), c);
                g.fill(p.x(), p.y() + 9, p.x() + w + 4, p.y() + 10, c);
            }
        }
        return end[0];
    }

    private void page(GuiGraphicsExtractor g, String side, int x, int pageNumber, int mx, int my) {
        String base = "guide." + spread + "." + side;
        title(g, L.t(base + ".title"), x, top, pageW);
        int y = top + 19;
        if (side.equals("left") && customLeft()) y = foodList(g, x, y);
        else y = drawText(g, pageText(side), x, y, mx, my);

        int illusBottom = bottom - 13;
        int h = illustrationHeight(spread, side);
        if (h > 0 && y + 4 <= illusBottom - h) illustrate(g, spread, side, x, illusBottom - h);

        String n = String.valueOf(pageNumber);
        text(g, n, x + (pageW - this.font.width(n)) / 2, bottom - 9, INK_LIGHT);
    }

    // ---------- liste illustrée des aliments ----------

    private static final String[] FOOD = {"sugar", "wheat", "apple", "golden_carrot", "golden_apple", "hay"};

    private int foodList(GuiGraphicsExtractor g, int x, int y) {
        y = drawText(g, pageText("left"), x, y, -1, -1);
        for (String f : FOOD) {
            String[] sprite = switch (f) {
                case "sugar" -> Sprites.SUGAR;
                case "wheat" -> Sprites.WHEAT;
                case "apple" -> Sprites.APPLE;
                case "golden_carrot" -> Sprites.GOLDEN_CARROT;
                case "golden_apple" -> Sprites.GOLDEN_APPLE;
                default -> Sprites.HAY;
            };
            food(g, sprite, x, y, 2);
            text(g, L.t("guide.food." + f), x + 24, y, INK);
            text(g, fit(L.t("guide.food." + f + ".effect"), pageW - 24), x + 24, y + 10, INK_LIGHT);
            y += 22;
        }
        return y;
    }

    // ---------- illustrations ----------

    private int illustrationHeight(int s, String side) {
        return switch (s * 2 + (side.equals("left") ? 0 : 1)) {
            case 0, 1, 2, 4, 6, 7, 9, 10, 11 -> 36;
            case 3, 5 -> 28;
            default -> 0;
        };
    }

    /** Petite selle posée sur le dos d'un cheval dessiné en échelle 2. */
    private void saddleOn(GuiGraphicsExtractor g, int hx, int hy) {
        int s = 2;
        g.fill(hx + 6 * s, hy + 4 * s - 2, hx + 11 * s, hy + 5 * s, 0xFF5A3A1E);   // siège
        g.fill(hx + 5 * s, hy + 3 * s, hx + 6 * s, hy + 5 * s, 0xFF3B2412);       // pommeau
        g.fill(hx + 11 * s, hy + 3 * s, hx + 12 * s, hy + 5 * s, 0xFF3B2412);     // troussequin
        g.fill(hx + 8 * s, hy + 5 * s, hx + 8 * s + 1, hy + 8 * s, 0xFF3B2412);   // étrivière
        g.fill(hx + 8 * s - 1, hy + 8 * s, hx + 8 * s + 3, hy + 8 * s + 2, 0xFFB0B0B0); // étrier
    }

    private void illustrate(GuiGraphicsExtractor g, int s, String side, int x, int y) {
        int cx = x + pageW / 2;
        switch (s * 2 + (side.equals("left") ? 0 : 1)) {
            case 0 -> { // un petit troupeau dans l'herbe
                g.fill(x + 10, y + 30, x + pageW - 10, y + 32, 0xFF7DB54A);
                horse(g, cx - 60, y + 6, 2, 3, 0);
                horse(g, cx - 16, y + 6, 2, 1, 1);
                species(g, cx + 28, y + 6, 2, "minecraft:donkey", 0, 0, -1);
            }
            case 1 -> { // les variantes côte à côte
                String[] sp = {HorseInfo.HORSE, "minecraft:donkey", "minecraft:mule", "minecraft:zombie_horse", "minecraft:skeleton_horse"};
                int step = Math.min(38, pageW / 5);
                for (int i = 0; i < sp.length; i++) species(g, x + 4 + i * step, y + 8, 2, sp[i], 2, 0, -1);
            }
            case 2 -> { // foudre + cheval squelette
                Sprites.draw(g, Sprites.LIGHTNING, cx - 40, y, 3);
                spots.add(new Spot(cx - 40, y, 30, 30, null, -1)); // éclair cliquable
                species(g, cx - 6, y + 8, 2, "minecraft:skeleton_horse", 0, 0, -1);
            }
            case 3 -> { // exemple de barres
                text(g, L.t("stat.speed"), x, y, INK);
                bar(g, x + 50, y + 2, pageW - 50, 70);
                text(g, L.t("stat.jump"), x, y + 10, INK);
                bar(g, x + 50, y + 12, pageW - 50, 45);
                text(g, L.t("stat.hearts"), x, y + 20, INK);
                bar(g, x + 50, y + 22, pageW - 50, Math.min(100, Settings.get().shinyThreshold));
            }
            case 4 -> { // cheval apprivoisé, sellé, avec un coeur au-dessus
                int hx = cx - 16, hy = y + 10 + hop(cx - 16, y + 10, 32, 24, HorseInfo.HORSE);
                HorsePixelArt.draw(g, hx, hy, 2, 3, 1);
                saddleOn(g, hx, hy);
                food(g, Sprites.HEART, hx + 2, y - 2, 1);
                food(g, Sprites.HEART, hx + 14, y - 6, 1);
            }
            case 5 -> { // coffre
                species(g, cx - 40, y + 2, 2, "minecraft:mule", 0, 0, -1);
                HorsePixelArt.icon(g, cx + 6, y + 8, HorsePixelArt.ICON_CHEST, INK);
                species(g, cx + 24, y + 2, 2, "minecraft:llama", 0, 0, 2);
            }
            case 6 -> { // 2 parents + pommes dorées
                horse(g, cx - 70, y + 8, 2, 2, 0);
                food(g, Sprites.GOLDEN_APPLE, cx - 30, y + 4, 2);
                food(g, Sprites.HEART, cx - 9, y + 16, 2);
                food(g, Sprites.GOLDEN_CARROT, cx + 12, y + 4, 2);
                horse(g, cx + 36, y + 8, 2, 3, 1);
            }
            case 7 -> { // parent + parent -> poulain
                horse(g, x + 2, y + 8, 2, 2, 2);
                text(g, "+", x + 40, y + 16, INK);
                horse(g, x + 50, y + 8, 2, 4, 0);
                text(g, "=", x + 88, y + 16, INK);
                horse(g, x + 100, y + 14, 1, 2, 0);
                horse(g, x + 122, y + 14, 1, 4, 2);
                text(g, "?", x + 144, y + 16, INK_LIGHT);
            }
            case 9 -> { // couches de neige
                Sprites.snow(g, cx - 30, y + 6, 9);
                horse(g, cx, y + 8, 2, 5, 0);
            }
            case 10 -> { // deux enclos, chacun avec un panneau cloué sur un poteau
                int half = (pageW - 12) / 2;
                for (int k = 0; k < 2; k++) {
                    int px = x + 2 + k * (half + 8);
                    g.fill(px, y + 34, px + half, y + 36, 0xFF7DB54A);
                    horse(g, px + half / 2 - 4, y + 10, 2, k == 0 ? 2 : 4, k == 0 ? 2 : 1);
                    Sprites.fence(g, px, y + 20, half);
                    // panneau sur le premier poteau
                    g.fill(px - 3, y + 14, px + 9, y + 21, 0xFF6B4423);
                    g.fill(px - 2, y + 15, px + 8, y + 20, 0xFFB98A50);
                    g.fill(px, y + 17, px + 6, y + 18, 0xFF3B2412);
                }
            }
            case 11 -> { // le cheval parfait, qui brille
                horse(g, cx - 16, y + 4, 2, 0, 2);
                star(g, cx - 28, y + 6, 1);
                star(g, cx + 20, y + 6, 1);
                if (Settings.get().shinyAnimation) wisps(g, cx - 20, y + 22, 40, 20, 4242);
            }
            default -> { }
        }
    }

    // ---------- illustrations cliquables : animaux (coeurs + cri) et aliments (miettes + bruit) ----------

    private record Spot(int x, int y, int w, int h, String species, int food) { }

    private final java.util.List<Spot> spots = new java.util.ArrayList<>();
    private int curMx = -1, curMy = -1;

    /** Enregistre un animal cliquable ; renvoie un petit saut quand la souris est dessus. */
    private int hop(int x, int y, int w, int h, String species) {
        spots.add(new Spot(x, y, w, h, species, 0));
        return 0; // pas d'animation au survol : seulement au clic
    }

    private void horse(GuiGraphicsExtractor g, int x, int y, int sc, int color, int marking) {
        HorsePixelArt.draw(g, x, y + hop(x, y, 16 * sc, 12 * sc, HorseInfo.HORSE), sc, color, marking);
    }

    private void species(GuiGraphicsExtractor g, int x, int y, int sc, String species, int color, int marking, int variant) {
        HorsePixelArt.drawSpecies(g, x, y + hop(x, y, 16 * sc, 12 * sc, species), sc, species, color, marking, variant);
    }

    /** Aliment (ou coeur) cliquable : il grossit un peu au survol. */
    private void food(GuiGraphicsExtractor g, String[] sprite, int x, int y, int sc) {
        int w = 10 * sc;
        boolean heart = sprite == Sprites.HEART;
        int color = sprite == Sprites.SUGAR ? 0xF8F8F8 : sprite == Sprites.APPLE ? 0xC8322A
                : sprite == Sprites.GOLDEN_APPLE || sprite == Sprites.GOLDEN_CARROT ? 0xE8B52A : 0xD9B44A;
        spots.add(new Spot(x, y, w, w, heart ? HorseInfo.HORSE : null, heart ? 0 : color));
        Sprites.draw(g, sprite, x, y, sc);
    }

    @Override
    protected boolean wantsPageClicks() {
        return true;
    }

    @Override
    protected boolean onPageClick(double mx, double my) {
        for (int i = spots.size() - 1; i >= 0; i--) {
            Spot sp = spots.get(i);
            if (mx < sp.x() || mx >= sp.x() + sp.w() || my < sp.y() || my >= sp.y() + sp.h()) continue;
            if (sp.food() == -1) zap(sp.x() + sp.w() / 2, sp.y() + sp.h() / 2);
            else if (sp.species() != null) petAnimal(sp.species(), sp.x() + sp.w() / 2, sp.y());
            else munch(sp.food(), sp.x() + sp.w() / 2, sp.y() + sp.h() / 2);
            return true;
        }
        return false;
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        spots.clear();
        curMx = mx;
        curMy = my;
        page(g, "left", leftX, spread * 2 + 1, mx, my);
        page(g, "right", rightX, spread * 2 + 2, mx, my);
    }
}
