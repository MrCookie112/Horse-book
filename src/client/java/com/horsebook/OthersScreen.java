package com.horsebook;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Autres montures, comme « Ma collection ».
 * Page de gauche : le tableau des 10 cases
 *   ligne 1 : les 4 lamas (crème, blanc, brun, gris)
 *   ligne 2 : âne + mule
 *   ligne 3 : cheval squelette + cheval zombie
 *   ligne 4 : chameau + chameau momifié
 * Page de droite : la case choisie, en grand, avec tes 2 meilleurs.
 */
public class OthersScreen extends BookScreen {

    /** Case choisie (gardée quand on revient d'une fiche). */
    private static int selected = -1;
    private long selectedAt = 0;

    private int cellW, cellH, gridX, gridY;

    public OthersScreen() {
        super(null);
    }

    @Override
    protected Section section() {
        return Section.OTHERS;
    }

    // ----- position des cases -----
    private static int row(int slot) {
        return slot < 4 ? 0 : 1 + (slot - 4) / 2;
    }

    private int slotX(int slot) {
        return slot < 4 ? gridX + slot * cellW : gridX + ((slot - 4) % 2) * cellW * 2;
    }

    private int slotW(int slot) {
        return (slot < 4 ? cellW : cellW * 2) - 1;
    }

    private int slotY(int slot) {
        return gridY + row(slot) * cellH;
    }

    // ----- collection -----
    private static int count(Notebook nb, int slot) {
        return nb == null ? 0 : nb.ofSlot(slot).size();
    }

    /** 2 animaux de cette case dont la moyenne (sur les stats qui ne sont pas fixes) atteint le seuil « brillant ». */
    private static boolean shinyPair(Notebook nb, int slot) {
        List<HorseRecord> list = new java.util.ArrayList<>(nb.ofSlot(slot));
        if (list.size() < 2) return false;
        list.sort(java.util.Comparator.comparingDouble(HorseInfo::variableScore).reversed());
        return isShiny((HorseInfo.variableScore(list.get(0)) + HorseInfo.variableScore(list.get(1))) / 2.0);
    }

    private static int owned(Notebook nb) {
        int n = 0;
        for (int i = 0; i < HorseInfo.SLOTS; i++) if (count(nb, i) > 0) n++;
        return n;
    }

    private static boolean isNew(Notebook nb, int slot) {
        return count(nb, slot) > 0 && nb.seenOthers != null && !nb.seenOthers.contains(slot);
    }

