package com.horsebook;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Mes chevaux, Archives, ou choix d'un parent.
 * Page de gauche : recherche, filtres repliables, liste qui défile à la molette.
 * Page de droite : le résumé de la fiche du cheval cliqué, avec ses actions.
 */
public class RecordListScreen extends BookScreen {

    public enum Mode { ACTIVE, ARCHIVE, PICK_A, PICK_B }

    public static final Query LIST_QUERY = new Query(Query.Sort.SCORE);
    public static final Query ARCHIVE_QUERY = new Query(Query.Sort.RECENT);
    public static final Query PICK_QUERY = new Query(Query.Sort.NEAREST);

    private static final int ROW_H = 21;
    private static final String[] REASONS = {"sold", "given", "dead", "lost", "released", "other"};

    // Gardés quand on revient sur la page
    private static boolean filtersOpen = false;
    private static final String[] SELECTED = new String[Mode.values().length];

    private final Mode mode;
    private final Query q;
    private List<HorseRecord> results = new ArrayList<>();
    private EditBox search;
    private int listTop, listBottom;
    private double scroll = 0, scrollTarget = 0;
    private boolean confirmDelete = false;

    public RecordListScreen(Mode mode, Screen parent) {
        super(parent);
        this.mode = mode;
        this.q = mode == Mode.ACTIVE ? LIST_QUERY : mode == Mode.ARCHIVE ? ARCHIVE_QUERY : PICK_QUERY;
    }

    @Override
    protected Section section() {
        return mode == Mode.ARCHIVE ? Section.ARCHIVES : mode == Mode.ACTIVE ? Section.LIST : Section.BREEDING;
    }

    private boolean picking() {
        return mode == Mode.PICK_A || mode == Mode.PICK_B;
    }

    private HorseRecord selected() {
        Notebook nb = Notebook.get();
        HorseRecord r = nb == null ? null : nb.find(SELECTED[mode.ordinal()]);
        return r != null && results.contains(r) ? r : null;
    }

    private static boolean scrollToSelected = false;
    private long selectedAt = System.currentTimeMillis();

    /** Ouvre « Mes chevaux » sur cette monture (filtres remis à zéro, liste déroulée jusqu'à elle). */
    public static void showInList(HorseRecord r) {
        LIST_QUERY.reset();
        SELECTED[Mode.ACTIVE.ordinal()] = r.id;
        scrollToSelected = true;
    }

    private void select(HorseRecord r) {
        SELECTED[mode.ordinal()] = r == null ? null : r.id;
        selectedAt = System.currentTimeMillis();
        confirmDelete = false;
        this.rebuildWidgets();
    }

    // ---------- construction ----------

