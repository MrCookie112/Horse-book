package com.horsebook;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Élevage : choix des 2 parents (avec la recherche, les plus proches en premier)
 * et simulation des chances du poulain, présentée en tableau.
 */
public class BreedingScreen extends BookScreen {

    private BreedingSim.Result result;
    private HorseRecord a, b;

    /** Mis à vrai quand on revient après avoir choisi un parent : la simulation s'anime. */
    public static boolean animateNext = false;
    /** Objectif choisi pour « Trouver le meilleur couple » (gardé tant que le jeu est ouvert). */
    private static BreedingSim.Goal goal = BreedingSim.Goal.STATS;
    /** Bébé voulu pour « Trouver le meilleur couple » (null = n'importe lequel). */
    private static String babySpecies = null;
    private static final String[] BABIES = {null, HorseInfo.HORSE, "minecraft:donkey", "minecraft:mule",
            "minecraft:llama", "minecraft:camel"};
    /** Petit message sur le bouton juste après une recherche (« Trouvé : 63 % », « Aucun couple »…). */
    private static String findMsg = null;
    private static long findMsgAt = 0;
    private long animStart = 0;
    private boolean neighPending = false;
    private static final long WRITE_MS = 700, HEARTS_MS = 1600;

    public BreedingScreen() {
        super(null);
    }

    @Override
    protected Section section() {
        return Section.BREEDING;
    }

    /** Les 2 parents, sous les 3 lignes « bébé / objectif / trouver ». */
    private int blockY(int i) {
        return top + 62 + i * 80;
    }

    @Override
    protected void initPage() {
        Notebook nb = Notebook.get();
        if (nb != null) {
            a = nb.find(nb.breedA);
            b = nb.find(nb.breedB);
            if (a != null && a.archived) a = null;
            if (b != null && b.archived) b = null;
        }
        // Sous chaque parent : [Choisir…] [Fiche] [Localiser]
        int locW = Math.max(this.font.width(L.t("btn.locate")), this.font.width(L.t("btn.stop"))) + 10;
        int sheetW = this.font.width(L.t("btn.sheet")) + 10;
        int chooseW = pageW - sheetW - locW - 4;
        for (int i = 0; i < 2; i++) {
            final boolean first = i == 0;
            final HorseRecord r = first ? a : b;
            int y = blockY(i) + 60;
            // « Choisir A » / « Choisir B » si ça rentre sans être coupé, sinon juste « Choisir… »
            String full = L.t(first ? "breed.choose_short_a" : "breed.choose_short_b");
            String label = this.font.width(full) <= chooseW - 6 ? full : L.t("breed.choose");
            button(leftX, y, chooseW, 15, label,
                    () -> this.minecraft.gui.setScreen(new RecordListScreen(first ? RecordListScreen.Mode.PICK_A : RecordListScreen.Mode.PICK_B, this)))
                    .setMessage(L.c(first ? "breed.choose_a" : "breed.choose_b"));
            button(leftX + chooseW + 2, y, sheetW, 15, L.t("btn.sheet"), () -> {
                if (r != null) this.minecraft.gui.setScreen(new HorseScreen(r, this, false)); // « Retour » ramène ici
            }).active = r != null;
            button(leftX + chooseW + sheetW + 4, y, locW, 15, () -> r != null && Locator.isTracking(r) ? L.t("btn.stop") : L.t("btn.locate"),
                    () -> { if (r != null) Locator.toggle(this.minecraft, r); })
                    .active = r != null && (r.hasPos || Tracker.LOADED.containsKey(r.id));
        }
        // Trouver le meilleur couple (en haut de la page de gauche) :
        // 1) le bébé voulu  2) l'objectif  3) le bouton
        int fy = top + 14;
        cycle(leftX, fy, pageW, 14, () -> L.t("breed.baby", babySpecies == null ? L.t("breed.baby.any")
                : HorseInfo.speciesName(babySpecies)), d -> {
            int i = java.util.Arrays.asList(BABIES).indexOf(babySpecies);
            babySpecies = BABIES[Math.floorMod(i + d, BABIES.length)];
        }).setMessage(L.c("breed.baby_tip"));
        cycle(leftX, fy + 15, pageW, 14, () -> L.t("breed.goal", L.t("breed.goal." + goal.name().toLowerCase())), d -> {
            BreedingSim.Goal[] all = BreedingSim.Goal.values();
            goal = all[Math.floorMod(goal.ordinal() + d, all.length)];
        }).setMessage(L.c("breed.goal_tip"));
        button(leftX, fy + 30, pageW, 14, () -> findMsg != null && System.currentTimeMillis() - findMsgAt < 3500
                ? findMsg : L.t("breed.find"), this::findBest).setMessage(L.c("breed.find_tip"));

        int bw2 = pageW - 56;
        button(rightX + (pageW - bw2) / 2, bottom - 30, bw2, 15, L.t("breed.rerun"), this::animate).active = a != null && b != null;
        if (result == null || animateNext) {
            if (animateNext) animate(); else simulate();
            animateNext = false;
        }
    }