    @Override
    protected void initPage() {
        Notebook nb = Notebook.get();
        if (selected < 0) {
            selected = 0;
            if (nb != null) for (int i = 0; i < HorseInfo.SLOTS; i++) if (count(nb, i) > 0) { selected = i; break; }
        }

        cellW = Math.max(18, pageW / 4);
        gridX = leftX + (pageW - cellW * 4) / 2;
        cellH = Math.max(22, Math.min(40, (bottom - 4 - (top + 18)) / 4));
        int block = cellH * 4;
        int areaTop = top + 16, areaBottom = bottom - 2;
        gridY = areaTop + Math.max(0, (areaBottom - areaTop - block) / 2);

        if (nb != null) {
            if (nb.seenOthers == null) {
                // ancien carnet : tout ce qu'on a déjà compte comme « vu »
                nb.seenOthers = new java.util.ArrayList<>();
                for (int i = 0; i < HorseInfo.SLOTS; i++) if (count(nb, i) > 0) nb.seenOthers.add(i);
                Notebook.markDirty();
            }
            // Les 3 fêtes des autres montures (chacune une seule fois) :
            //  4. 1 de chaque case  5. 2 de chaque case  6. toutes les cases brillantes (dragon + « Hi-Han Électro »)
            boolean all = owned(nb) >= HorseInfo.SLOTS;
            boolean doubles = all, shinyAll = all;
            for (int i = 0; i < HorseInfo.SLOTS && all; i++) {
                if (count(nb, i) < 2) doubles = false;
                if (!shinyPair(nb, i)) shinyAll = false;
            }
            int level = 0;
            if (all && !nb.othersCelebrated) level = 4;
            if (doubles && !nb.othersDoubleCelebrated) level = 5;
            if (shinyAll && !nb.othersShinyCelebrated) level = 6;
            if (level > 0) {
                if (all) nb.othersCelebrated = true;
                if (doubles) nb.othersDoubleCelebrated = true;
                if (shinyAll) nb.othersShinyCelebrated = true;
                Notebook.markDirty();
                Party.begin(level, Section.OTHERS);
            }
        }

        for (int i = 0; i < HorseInfo.SLOTS; i++) {
            final int slot = i;
            final int cx0 = slotX(i) + slotW(i) / 2, cy0 = slotY(i) + 2;
            var b = hiddenButton(slotX(i), slotY(i), slotW(i), cellH - 1, () -> {
                selected = slot;
                selectedAt = System.currentTimeMillis();
                Notebook n = Notebook.get();
                if (count(n, slot) > 0) {
                    petAnimal(HorseInfo.SLOT_SPECIES[slot], cx0, cy0);      // il crie, avec des coeurs
                    if (n.seenOthers != null && !n.seenOthers.contains(slot)) {
                        n.seenOthers.add(slot);                            // le badge « Nouveau ! » disparaît
                        Notebook.markDirty();
                    }
                } else {
                    question(cx0, cy0 + 6);                               // pas encore trouvé : un « ? »
                }
                this.rebuildWidgets();
            });
            if (nb != null) {
                b.setMessage(Component.literal(HorseInfo.slotName(i) + "\n" + L.t("collection.copies", count(nb, i))
                        + (isNew(nb, i) ? "\n" + L.t("collection.new") : "")
                        + (shinyPair(nb, i) ? "\n" + L.t("collection.shiny_pair", Math.min(100, Settings.get().shinyThreshold)) : "")));
            }
        }

        // Clic sur le titre : rejouer la plus grande fête déjà gagnée
        if (nb != null) {
            PaperButton replay = clickArea(leftX + 20, top - 2, pageW - 40, 13, b -> {
                int lv = nb.othersShinyCelebrated ? 6 : nb.othersDoubleCelebrated ? 5 : nb.othersCelebrated ? 4 : 0;
                if (lv > 0) Party.begin(lv, Section.OTHERS);
            });
            replay.silent = true;
            if (nb.othersCelebrated) replay.setMessage(L.c("collection.replay"));
        }

        // Page de droite : actions sur la case choisie
        if (nb == null) return;
        final int sel = selected;
        List<HorseRecord> best = nb.ofSlot(sel);
        int half = (pageW - 4 - 20 - 4) / 2;
        for (int i = 0; i < Math.min(2, best.size()); i++) {
            HorseRecord r = best.get(i);
            int y = cardY(i) + 34;
            favoriteHeart(rightX + 3, y - 1, r, null);
            int bx0 = rightX + 3 + 20;
            button(bx0, y, half, 13, L.t("btn.sheet"), () -> this.minecraft.gui.setScreen(new HorseScreen(r, this, false)));
            button(bx0 + half + 2, y, half, 13, () -> Locator.isTracking(r) ? L.t("btn.stop") : L.t("btn.locate"),
                    () -> Locator.toggle(this.minecraft, r)).active = r.hasPos || Tracker.LOADED.containsKey(r.id);
        }
        int ly = bottom - 10;
        link(rightX, ly, this.font.width(L.t("btn.add_manual")) + 2, 10, () -> L.t("btn.add_manual"), () -> {
            HorseRecord r = new HorseRecord();
            r.id = Tracker.newManualId();
            r.addedAt = System.currentTimeMillis();
            r.species = HorseInfo.SLOT_SPECIES[sel];
            r.variant = HorseInfo.slotVariant(sel);
            r.speed = (HorseInfo.SPEED_MIN + HorseInfo.SPEED_MAX) / 2;
            r.jump = (HorseInfo.JUMP_MIN + HorseInfo.JUMP_MAX) / 2;
            r.hearts = (HorseInfo.HEARTS_MIN + HorseInfo.HEARTS_MAX) / 2;
            nb.horses.add(r);
            if (nb.seenOthers != null && nb.rank(r) > 0) nb.seenOthers.remove(Integer.valueOf(sel));
            Notebook.save();
            this.minecraft.gui.setScreen(new HorseScreen(r, this, true));
        }).setMessage(L.c("btn.add_manual_tip"));
        if (best.size() > 2) {
            String all = L.t("coat.see_all", best.size() - 2);
            int w = Math.min(pageW - 30 - this.font.width(L.t("btn.add_manual")) - 10, this.font.width(all) + 2);
            link(rightX + pageW - 26 - w, ly, w, 10, () -> all, () -> {
                RecordListScreen.LIST_QUERY.reset();
                RecordListScreen.LIST_QUERY.species = speciesFilter(sel);
                RecordListScreen.LIST_QUERY.color = HorseInfo.slotVariant(sel); // lamas : la couleur ; sinon -1
                goTo(Section.LIST, 1);
            });
        }
    }