    @Override
    protected void initPage() {
        // Recherche + boutons filtres / remise à zéro
        int y = top + 16;
        String old = search == null ? q.text : search.getValue();
        search = field(leftX + 12, y + 2, pageW - 12 - 40, old, 40);
        search.setResponder(s -> {
            q.text = s;
            refresh();
        });
        iconToggle(leftX + pageW - 36, y, 17, 14, HorsePixelArt.ICON_FILTER, () -> filtersOpen, () -> {
            filtersOpen = !filtersOpen;
            this.rebuildWidgets();
        }).setMessage(L.c(filtersOpen ? "filter.hide" : "filter.show"));
        var reset = iconButton(leftX + pageW - 17, y, 17, 14, HorsePixelArt.ICON_RESET, () -> {
            q.reset();
            if (search != null) search.setValue("");
            this.rebuildWidgets();
        });
        reset.setMessage(L.c("filter.reset_tip"));
        reset.active = q.isFiltered();
        y += 17;

        if (filtersOpen) {
            cycle(leftX, y, pageW - 20, 14, () -> L.t("sort.label", L.t("sort." + q.sort.name().toLowerCase())), dir -> {
                Query.Sort[] all = Query.Sort.values();
                q.sort = all[Math.floorMod(q.sort.ordinal() + dir, all.length)];
                refresh();
            }).setMessage(L.c("sort.tip"));
            toggle(leftX + pageW - 17, y, 17, 14, () -> "♥", () -> q.favOnly, () -> {
                q.favOnly = !q.favOnly;
                refresh();
            }).setMessage(L.c("filter.fav_tip"));
            y += 16;
            cycle(leftX, y, pageW, 14, () -> q.species < 0 ? L.t("filter.all_species") : HorseInfo.speciesName(Query.speciesFilterId(q.species)), dir -> {
                boolean before = q.coatFiltersUseful();
                boolean llamaBefore = q.llamaFilter();
                q.species = Math.floorMod(q.species + 1 + dir, Query.speciesFilterCount() + 1) - 1;
                if (!q.coatFiltersUseful()) {
                    q.color = -1;
                    q.marking = -1;
                }
                if (before != q.coatFiltersUseful() || llamaBefore != q.llamaFilter()) this.rebuildWidgets();
                else refresh();
            });
            y += 16;
            if (q.coatFiltersUseful()) {
                int half = (pageW - 4) / 2;
                cycle(leftX, y, half, 14, () -> q.color < 0 ? L.t("filter.all_colors") : HorseInfo.colorName(q.color), dir -> {
                    q.color = Math.floorMod(q.color + 1 + dir, HorseInfo.COLOR_COUNT + 1) - 1;
                    refresh();
                });
                var mk = cycle(leftX + half + 4, y, half, 14, () -> q.marking < 0 ? L.t("filter.all_markings") : HorseInfo.markingShort(q.marking), dir -> {
                    q.marking = Math.floorMod(q.marking + 1 + dir, HorseInfo.MARKING_COUNT + 1) - 1;
                    refresh();
                });
                // le nom des marques est abrégé (« Taches bl. ») : le nom complet au survol
                tip(mk, () -> q.marking < 0 ? "" : HorseInfo.markingLong(q.marking));
                y += 16;
            } else if (q.llamaFilter()) {
                // lamas : filtre par couleur (crème, blanc, brun, gris)
                cycle(leftX, y, pageW, 14, () -> q.color < 0 ? L.t("filter.all_colors") : HorseInfo.llamaColor(q.color), dir -> {
                    q.color = Math.floorMod(q.color + 1 + dir, HorseInfo.LLAMA_RGB.length + 1) - 1;
                    refresh();
                });
                y += 16;
            }
        }

        // Zone de la liste : un seul clic, on calcule la ligne d'après la position de la souris
        listTop = y + 3;
        listBottom = bottom - 14;
        clickArea(leftX, listTop, pageW, listBottom - listTop, b -> {
            int row = (int) ((b.lastMouseY - listTop + scroll) / ROW_H);
            if (row >= 0 && row < results.size()) select(results.get(row));
        });

        refresh();
        if (scrollToSelected) {
            scrollToSelected = false;
            int idx = results.indexOf(selected());
            if (idx >= 0) {
                scrollTarget = scroll = idx * ROW_H - (listBottom - listTop) / 2.0 + ROW_H / 2.0;
                clampScroll();
            }
        }
        if (selected() == null && !results.isEmpty() && SELECTED[mode.ordinal()] == null) {
            SELECTED[mode.ordinal()] = results.get(0).id;
        }
        buildSummaryButtons();
    }

    /** Boutons du résumé (page de droite), selon le mode. */
    private void buildSummaryButtons() {
        HorseRecord r = selected();
        // les boutons font (pageW - 24) de large en tout : on les centre dans la page
        int bx = rightX + 12;
        if (picking()) button(bx, bottom - 14, 70, 13, L.t("btn.back"), this::onClose);
        if (r == null) return;
        int w = (pageW - 28) / 2;
        int y1 = bottom - 32, y2 = bottom - 16;
        if (mode != Mode.ARCHIVE) favoriteHeart(rightX + pageW - 16, top + 14, r, this::refresh);
        switch (mode) {
            case ACTIVE -> {
                button(bx, y1, w, 14, L.t("btn.full_sheet"), () -> openSheet(r));
                button(bx + w + 4, y1, w, 14, () -> Locator.isTracking(r) ? L.t("btn.stop") : L.t("btn.locate"),
                        () -> Locator.toggle(this.minecraft, r)).active = r.hasPos || Tracker.LOADED.containsKey(r.id);
                button(bx + w + 4, y2, w, 14, L.t("btn.archive"),
                        () -> this.minecraft.gui.setScreen(new ArchiveDialogScreen(r, this))).setMessage(L.c("btn.archive_tip"));
                dangerButton(bx, y2, w, 14, () -> confirmDelete ? L.t("btn.confirm") : L.t("btn.delete"), () -> {
                    if (!confirmDelete) {
                        confirmDelete = true;
                        return;
                    }
                    startEffect(FX_DELETE, r, rightX, top + 14, pageW, bottom - top - 50);
                    if (Locator.isTracking(r)) Locator.stop();
                    Notebook nb = Notebook.get();
                    if (nb != null) nb.remove(r);
                    select(null);
                }).setMessage(L.c("btn.delete_forever_tip"));
            }
            case ARCHIVE -> {
                button(bx, y1, w, 14, L.t("btn.full_sheet"), () -> openSheet(r));
                button(bx + w + 4, y1, w, 14, L.t("btn.restore"), () -> {
                    startEffect(FX_RESTORE, r, rightX, top + 14, pageW, bottom - top - 50);
                    r.restore();
                    Notebook.markDirty();
                    Notebook.save();
                    select(null);
                });
                dangerButton(bx, y2, w, 14, () -> confirmDelete ? L.t("btn.confirm") : L.t("btn.delete"), () -> {
                    if (!confirmDelete) {
                        confirmDelete = true;
                        return;
                    }
                    startEffect(FX_DELETE, r, rightX, top + 14, pageW, bottom - top - 50);
                    Notebook nb = Notebook.get();
                    if (nb != null) nb.remove(r);
                    select(null);
                }).setMessage(L.c("btn.delete_forever_tip"));
            }
            case PICK_A, PICK_B -> {
                button(bx, y1, pageW - 24, 14, L.t("btn.choose_parent"), () -> choose(r));
                button(bx + 74, y2, pageW - 98, 13, L.t("btn.full_sheet"), () -> openSheet(r));
            }
        }
    }

