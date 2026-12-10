package com.horsebook;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/**
 * Fiche d'une monture.
 * Page de gauche : dessin, stats en chiffres avec le minimum, le maximum et le pourcentage, position.
 * Page de droite : comparaison avec les 2 meilleurs, nom, notes, actions.
 */
public class HorseScreen extends BookScreen {

    private final HorseRecord horse;
    private final boolean isNew;
    private EditBox nameBox, notesBox, speedBox, jumpBox, heartsBox;
    private boolean confirmDelete = false;

    /** Monture montée mais pas encore notée : on voit sa fiche, et un bouton permet de la noter. Sinon null. */
    private final net.minecraft.world.entity.animal.equine.AbstractHorse preview;

    public HorseScreen(HorseRecord horse, Screen parent, boolean isNew) {
        this(horse, parent, isNew, null);
    }

    /** Fiche d'aperçu d'une monture pas encore dans le carnet (rien n'est enregistré tant qu'on ne clique pas). */
    public HorseScreen(HorseRecord horse, Screen parent, boolean isNew,
                       net.minecraft.world.entity.animal.equine.AbstractHorse preview) {
        super(parent);
        this.horse = horse;
        this.isNew = isNew;
        this.preview = preview;
    }

    @Override
    protected Section section() {
        return horse.archived ? Section.ARCHIVES : Section.LIST;
    }

    @Override
    protected boolean isSubPage() {
        return true;
    }

    private int fieldsTop() {
        return top + 76;
    }


    @Override
    protected boolean wantsPageClicks() {
        return true;
    }

    /** Clic sur le dessin : la monture réagit (coeurs + cri), ou un petit nuage si elle est morte. */
    @Override
    protected boolean onPageClick(double mx, double my) {
        int x = leftX, y = top + 17;
        if (mx < x || mx >= x + 32 || my < y || my >= y + 24) return false;
        if (horse.archived && "dead".equals(horse.archiveReason)) soul(x + 16, y);
        else petAnimal(horse.species, x + 16, y);
        return true;
    }

    /**
     * Badges dorés qui brillent, à l'enregistrement d'une nouvelle monture :
     * « Nouvelle robe ! » si c'est la première de sa robe, « Meilleur de sa robe ! » si elle a les meilleures stats.
     */
    /** Étoile blanche (pour qu'elle se voie sur le ruban doré ou argenté). */
    private void badgeStar(GuiGraphicsExtractor g, int x, int y, int c) {
        g.fill(x + 3, y, x + 4, y + 2, c);
        g.fill(x, y + 2, x + 7, y + 3, c);
        g.fill(x + 1, y + 3, x + 6, y + 4, c);
        g.fill(x + 2, y + 4, x + 5, y + 5, c);
        g.fill(x + 1, y + 5, x + 3, y + 7, c);
        g.fill(x + 4, y + 5, x + 6, y + 7, c);
    }

    private static final String SILVER_MARK = "\u0001"; // repère interne : badge argenté