    /** Numéro du filtre « espèce » de la liste pour cette case. */
    private static int speciesFilter(int slot) {
        String sp = HorseInfo.SLOT_SPECIES[slot];
        for (int i = 0; i < HorseInfo.OTHER_SPECIES.length; i++) if (HorseInfo.OTHER_SPECIES[i].equals(sp)) return i + 1;
        return -1;
    }

    private int cardY(int i) {
        return top + 74 + i * 56;
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        Notebook nb = Notebook.get();
        if (nb == null) {
            paragraph(g, L.t("msg.not_in_world"), leftX, top + 30, pageW, INK, 10);
            return;
        }

        // On compte une seule fois par image (au lieu de relire tout le carnet pour chaque case)
        int[] counts = new int[HorseInfo.SLOTS];
        boolean[] shiny = new boolean[HorseInfo.SLOTS];
        int ownedNow = 0;
        for (int i = 0; i < HorseInfo.SLOTS; i++) {
            counts[i] = count(nb, i);
            shiny[i] = counts[i] >= 2 && shinyPair(nb, i);
            if (counts[i] > 0) ownedNow++;
        }

        // ----- Page de gauche : le tableau -----
        int shownOwned = Math.round(ownedNow * ease(openedAt, 1200)); // le compteur monte à l'ouverture
        String tt = L.t("others.collection_title", shownOwned, HorseInfo.SLOTS);
        if (ownedNow >= HorseInfo.SLOTS) {
            tt = fit(tt, pageW);
            centered(g, tt, leftX + pageW / 2 + 1, top + 1, GOLD_DARK);
            centered(g, tt, leftX + pageW / 2, top, GOLD);
            g.fill(leftX + (pageW - this.font.width(tt) - 16) / 2, top + 10, leftX + (pageW + this.font.width(tt) + 16) / 2, top + 11, GOLD);
        } else {
            title(g, tt, leftX, top, pageW);
        }
        long now = System.currentTimeMillis();
        double sweep = (Math.max(0, now - openedAt) % 4000) / 1300.0 - 0.15; // étincelle en diagonale
        for (int i = 0; i < HorseInfo.SLOTS; i++) {
            int x = slotX(i), y = slotY(i), w = slotW(i), h = cellH - 1;
            int col = i < 4 ? i : ((i - 4) % 2) * 2, rw = row(i);
            // à l'ouverture, les cases se retournent comme des cartes, en vague
            float flip = Math.max(0f, Math.min(1f, (now - openedAt - (col + rw) * 70L) / 360f));
            if (flip < 1f) {
                float sx = (float) Math.abs(Math.cos(flip * Math.PI));
                g.pose().pushMatrix();
                g.pose().translate(x + w / 2f, 0);
                g.pose().scale(Math.max(0.05f, sx), 1f);
                g.pose().translate(-(x + w / 2f), 0);
                if (flip < 0.5f) {
                    cardBack(g, x, y, w, h);
                    g.pose().popMatrix();
                    continue;
                }
            }
            boolean hover = mx >= x && my >= y && mx < x + w && my < y + h;
            int count = counts[i];
            int border = i == selected ? COVER_DARK : count > 0 ? BTN_BORDER : DASH;
            g.fill(x, y, x + w, y + h, border);
            boolean shinyCell = shiny[i];
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, shinyCell ? (hover ? 0xFFF8EBB8 : 0xFFF3DE96) : hover ? BTN_HOVER : count > 0 ? PAGE : PAGE_DARK);
            if (i == selected) g.fill(x + 1, y + 1, x + w - 1, y + 2, COVER);
            int scale = w >= 36 && h >= 27 ? 2 : 1; // en grand seulement s'il reste une petite marge
            int aw = HorsePixelArt.W * scale, ah = HorsePixelArt.H * scale;
            int hop = 0;
            if (i == selected && now - selectedAt < 650) hop = -(int) Math.round(Math.sin((now - selectedAt) / 650.0 * Math.PI) * 4);
            String sp = HorseInfo.SLOT_SPECIES[i];
            if (count == 0) {
                // pas encore trouvé : juste une ombre grise
                HorsePixelArt.speciesSilhouette(g, x + (w - aw) / 2, y + (h - ah) / 2 + hop, scale, sp, 0xFFC4B794);
                // lamas : une petite pastille de la couleur à trouver
                if (i < 4) g.fill(x + 2, y + h - 5, x + 6, y + h - 1, 0xFF000000 | HorseInfo.LLAMA_RGB[i]);
            } else {
                HorsePixelArt.drawSpecies(g, x + (w - aw) / 2, y + (h - ah) / 2 + hop, scale, sp, 0, 0, HorseInfo.slotVariant(i));
                double diag = (col + rw) / 6.0;
                double dd = Math.abs(sweep - diag);
                if (dd < 0.07) {
                    int sx = x + w - 6, sy = y + 4, r = dd < 0.03 ? 2 : 1;
                    g.fill(sx - r, sy, sx + r + 1, sy + 1, 0xFFF0D470);
                    g.fill(sx, sy - r, sx + 1, sy + r + 1, 0xFFF0D470);
                    g.fill(sx, sy, sx + 1, sy + 1, 0xFFFFFBE6);
                }
                // pastille : or = 1 exemplaire, vert = 2 ou plus
                g.fill(x + w - 5, y + h - 5, x + w - 1, y + h - 1, count >= 2 ? GREEN : GOLD);
                if (nb.seenOthers != null && !nb.seenOthers.contains(i)) newBadge(g, x + 1, y + 1, now);
            }
            if (shinyCell) shinyCard(g, x, y, w, h, now, col + rw * 7);
            if (flip < 1f) g.pose().popMatrix();
        }