    // ---------- actions ----------

    private void choose(HorseRecord r) {
        Notebook nb = Notebook.get();
        if (r == null || nb == null) return;
        if (mode == Mode.PICK_A) nb.breedA = r.id; else nb.breedB = r.id;
        // l'autre parent ne peut pas faire de petit avec celui-ci (ou c'est le même) : on le retire
        HorseRecord other = nb.find(mode == Mode.PICK_A ? nb.breedB : nb.breedA);
        if (other != null && (other == r || BreedingSim.childSpecies(r, other) == null)) {
            if (mode == Mode.PICK_A) nb.breedB = ""; else nb.breedA = "";
        }
        Notebook.markDirty();
        BreedingScreen.animateNext = true;
        this.minecraft.gui.setScreen(new BreedingScreen());
    }

    private void openSheet(HorseRecord r) {
        if (r != null) this.minecraft.gui.setScreen(new HorseScreen(r, this, false));
    }

    private void refresh() {
        Notebook nb = Notebook.get();
        List<HorseRecord> source = nb == null ? List.of() : mode == Mode.ARCHIVE ? nb.archivedList() : nb.active();
        if (picking()) {
            // choix d'un parent : seulement les montures qui peuvent avoir des petits
            // (pas de mule, de cheval squelette ou zombie, ni de chameau momifié)
            List<HorseRecord> ok = new java.util.ArrayList<>();
            for (HorseRecord r : source) if (BreedingSim.canBreed(r)) ok.add(r);
            source = ok;
        }
        results = q.apply(source, this.minecraft);
        clampScroll();
    }

    private double maxScroll() {
        return Math.max(0, results.size() * ROW_H - (listBottom - listTop));
    }