    /** Cherche le meilleur couple du carnet pour l'objectif choisi, puis le met en parents A et B. */
    private void findBest() {
        Notebook nb = Notebook.get();
        if (nb == null) return;
        findMsgAt = System.currentTimeMillis();
        if (goal == BreedingSim.Goal.NEW_COAT && babySpecies != null && !HorseInfo.isHorse(babySpecies)) {
            findMsg = L.t("breed.find_coat_horse");            // seuls les chevaux ont des robes
            return;
        }
        if (goal == BreedingSim.Goal.NEW_COAT && nb.coatsOwned() >= HorseInfo.TOTAL) {
            findMsg = L.t("breed.find_complete");              // plus aucune robe à trouver
            return;
        }
        BreedingSim.Pair p = BreedingSim.findBest(nb, goal, babySpecies);
        if (p == null) {
            findMsg = L.t("breed.find_none");
            return;
        }
        nb.breedA = p.a().id;
        nb.breedB = p.b().id;
        Notebook.markDirty();
        findMsg = "✔ " + L.t("breed.find_found." + goal.name().toLowerCase(), HorseInfo.pctText(p.value()));
        animateNext = true;
        this.rebuildWidgets();
    }

    /** Simulation avec animation : la plume écrit, des coeurs s'envolent, le cheval hennit. */
    private void animate() {
        simulate();
        if (result == null) return;
        animStart = System.currentTimeMillis();
        neighPending = true;
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.0F, 0.8F));
    }

    @Override
    public void tick() {
        super.tick();
        if (neighPending && System.currentTimeMillis() - animStart > WRITE_MS) {
            neighPending = false;
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.HORSE_AMBIENT, 1.2F, 0.6F));
            // Bon mélange : le poulain a de bonnes chances de battre ses deux parents
            if (bestPair) {
                // le meilleur couple possible pour ce bébé : tampon « Meilleur couple ! » (même place que « Bon mélange »)
                startEffect(FX_BEST, null, rightX, top + 70, pageW, 70);
            } else if (result != null && result.score().chanceBetter() >= 25) {
                startEffect(FX_GOOD, null, rightX, top + 70, pageW, 70);
            }
        }
    }

    /** Effets par-dessus les résultats : la page s'écrit, puis les coeurs montent. */
    private void drawAnimation(GuiGraphicsExtractor g, int resultsTop) {
        long dt = System.currentTimeMillis() - animStart;
        if (animStart == 0 || dt > WRITE_MS + HEARTS_MS) return;
        int pageBottom = bottom - 34;
        if (dt < WRITE_MS) {
            // la partie pas encore « écrite » reste blanche ; une plume avance ligne par ligne
            int reveal = resultsTop + (int) ((pageBottom - resultsTop) * (dt / (double) WRITE_MS));
            g.fill(rightX - 1, reveal, rightX + pageW + 1, pageBottom, PAGE);
        }
        // coeurs qui s'envolent
        long ht = dt - WRITE_MS / 2;
        if (ht < 0) return;
        for (int k = 0; k < 8; k++) {
            long start = k * 120L;
            if (ht < start) continue;
            double p = (ht - start) / (double) (HEARTS_MS - 200);
            if (p >= 1) continue;
            int hx = rightX + 10 + (int) ((k * 53 % 9) / 9.0 * (pageW - 30)) + (int) (Math.sin(p * 6 + k) * 3);
            int hy = top + 120 - (int) (p * 90);
            int alpha = (int) ((1 - p) * 255);
            heart(g, hx, hy, alpha << 24 | (k % 3 == 0 ? 0xE0607A : 0xC2407A));
        }
    }

    private void simulate() {
        Notebook nb = Notebook.get();
        result = nb != null && a != null && b != null ? BreedingSim.run(a, b, nb) : null;
        // « Meilleur couple ! » si ces 2 parents donnent les meilleures stats possibles (même choisis à la main) :
        // le tampon tombe comme « Bon mélange », après l'écriture de la simulation
        bestPair = result != null && BreedingSim.isBestStatsPair(nb, a, b);
    }

    private boolean bestPair = false;

    private void parentCard(GuiGraphicsExtractor g, String label, HorseRecord r, int y) {
        text(g, label, leftX, y, INK_LIGHT);
        int cy = y + 11;
        // carte un peu plus basse : il reste un petit espace avant le bouton « Choisir… » (pas de chevauchement)
        g.fill(leftX, cy, leftX + pageW, cy + 46, r != null && r.favorite ? 0xFFEBD3D9 : PAGE_DARK);
        if (r == null) {
            centered(g, fit(L.t("breed.none"), pageW - 8), leftX + pageW / 2, cy + 19, INK_LIGHT);
            return;
        }
        HorsePixelArt.drawRecord(g, leftX + 3, cy + 11, 2, r);
        int x = leftX + 38, w = pageW - 42;
        text(g, fit(r.displayName(), w), x, cy + 3, INK);
        text(g, fit(r.kindName(), w), x, cy + 13, INK_LIGHT);
        text(g, fit(statsLine(r), w), x, cy + 23, INK_LIGHT);
        String sc = L.t("stat.score");
        text(g, sc, x, cy + 34, INK);
        scorePct(g, r, x + w, cy + 34, true);
        scoreBar(g, r, x + this.font.width(sc) + 4, cy + 36, Math.max(10, w - this.font.width(sc) - 40));
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        title(g, L.t("breed.parents"), leftX, top, pageW);
        parentCard(g, L.t("breed.parent_a"), a, blockY(0));
        parentCard(g, L.t("breed.parent_b"), b, blockY(1));


        title(g, L.t("breed.foal"), rightX, top, pageW);
        if (a == null || b == null) {
            paragraph(g, L.t("breed.need_two"), rightX, top + 20, pageW, INK_LIGHT, 10);
            return;
        }
        if (BreedingSim.childSpecies(a, b) == null) {
            paragraph(g, L.t("breed.impossible"), rightX, top + 20, pageW, RED, 10);
            return;
        }
        if (result == null) return;
        try {
            drawResults(g);
        } finally {
            drawAnimation(g, top + 14);
        }
    }

    private void drawResults(GuiGraphicsExtractor g) {
        int y = top + 16;
        String child = HorseInfo.speciesName(result.childSpecies());
        text(g, fit(L.t("breed.child", child), pageW), rightX, y, INK);
        y += 12;

        // Tableau : stat | moyenne | 90 % des poulains | chance de battre le meilleur parent
        int c1 = rightX, c2 = rightX + 50, c3 = rightX + 86, c4 = rightX + pageW;
        g.fill(rightX, y, rightX + pageW, y + 11, PAGE_DARK);
        text(g, L.t("breed.col_avg"), c2, y + 2, INK_LIGHT);
        text(g, L.t("breed.col_range"), c3, y + 2, INK_LIGHT);
        right(g, L.t("breed.col_better"), c4 - 1, y + 2, INK_LIGHT);
        // en-têtes courts : l'explication complète au survol
        tipRegion(c2, y + 1, this.font.width(L.t("breed.col_avg")), 10, L.t("breed.col_avg_tip"));
        tipRegion(c3, y + 1, this.font.width(L.t("breed.col_range")), 10, L.t("breed.col_range_tip"));
        int bw = this.font.width(L.t("breed.col_better"));
        tipRegion(c4 - 1 - bw, y + 1, bw, 10, L.t("breed.col_better_tip"));
        y += 14;
        if (HorseInfo.useSpeed()) y = row(g, L.t("stat.speed"), result.speed(), y, c1, c2, c3, c4, false);
        if (HorseInfo.hasJump(result.childSpecies()) && HorseInfo.useJump()) y = row(g, L.t("stat.jump"), result.jump(), y, c1, c2, c3, c4, false);
        if (HorseInfo.useHealth()) y = row(g, L.t("stat.hearts"), result.hearts(), y, c1, c2, c3, c4, true);
        g.fill(rightX, y - 1, rightX + pageW, y, DASH);
        y = row(g, L.t("stat.score"), result.score(), y + 2, c1, c2, c3, c4, true);
        y = paragraph(g, L.t("breed.legend"), rightX, y + 2, pageW, INK_LIGHT, 9);

        if (!result.coats()) return;
        y += 4;
        text(g, L.t("breed.coat"), rightX, y, INK);
        g.fill(rightX, y + 9, rightX + pageW, y + 10, DASH);
        y += 13;
        // (plus de lignes « Comme le parent A / B » : la liste en dessous donne déjà ces chances, avec (A) et (B))
        line(g, L.t("breed.missing"), HorseInfo.pctText(result.missing()), y, result.missing() >= 5 ? GREEN : INK_LIGHT);
        y += 12;

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < HorseInfo.TOTAL; i++) order.add(i);
        order.sort((p, q) -> Double.compare(result.coatProb()[q], result.coatProb()[p]));
        int maxY = bottom - 34;
        Notebook nb = Notebook.get();
        for (int k = 0; k < 4 && y + 12 <= maxY; k++) {
            int idx = order.get(k);
            HorsePixelArt.draw(g, rightX, y, 1, HorseInfo.colorOf(idx), HorseInfo.markingOf(idx));
            String p = HorseInfo.pctText(result.coatProb()[idx]);
            // la robe d'un parent est marquée (A) / (B) ; une robe qui te manque est écrite en vert
            String tag = idx == a.coat() && idx == b.coat() ? " (A, B)" : idx == a.coat() ? " (A)" : idx == b.coat() ? " (B)" : "";
            boolean missing = nb != null && nb.count(idx) == 0;
            text(g, fit(HorseInfo.name(idx) + tag, pageW - 24 - this.font.width(p)), rightX + 20, y + 2, missing ? GREEN : INK_LIGHT);
            right(g, p, rightX + pageW, y + 2, INK);
            y += 13;
        }
    }

    // ---------- clic sur un parent : il réagit ----------

    @Override
    protected boolean wantsPageClicks() {
        return true;
    }

    @Override
    protected boolean onPageClick(double mx, double my) {
        for (int i = 0; i < 2; i++) {
            HorseRecord r = i == 0 ? a : b;
            if (r == null) continue;
            int x = leftX + 3, y = blockY(i) + 11 + 11;
            if (mx >= x && mx < x + 32 && my >= y && my < y + 24) {
                petAnimal(r.species, x + 16, y);
                return true;
            }
        }
        return false;
    }

    private void line(GuiGraphicsExtractor g, String label, String value, int y, int color) {
        text(g, fit(label, pageW - this.font.width(value) - 6), rightX, y, color);
        right(g, value, rightX + pageW, y, color);
    }

    private int row(GuiGraphicsExtractor g, String name, BreedingSim.Stat s, int y, int c1, int c2, int c3, int c4, boolean one) {
        String mean = one ? HorseInfo.fmt1(s.mean()) : HorseInfo.fmt(s.mean());
        String range = one
                ? HorseInfo.fmt1(s.low()) + "-" + HorseInfo.fmt1(s.high())
                : HorseInfo.fmt(s.low()) + "-" + HorseInfo.fmt(s.high());
        text(g, fit(name, c2 - c1 - 3), c1, y, INK);
        text(g, mean, c2, y, INK);
        text(g, fit(range, c4 - c3 - 30), c3, y, INK_LIGHT);
        String better = HorseInfo.pctText(s.chanceBetter());
        right(g, better, c4, y, s.chanceBetter() >= 25 ? GREEN : INK_LIGHT);
        return y + 11;
    }
}