        // ----- Page de droite : la case choisie -----
        int sel = selected;
        String sp = HorseInfo.SLOT_SPECIES[sel];
        title(g, HorseInfo.slotName(sel), rightX, top, pageW);
        int count = counts[sel];
        if (count == 0) HorsePixelArt.speciesSilhouette(g, rightX, top + 18, 3, sp, 0xFFC4B794);
        else HorsePixelArt.drawSpecies(g, rightX, top + 18, 3, sp, 0, 0, HorseInfo.slotVariant(sel));
        int tx = rightX + 54;
        text(g, fit(L.t("coat.copies", count), pageW - 54), tx, top + 22, count > 0 ? GREEN : INK_LIGHT);
        if (count == 0) paragraph(g, L.t("coat.missing"), tx, top + 34, pageW - 54, INK_LIGHT, 9);
        else {
            g.fill(tx, top + 35, tx + 6, top + 41, GOLD);
            text(g, L.t("collection.legend1"), tx + 9, top + 35, INK_LIGHT);
            int l2 = tx + 9 + this.font.width(L.t("collection.legend1")) + 8;
            g.fill(l2, top + 35, l2 + 6, top + 41, GREEN);
            text(g, L.t("collection.legend2"), l2 + 9, top + 35, INK_LIGHT);
        }
        // les stats fixes de cette espèce, avec le cadenas
        StringBuilder fixed = new StringBuilder();
        if (HorseInfo.isFixed(sp, HorseInfo.STAT_SPEED)) fixed.append(L.t("stat.speed"));
        if (HorseInfo.hasJump(sp) && HorseInfo.isFixed(sp, HorseInfo.STAT_JUMP)) fixed.append(fixed.isEmpty() ? "" : ", ").append(L.t("stat.jump"));
        if (HorseInfo.isFixed(sp, HorseInfo.STAT_HEALTH)) fixed.append(fixed.isEmpty() ? "" : ", ").append(L.t("stat.hearts"));
        if (!fixed.isEmpty() && count > 0) {
            lock(g, tx, top + 47, FIXED);
            String f = fit(L.t("others.fixed_list", fixed.toString()), pageW - 54 - 8);
            text(g, f, tx + 8, top + 47, FIXED);
            tipRegion(tx, top + 46, pageW - 54, 9, L.t("stat.fixed_tip", HorseInfo.speciesName(sp)));
        }

        text(g, L.t("coat.best_two"), rightX, top + 62, INK);
        g.fill(rightX, top + 71, rightX + pageW, top + 72, DASH);
        List<HorseRecord> best = nb.ofSlot(sel);
        if (best.isEmpty()) paragraph(g, L.t("others.none"), rightX, cardY(0) + 4, pageW, INK_LIGHT, 10);
        for (int i = 0; i < Math.min(2, best.size()); i++) {
            HorseRecord r = best.get(i);
            int cy = cardY(i);
            g.fill(rightX, cy, rightX + pageW, cy + 50, r.favorite ? 0xFFEBD3D9 : PAGE_DARK);
            star(g, rightX + 3, cy + 3, i + 1);
            String sc = HorseInfo.pctText(r.score());
            text(g, fit(r.displayName(), pageW - 20 - this.font.width(sc)), rightX + 13, cy + 3, INK);
            scorePct(g, r, rightX + pageW - 3, cy + 3, true);
            scoreBar(g, r, rightX + 3, cy + 13, pageW - 6);
            text(g, fit(statsLine(r), pageW - 6), rightX + 3, cy + 21, INK_LIGHT);
        }
    }
}