    private void clampScroll() {
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget));
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
    }

    @Override
    protected boolean onScroll(double mouseX, double mouseY, double amount) {
        if (mouseX < leftX || mouseX > leftX + pageW || mouseY < listTop || mouseY > listBottom) return false;
        scrollTarget -= amount * ROW_H * 1.5;
        clampScroll();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (q.sort == Query.Sort.NEAREST && this.minecraft.level != null && this.minecraft.level.getGameTime() % 20 == 0) refresh();
    }

    // ---------- dessin ----------

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        Notebook nb = Notebook.get();
        String titleKey = switch (mode) {
            case ACTIVE -> "list.title";
            case ARCHIVE -> "archive.title";
            case PICK_A -> "pick.title_a";
            case PICK_B -> "pick.title_b";
        };
        title(g, L.t(titleKey, results.size()), leftX, top, pageW);
        HorsePixelArt.icon(g, leftX, top + 18, HorsePixelArt.ICON_SEARCH, INK_LIGHT);
        if (search != null && search.getValue().isEmpty() && !search.isFocused()) {
            text(g, fit(L.t("search.hint"), pageW - 54), leftX + 13, top + 18, 0xFF9A8466);
        }

        drawList(g, mx, my, nb);
        drawSummary(g, nb);
    }

    private void drawList(GuiGraphicsExtractor g, int mx, int my, Notebook nb) {
        if (nb == null) return;
        if (results.isEmpty()) {
            paragraph(g, L.t(mode == Mode.ARCHIVE ? "archive.empty" : "list.empty"), leftX, listTop + 4, pageW, INK_LIGHT, 10);
            return;
        }
        // défilement doux
        scroll += (scrollTarget - scroll) * 0.35;
        if (Math.abs(scrollTarget - scroll) < 0.5) scroll = scrollTarget;

        HorseRecord sel = selected();
        int textX = leftX + 30, textW = pageW - 30 - 34;
        g.enableScissor(leftX, listTop, leftX + pageW, listBottom);
        int first = (int) (scroll / ROW_H);
        // 2 passages : d'abord TOUS les fonds de ligne (rose des favoris, sélection, survol…),
        // puis par-dessus les étoiles, coeurs, dessins et textes. Ainsi un fond ne recouvre jamais rien.
        for (int pass = 0; pass < 2; pass++) {
        for (int i = first; i < results.size(); i++) {
            int y = listTop + i * ROW_H - (int) scroll;
            if (y > listBottom) break;
            HorseRecord r = results.get(i);
            // les lignes montent doucement du bas, l'une après l'autre
            float in = ease(openedAt + (i - first) * 70L, 420);
            g.pose().pushMatrix();
            g.pose().translate(0, (1 - in) * 10);
            if (pass == 0) {
                boolean hover = mx >= leftX && mx < leftX + pageW - 4 && my >= Math.max(y, listTop) && my < Math.min(y + ROW_H - 1, listBottom);
                int bg = r == sel ? 0xFFE1CFA0 : hover ? BTN_HOVER : r.favorite ? 0xFFEFD9D5
                        : mode == Mode.ARCHIVE ? (i % 2 == 0 ? 0x30C8A050 : 0x1CC8A050) : (i % 2 == 0 ? 0x14000000 : 0);
                if (bg != 0) g.fill(leftX, y, leftX + pageW - 4, y + ROW_H - 1, bg);
                if (r == sel) g.fill(leftX, y, leftX + 2, y + ROW_H - 1, COVER);
                else if (r.favorite) g.fill(leftX, y, leftX + 2, y + ROW_H - 1, FAV);
                g.pose().popMatrix();
                continue;
            }

            int rank = nb.rank(r);
            if (rank > 0) star(g, leftX + 4, y + 3, rank);
            if (r.favorite) heart(g, leftX + 4, y + 12, FAV);
            HorsePixelArt.drawRecord(g, leftX + 12, y + 4, 1, r);
            text(g, fit(r.displayName(), textW), textX, y + 2, Locator.isTracking(r) ? GREEN : INK);
            if (mode == Mode.ARCHIVE) {
                String sub = L.t("reason." + (r.archiveReason.isEmpty() ? "other" : r.archiveReason))
                        + (r.archiveNote.isBlank() ? "" : " · " + r.archiveNote);
                text(g, fit(sub, pageW - 34), textX, y + 11, INK_LIGHT);
            } else {
                text(g, fit(HorseInfo.distText(Query.distance(r, this.minecraft)), 40), textX, y + 11, INK_LIGHT);
            }
            scorePct(g, r, leftX + pageW - 6, y + 6, true);
            g.pose().popMatrix();
        }
        }
        g.disableScissor();

        // Indicateur de défilement discret (un ruban, pas un bouton)
        double max = maxScroll();
        if (max > 0) {
            int trackX = leftX + pageW - 2, h = listBottom - listTop;
            for (int yy = listTop; yy < listBottom; yy += 3) g.fill(trackX, yy, trackX + 1, yy + 1, DASH);
            int thumbH = Math.max(12, (int) (h * (h / (double) (results.size() * ROW_H))));
            int thumbY = listTop + (int) ((h - thumbH) * (scroll / max));
            g.fill(trackX - 1, thumbY, trackX + 2, thumbY + thumbH, COVER);
            if (scroll > 1) arrow(g, leftX + pageW / 2, listTop - 4, true, INK_LIGHT);
            if (scroll < max - 1) arrow(g, leftX + pageW / 2, listBottom + 1, false, INK_LIGHT);
        }
    }

    private void drawSummary(GuiGraphicsExtractor g, Notebook nb) {
        HorseRecord r = selected();
        if (nb == null) return;
        if (r == null) {
            title(g, L.t("summary.title"), rightX, top, pageW);
            paragraph(g, L.t("summary.hint"), rightX, top + 22, pageW, INK_LIGHT, 10);
            return;
        }
        if (mode == Mode.ARCHIVE) agedPaper(g);
        title(g, r.displayName(), rightX, top, pageW);
        int y = top + 15;
        HorsePixelArt.drawRecord(g, rightX, y, 2, r);
        statEase = ease(selectedAt, 1100);
        int ix = rightX + 38, iw = pageW - 38;
        text(g, fit(r.kindName(), iw), ix, y, INK);
        int rank = nb.rank(r);
        if (rank > 0) {
            star(g, ix, y + 11, rank);
            text(g, fit(L.t(r.isHorse() ? "sheet.rank" + rank : "sheet.rank_species" + rank), iw - 10), ix + 10, y + 11, INK_LIGHT);
        }


        y += 30;
        if (HorseInfo.useSpeed()) y = miniStat(g, L.t("stat.speed"), r.speed, HorseInfo.SPEED_MIN, HorseInfo.SPEED_MAX, " b/s", false, y, HorseInfo.isFixed(r.species, HorseInfo.STAT_SPEED));
        if (HorseInfo.hasJump(r.species) && HorseInfo.useJump()) y = miniStat(g, L.t("stat.jump"), r.jump, HorseInfo.JUMP_MIN, HorseInfo.JUMP_MAX, " bl", false, y, HorseInfo.isFixed(r.species, HorseInfo.STAT_JUMP));
        if (HorseInfo.useHealth()) y = miniStat(g, L.t("stat.hearts"), r.hearts, HorseInfo.HEARTS_MIN, HorseInfo.HEARTS_MAX, " ♥", true, y, HorseInfo.isFixed(r.species, HorseInfo.STAT_HEALTH));
        text(g, L.t("stat.score"), rightX, y, INK);
        scorePct(g, r, rightX + pageW, y, true);
        scoreBar(g, r, rightX, y + 9, pageW);
        statEase = 1f;
        y += 17;

        if (mode == Mode.ARCHIVE) {
            text(g, fit(L.t("sheet.archived", L.t("reason." + (r.archiveReason.isEmpty() ? "other" : r.archiveReason))), pageW), rightX, y, RED);
            if (!r.archiveNote.isBlank()) text(g, fit(r.archiveNote, pageW), rightX, y + 10, INK_LIGHT);
        } else if (r.hasPos) {
            text(g, fit(L.t("sheet.pos", (int) Math.floor(r.x), (int) Math.floor(r.y), (int) Math.floor(r.z)), pageW), rightX, y, INK_LIGHT);
            if (!r.notes.isBlank()) text(g, fit("« " + r.notes + " »", pageW), rightX, y + 10, INK_LIGHT);
        } else if (!r.notes.isBlank()) {
            text(g, fit("« " + r.notes + " »", pageW), rightX, y, INK_LIGHT);
        }
    }

    /** Fiche d'archive : papier un peu jauni, avec quelques taches. */
    private void agedPaper(GuiGraphicsExtractor g) {
        g.fill(rightX - 4, top - 3, rightX + pageW + 4, bottom + 3, 0x26B08A3A);
        for (int k = 0; k < 14; k++) {
            int px = rightX + (k * 7919) % pageW, py = top + (k * 104729 / 7) % (bottom - top);
            int sz = 1 + k % 3;
            g.fill(px, py, px + sz, py + sz, 0x18704A10);
        }
    }

    // ---------- clic sur le dessin de la monture (à droite) ----------

    @Override
    protected boolean wantsPageClicks() {
        return true;
    }

    @Override
    protected boolean onPageClick(double mx, double my) {
        HorseRecord r = selected();
        if (r == null) return false;
        int x = rightX, y = top + 15;
        if (mx < x || mx >= x + 32 || my < y || my >= y + 24) return false;
        if (r.archived && "dead".equals(r.archiveReason)) soul(x + 16, y);
        else petAnimal(r.species, x + 16, y);
        return true;
    }

    /** Stat compacte : nom, valeur, pourcentage (shiny ≥ 96 %) et barre. */
    private int miniStat(GuiGraphicsExtractor g, String label, double v, double min, double max, String unit, boolean one, int y, boolean fixed) {
        double p = Math.max(0, Math.min(100, (v - min) / (max - min) * 100));
        text(g, label, rightX, y, INK);
        String value = (one ? HorseInfo.fmt1(v) : HorseInfo.fmt(v)) + unit;
        text(g, value, rightX + 48, y, INK);
        if (fixed) {
            int lx = rightX + 48 + this.font.width(value) + 3;
            lock(g, lx, y, FIXED);                                     // stat fixe pour cette espèce
            tipRegion(lx - 1, y - 1, 7, 9, L.t("stat.fixed"));
        }
        if (fixed) {
            fixedPct(g, rightX + pageW, y, true);          // fixe : toujours 100 %
            fixedBar(g, rightX, y + 9, pageW);
        } else {
            pct(g, p, rightX + pageW, y, true);
            bar(g, rightX, y + 9, pageW, p);
        }
        return y + 17;
    }

    /** Liste des raisons d'archivage (pour la fiche). */
    public static String[] reasons() {
        return REASONS;
    }
}