    private void drawBadges(GuiGraphicsExtractor g, Notebook nb) {
        if (preview != null) return; // pas encore noté : pas de badge
        List<String> badges = new java.util.ArrayList<>();
        boolean horseLike = horse.isHorse();
        int same = horseLike ? nb.count(horse.coat()) : nb.ofSpecies(horse.species).size();
        int rank = nb.rank(horse);
        if (same <= 1) badges.add(L.t(horseLike ? "badge.new_coat" : "badge.new_species"));
        if (rank == 1) badges.add(L.t(horseLike ? "badge.best_coat" : "badge.best_species"));
        else if (rank == 2) badges.add(SILVER_MARK + L.t(horseLike ? "badge.second_coat" : "badge.second_species"));
        if (badges.isEmpty()) return;
        long t = System.currentTimeMillis();
        int y = bottom - 18;
        int x = leftX;
        for (String b0 : badges) {
            // un badge qui commence par « 2 » est le badge argent du 2e de sa robe
            boolean silver = b0.startsWith(SILVER_MARK);
            String b = silver ? b0.substring(SILVER_MARK.length()) : b0;
            int w = this.font.width(b) + 16;
            // ruban doré (ou argenté pour le 2e) avec un reflet qui passe
            g.fill(x, y, x + w, y + 14, silver ? 0xFF6E747A : GOLD_DARK);
            g.fill(x + 1, y + 1, x + w - 1, y + 13, silver ? SILVER : GOLD);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, silver ? 0xFFDDE2E6 : 0xFFF0D470);
            int glint = (int) ((t / 8) % (w + 40)) - 20;
            for (int k = -3; k <= 3; k++) {
                int gx = x + glint + k;
                if (gx > x && gx < x + w - 1) g.fill(gx, y + 1, gx + 1, y + 13, k == 0 ? 0x90FFFFFF : 0x40FFFFFF);
            }
            badgeStar(g, x + 4, y + 4, 0xFFFFFFFF);
            text(g, b, x + 13, y + 3, 0xFF3B2A1A);
            // petites étincelles autour
            if ((t / 250) % 4 == 0) {
                g.fill(x + w + 2, y - 1, x + w + 3, y + 2, 0xFFF0D470);
                g.fill(x + w + 1, y, x + w + 4, y + 1, 0xFFF0D470);
            }
            y -= 17; // le badge suivant se pose au-dessus
        }
    }

    @Override
    protected void initPage() {
        // info-bulle sur le pourcentage des chevaux comparés (à droite)
        Notebook nbTip = Notebook.get();
        if (nbTip != null) {
            List<HorseRecord> others = nbTip.bestOthers(horse);
            for (int i = 0; i < others.size(); i++) {
                HorseRecord o = others.get(i);
                boolean below = o.score() <= horse.score();
                PaperButton tip = clickArea(rightX + pageW - 46, top + 16 + i * 24 - 1, 46, 10, b -> { });
                tip.silent = true;
                tip.setMessage(L.c(below ? "sheet.compare_below" : "sheet.compare_above",
                        HorseInfo.pctText(o.score()), HorseInfo.pctText(horse.score())));
            }
        }
        int fx = rightX + 50, fw = pageW - 50;
        int y = fieldsTop();
        nameBox = field(fx, y, fw, horse.name, 40);
        notesBox = field(fx, y + 15, fw, horse.notes, 200);
        // Les stats ne se tapent à la main que pour une monture ajoutée à la main
        if (horse.isManual()) {
            speedBox = field(fx, y + 30, fw, HorseInfo.fmt(horse.speed), 10);
            jumpBox = field(fx, y + 45, fw, HorseInfo.fmt(horse.jump), 10);
            heartsBox = field(fx, y + 60, fw, HorseInfo.fmt1(horse.hearts), 10);
        }

        int half = (pageW - 4) / 2;
        int r1 = bottom - 50, r2 = bottom - 33, r3 = bottom - 16;
        if (preview != null) {
            // pas encore noté : seulement « Noter dans le carnet » (avec le nom et les notes tapés) et « Retour »
            button(rightX, r2, pageW, 14, L.t("btn.record_now"), () -> {
                Notebook nb = Notebook.get();
                if (nb == null) return;
                HorseRecord r = Tracker.register(this.minecraft, nb, preview);
                if (!nameBox.getValue().isBlank()) r.name = nameBox.getValue().trim();
                if (!notesBox.getValue().isBlank()) r.notes = notesBox.getValue().trim();
                Notebook.markDirty();
                Notebook.save();
                this.minecraft.gui.setScreen(new HorseScreen(r, parent, true));
            });
            button(rightX, r3, pageW, 14, L.t("btn.back"), this::onClose);  // 2 boutons pleine largeur, l'un sous l'autre
            return;
        }
        // Ligne 1 : Archiver (ou Restaurer) | Localiser — ligne 2 : Enregistrer — ligne 3 : Supprimer | Retour
        button(rightX, r2, pageW, 14, L.t("btn.save"), () -> {
            store();
            this.onClose();
        });
        button(rightX + half + 4, r1, half, 14, () -> Locator.isTracking(horse) ? L.t("btn.stop") : L.t("btn.locate"),
                () -> Locator.toggle(this.minecraft, horse)).active = !horse.archived && (horse.hasPos || Tracker.LOADED.containsKey(horse.id));
        if (!horse.archived && preview == null) favoriteHeart(leftX + pageW - 16, top + 14, horse, null);
        if (horse.archived) {
            button(rightX, r1, half, 14, L.t("btn.restore"), () -> {
                store();
                startEffect(FX_RESTORE, horse, leftX, top + 14, pageW, bottom - top - 30);
                horse.restore();
                Notebook.save();
                HorseScreen next = new HorseScreen(horse, parent, false);
                handOverEffect(next);
                this.minecraft.gui.setScreen(next);
            });
        } else {
            button(rightX, r1, half, 14, L.t("btn.archive"), () -> {
                store();
                this.minecraft.gui.setScreen(new ArchiveDialogScreen(horse, parent));
            }).setMessage(L.c("btn.archive_tip"));
        }
        dangerButton(rightX, r3, half, 14, () -> confirmDelete ? L.t("btn.confirm") : L.t("btn.delete"), () -> {
            if (!confirmDelete) {
                confirmDelete = true;
                return;
            }
            startEffect(FX_DELETE, horse, leftX, top + 14, pageW, bottom - top - 30);
            Notebook nb = Notebook.get();
            if (nb != null) {
                if (Locator.isTracking(horse)) Locator.stop();
                nb.remove(horse);
            }
            closeAfterEffect(this::onClose);
        }).setMessage(L.c("btn.delete_forever_tip"));
        button(rightX + half + 4, r3, half, 14, L.t("btn.back"), this::onClose);
    }

    private static double parse(String s, double fallback) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void store() {
        horse.name = nameBox.getValue().trim();
        horse.notes = notesBox.getValue().trim();
        if (horse.isManual()) {
            horse.speed = parse(speedBox.getValue(), horse.speed);
            horse.jump = parse(jumpBox.getValue(), horse.jump);
            horse.hearts = parse(heartsBox.getValue(), horse.hearts);
        }
        Notebook.markDirty();
        Notebook.save();
    }

    private String ago(long ms) {
        long min = (System.currentTimeMillis() - ms) / 60000;
        if (min < 1) return L.t("time.now");
        if (min < 60) return L.t("time.minutes", min);
        long h = min / 60;
        if (h < 48) return L.t("time.hours", h);
        return L.t("time.days", h / 24);
    }

    /** Une ligne de stat : nom, valeur, min/max, pourcentage et barre. Renvoie le y suivant. */
    private int statRow(GuiGraphicsExtractor g, String label, double value, double min, double max, String unit, boolean onePrecision, int y, int stat) {
        double pct = Math.max(0, Math.min(100, (value - min) / (max - min) * 100));
        String v = (onePrecision ? HorseInfo.fmt1(value) : HorseInfo.fmt(value)) + " " + unit;
        boolean fixed = HorseInfo.isFixed(horse.species, stat);
        text(g, label, leftX, y, INK);
        text(g, v, leftX + 50, y, INK);
        if (fixed) {
            fixedPct(g, leftX + pageW, y, true);       // fixe = toujours le maximum de l'espèce : 100 %
            fixedBar(g, leftX, y + 10, pageW);
        } else {
            pct(g, pct, leftX + pageW, y, true);
            bar(g, leftX, y + 10, pageW, pct);
        }
        if (fixed) {
            // stat fixe : cadenas bleu + « fixe » à la place de min · max (info-bulle : pareil pour toute l'espèce)
            int lx = leftX + 50 + this.font.width(v) + 4;
            lock(g, lx, y, FIXED);
            String tip = L.t("stat.fixed_tip", HorseInfo.speciesName(horse.species));
            tipRegion(lx - 1, y - 1, 7, 9, tip);
            small(g, fitSmall(L.t("stat.fixed"), pageW), leftX, y + 17, FIXED);
            tipRegion(leftX, y + 16, pageW, 7, tip);
        } else {
            String range = "min " + (onePrecision ? HorseInfo.fmt1(min) : HorseInfo.fmt(min)) + " · max " + (onePrecision ? HorseInfo.fmt1(max) : HorseInfo.fmt(max));
            small(g, fitSmall(range, pageW), leftX, y + 17, INK_LIGHT);
        }
        return y + 27;
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        Notebook nb = Notebook.get();

        // ----- Page de gauche -----
        title(g, horse.displayName(), leftX, top, pageW);
        int y = top + 15;
        HorsePixelArt.drawRecord(g, leftX, y + 2, 2, horse);
        int ix = leftX + 38, iw = pageW - 38;
        int ly = y;
        if (isNew) {
            text(g, fit(L.t("sheet.new"), iw - 20), ix, ly, GREEN);
            ly += 10;
        }

        text(g, fit(horse.kindName(), iw - 18), ix, ly, isNew ? INK_LIGHT : INK);
        ly += 10;
        int rank = nb == null ? 0 : nb.rank(horse);
        if (rank > 0) {
            star(g, ix, ly, rank);
            text(g, fit(L.t(horse.isHorse() ? "sheet.rank" + rank : "sheet.rank_species" + rank), iw - 10), ix + 10, ly, rank == 1 ? 0xFF8A6A0E : INK_LIGHT);
            ly += 10;
        }

        y = Math.max(y + 30, ly + 4);
        statEase = ease(openedAt, 1200); // les barres se remplissent à l'ouverture
        if (HorseInfo.useSpeed()) y = statRow(g, L.t("stat.speed"), horse.speed, HorseInfo.SPEED_MIN, HorseInfo.SPEED_MAX, "b/s", false, y, HorseInfo.STAT_SPEED);
        if (HorseInfo.hasJump(horse.species) && HorseInfo.useJump()) {
            y = statRow(g, L.t("stat.jump"), horse.jump, HorseInfo.JUMP_MIN, HorseInfo.JUMP_MAX, "bl", false, y, HorseInfo.STAT_JUMP);
        }
        if (HorseInfo.useHealth()) y = statRow(g, L.t("stat.hearts"), horse.hearts, HorseInfo.HEARTS_MIN, HorseInfo.HEARTS_MAX, "♥", true, y, HorseInfo.STAT_HEALTH);
        text(g, L.t("stat.score"), leftX, y, INK);
        if (HorseInfo.scoreFixed(horse.species)) {
            // toutes les stats comptées sont fixes : le score aussi (cadenas bleu + explication au survol)
            int lx = leftX + this.font.width(L.t("stat.score")) + 4;
            lock(g, lx, y, FIXED);
            tipRegion(lx - 1, y - 1, 7, 9, L.t("stat.score_fixed_tip"));
        }
        scorePct(g, horse, leftX + pageW, y, true);
        scoreBar(g, horse, leftX, y + 10, pageW);
        statEase = 1f;
        y += 18;

        if (HorseInfo.isLlama(horse.species) && horse.strength > 0) {
            text(g, fit(L.t("sheet.strength", horse.strength, horse.strength * 3), pageW), leftX, y, INK_LIGHT);
            y += 10;
        }
        if (horse.archived) {
            String reason = L.t("reason." + (horse.archiveReason.isEmpty() ? "other" : horse.archiveReason));
            String when = DateFormat.getDateInstance(DateFormat.SHORT).format(new Date(horse.archivedAt));
            text(g, fit(L.t("sheet.archived", reason) + " · " + when, pageW), leftX, y, RED);
            if (!horse.archiveNote.isBlank()) small(g, fitSmall(horse.archiveNote, pageW), leftX, y + 10, INK_LIGHT);
        } else if (horse.isManual()) {
            small(g, fitSmall(L.t("sheet.manual"), pageW), leftX, y, INK_LIGHT);
        } else if (horse.hasPos) {
            String dim = horse.dim.contains(":") ? horse.dim.substring(horse.dim.indexOf(':') + 1) : horse.dim;
            text(g, fit(L.t("sheet.pos", (int) Math.floor(horse.x), (int) Math.floor(horse.y), (int) Math.floor(horse.z)), pageW), leftX, y, INK);
            small(g, fitSmall((horse.leashed ? L.t("sheet.leashed") + " · " : "") + dim + " · " + ago(horse.lastSeen), pageW), leftX, y + 10, INK_LIGHT);
        }

        if (isNew && nb != null) drawBadges(g, nb);
        if (preview != null) {
            // discret, centré juste au-dessus du bouton « Noter dans le carnet »
            // taille normale (le petit texte était trop fin à lire), en brun clair pour rester discret
            centered(g, fit(L.t("sheet.not_recorded"), pageW), rightX + pageW / 2, bottom - 33 - 11, INK_LIGHT);
        }

        // ----- Page de droite -----
        title(g, L.t(horse.isHorse() ? "sheet.compare" : "sheet.compare_species"), rightX, top, pageW);
        List<HorseRecord> others = nb == null ? List.of() : nb.bestOthers(horse);
        int cy = top + 16;
        if (others.isEmpty()) paragraph(g, L.t("sheet.compare_none"), rightX, cy, pageW, INK_LIGHT, 10);
        for (int i = 0; i < others.size(); i++) {
            HorseRecord o = others.get(i);
            int oy = cy + i * 24;
            star(g, rightX, oy, i + 1);
            String osc = HorseInfo.pctText(o.score());
            text(g, fit(o.displayName(), pageW - 14 - this.font.width(osc) - 12), rightX + 10, oy, INK);
            // flèche : ▼ vert = moins bon que le cheval de la fiche, ▲ rouge = meilleur que lui
            boolean below = o.score() <= horse.score();
            if (HorseInfo.scoreFixed(o.species)) {
                right(g, osc, rightX + pageW - 3, oy, FIXED);   // score fixe : tous pareils, rien à comparer
            } else {
                int col = below ? GREEN : RED;
                right(g, osc, rightX + pageW - 8, oy, col);
                arrow(g, rightX + pageW - 3, oy + 2, !below, col);
            }
            small(g, fitSmall(statsLine(o), pageW - 10), rightX + 10, oy + 11, INK_LIGHT);
        }

        int fy = fieldsTop();
        text(g, L.t("sheet.edit"), rightX, fy - 12, INK);
        g.fill(rightX, fy - 3, rightX + pageW, fy - 2, DASH);
        text(g, L.t("field.name"), rightX, fy + 2, INK_LIGHT);
        text(g, L.t("field.notes"), rightX, fy + 17, INK_LIGHT);
        if (horse.isManual()) {
            text(g, L.t("field.speed"), rightX, fy + 32, INK_LIGHT);
            text(g, L.t("field.jump"), rightX, fy + 47, INK_LIGHT);
            text(g, L.t("field.hearts"), rightX, fy + 62, INK_LIGHT);
        }
    }
}
