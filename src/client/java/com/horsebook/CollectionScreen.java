package com.horsebook;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Collection des 35 robes.
 * Page de gauche : tout le tableau (7 couleurs x 5 marques), sans coupure.
 * Page de droite : la robe sélectionnée, en grand, avec tes 2 meilleurs.
 */
public class CollectionScreen extends BookScreen {

    /** Robe sélectionnée (gardée quand on revient d'une fiche). */
    private static int selected = -1;
    private long selectedAt = 0;
    private int glowColor = -1;      // colonne de couleur qui brille (clic sur une pastille)
    private long glowAt = 0;


    /** Ouvre la collection sur cette robe (depuis les statistiques). */
    public static void select(int coat) {
        selected = coat;
    }

    private int labelW, cellW, cellH, gridX, gridY;

    public CollectionScreen() {
        super(null);
    }

    @Override
    protected Section section() {
        return Section.COLLECTION;
    }

    private int cellX(int color) {
        return gridX + color * cellW;
    }

    private int cellY(int marking) {
        return gridY + marking * cellH;
    }

    @Override
    protected void initPage() {
        Notebook nb = Notebook.get();
        if (selected < 0 && nb != null) {
            selected = 0;
            for (int i = 0; i < HorseInfo.TOTAL; i++) if (nb.count(i) > 0) { selected = i; break; }
        }
        if (selected < 0) selected = 0;
        if (nb != null) {
            if (nb.seenCoats == null) {
                // ancien carnet : tout ce qu'on a déjà compte comme « vu »
                nb.seenCoats = new java.util.ArrayList<>();
                for (int i = 0; i < HorseInfo.TOTAL; i++) if (nb.count(i) > 0) nb.seenCoats.add(i);
                Notebook.markDirty();
            }
            // Les 3 grandes fêtes de la collection (chacune une seule fois) :
            //  1. les 35 robes  2. 2 chevaux de chaque robe  3. toutes les cartes brillantes
            boolean all = nb.coatsOwned() >= HorseInfo.TOTAL;
            boolean doubles = all, shinyAll = all;
            for (int i = 0; i < HorseInfo.TOTAL && all; i++) {
                if (nb.count(i) < 2) doubles = false;
                if (!shinyPair(nb, i)) shinyAll = false;
            }
            int level = 0;
            if (all && !nb.completeCelebrated) level = 1;
            if (doubles && !nb.doubleCelebrated) level = 2;
            if (shinyAll && !nb.shinyCelebrated) level = 3;
            if (level > 0) {
                if (all) nb.completeCelebrated = true;
                if (doubles) nb.doubleCelebrated = true;
                if (shinyAll) nb.shinyCelebrated = true;
                Notebook.markDirty();
                Party.begin(level, Section.COLLECTION);
            }
        }

        labelW = 56;
        cellW = Math.max(18, (pageW - labelW) / HorseInfo.COLOR_COUNT);
        int gridW = labelW + cellW * HorseInfo.COLOR_COUNT;
        gridX = leftX + (pageW - gridW) / 2 + labelW;
        cellH = Math.max(18, Math.min(32, (bottom - 6 - (top + 26)) / HorseInfo.MARKING_COUNT));
        // Bloc (pastilles + tableau) centré verticalement sous le titre
        int block = 10 + cellH * HorseInfo.MARKING_COUNT;
        int areaTop = top + 16, areaBottom = bottom - 2;
        gridY = areaTop + Math.max(0, (areaBottom - areaTop - block) / 2) + 10;

        for (int color = 0; color < HorseInfo.COLOR_COUNT; color++) {
            for (int marking = 0; marking < HorseInfo.MARKING_COUNT; marking++) {
                final int idx = HorseInfo.index(color, marking);
                final int cx0 = cellX(color) + (cellW - 1) / 2, cy0 = cellY(marking) + 2;
                var b = hiddenButton(cellX(color), cellY(marking), cellW - 1, cellH - 1, () -> {
                    selected = idx;
                    selectedAt = System.currentTimeMillis();
                    if (nb != null && nb.count(idx) > 0) {
                        petAnimal(HorseInfo.HORSE, cx0, cy0);          // il hennit, avec des coeurs
                        if (nb.seenCoats != null && !nb.seenCoats.contains(idx)) {
                            nb.seenCoats.add(idx);                    // le badge « Nouveau ! » disparaît
                            Notebook.markDirty();
                        }
                    } else {
                        question(cx0, cy0 + 6);                      // robe pas encore trouvée : un « ? »
                    }
                    this.rebuildWidgets();
                });
                if (nb != null) {
                    boolean isNew = nb.count(idx) > 0 && nb.seenCoats != null && !nb.seenCoats.contains(idx);
                    boolean shinyPair = shinyPair(nb, idx);
                    b.setMessage(Component.literal(HorseInfo.name(idx) + "\n" + L.t("collection.copies", nb.count(idx))
                            + (isNew ? "\n" + L.t("collection.new") : "")
                            + (shinyPair ? "\n" + L.t("collection.shiny_pair", Math.min(100, Settings.get().shinyThreshold)) : "")));
                }
            }
        }

        // Clic sur le titre : rejouer la plus grande fête déjà gagnée
        if (nb != null) {
            PaperButton replay = clickArea(leftX + 20, top - 2, pageW - 40, 13, b -> {
                int lv = nb.shinyCelebrated ? 3 : nb.doubleCelebrated ? 2 : nb.completeCelebrated ? 1 : 0;
                if (lv > 0) Party.begin(lv, Section.COLLECTION);
            });
            replay.silent = true;
            if (nb.completeCelebrated) replay.setMessage(L.c("collection.replay"));
        }

        // Survol des pastilles de couleur (en haut) et des noms de marques (à gauche) : le nom complet
        for (int c = 0; c < HorseInfo.COLOR_COUNT; c++) {
            final int col = c;
            PaperButton sw = clickArea(cellX(c), gridY - 10, cellW - 1, 9, b -> {
                glowColor = col;
                glowAt = System.currentTimeMillis();
                this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.5F));
            });
            sw.silent = true;
            sw.setMessage(Component.literal(HorseInfo.colorName(c)));
        }
        for (int m = 0; m < HorseInfo.MARKING_COUNT; m++) {
            PaperButton lb = clickArea(leftX, cellY(m), Math.max(1, cellX(0) - leftX - 2), cellH - 1, b -> { });
            lb.silent = true;
            lb.setMessage(Component.literal(HorseInfo.markingLong(m)));
        }

        // Page de droite : actions sur la robe sélectionnée
        if (nb == null) return;
        List<HorseRecord> best = nb.ofCoat(selected);
        int half = (pageW - 4 - 20 - 4) / 2;
        for (int i = 0; i < Math.min(2, best.size()); i++) {
            HorseRecord r = best.get(i);
            int y = cardY(i) + 34;
            // le coeur en premier, puis Fiche et Localiser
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
            r.color = HorseInfo.colorOf(selected);
            r.marking = HorseInfo.markingOf(selected);
            r.speed = (HorseInfo.SPEED_MIN + HorseInfo.SPEED_MAX) / 2;
            r.jump = (HorseInfo.JUMP_MIN + HorseInfo.JUMP_MAX) / 2;
            r.hearts = (HorseInfo.HEARTS_MIN + HorseInfo.HEARTS_MAX) / 2;
            nb.horses.add(r);
            if (nb.seenCoats != null && nb.rank(r) > 0) nb.seenCoats.remove(Integer.valueOf(r.coat()));
            Notebook.save();
            this.minecraft.gui.setScreen(new HorseScreen(r, this, true));
        }).setMessage(L.c("btn.add_manual_tip"));
        if (best.size() > 2) {
            String all = L.t("coat.see_all", best.size() - 2);
            int w = Math.min(pageW - 30 - this.font.width(L.t("btn.add_manual")) - 10, this.font.width(all) + 2);
            link(rightX + pageW - 26 - w, ly, w, 10, () -> all, () -> {
                RecordListScreen.LIST_QUERY.reset();
                RecordListScreen.LIST_QUERY.species = 0;
                RecordListScreen.LIST_QUERY.color = HorseInfo.colorOf(selected);
                RecordListScreen.LIST_QUERY.marking = HorseInfo.markingOf(selected);
                goTo(Section.LIST, 1);
            });
        }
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
        int[] counts = new int[HorseInfo.TOTAL];
        boolean[] shiny = new boolean[HorseInfo.TOTAL];
        for (int i = 0; i < HorseInfo.TOTAL; i++) {
            counts[i] = nb.count(i);
            shiny[i] = counts[i] >= 2 && shinyPair(nb, i);
        }

        // ----- Page de gauche : le tableau complet -----
        // le compteur monte de 0 à mon total à l'ouverture
        int ownedNow = 0;
        for (int c : counts) if (c > 0) ownedNow++;
        int shownOwned = Math.round(ownedNow * ease(openedAt, 1200));
        if (ownedNow >= HorseInfo.TOTAL) {
            // collection complète : titre doré
            String tt = L.t("collection.title", shownOwned, HorseInfo.TOTAL);
            centered(g, tt, leftX + pageW / 2 + 1, top + 1, GOLD_DARK);
            centered(g, tt, leftX + pageW / 2, top, GOLD);
            g.fill(leftX + (pageW - this.font.width(tt) - 16) / 2, top + 10, leftX + (pageW + this.font.width(tt) + 16) / 2, top + 11, GOLD);
        } else {
            title(g, L.t("collection.title", shownOwned, HorseInfo.TOTAL), leftX, top, pageW);
        }
        long now = System.currentTimeMillis();
        // une étincelle dorée traverse le tableau en diagonale, toutes les 4 secondes
        double sweep = (Math.max(0, now - openedAt) % 4000) / 1300.0 - 0.15;
        for (int c = 0; c < HorseInfo.COLOR_COUNT; c++) {
            // pastille de couleur + nom en petit
            int x = cellX(c);
            // pastille de la couleur (le nom complet s'affiche au survol d'une case et à droite)
            g.fill(x + 1, gridY - 8, x + cellW - 2, gridY - 3, 0xFF000000 | HorseInfo.COAT_RGB[c]);
            g.fill(x + 1, gridY - 3, x + cellW - 2, gridY - 2, 0x40000000);
        }
        for (int m = 0; m < HorseInfo.MARKING_COUNT; m++) {
            text(g, fit(HorseInfo.markingShort(m), labelW - 3), gridX - labelW, cellY(m) + (cellH - 1) / 2 - 4, INK);
        }
        int scale = cellW >= 34 && cellH >= 26 ? 2 : 1;
        for (int c = 0; c < HorseInfo.COLOR_COUNT; c++) {
            for (int m = 0; m < HorseInfo.MARKING_COUNT; m++) {
                int idx = HorseInfo.index(c, m);
                int x = cellX(c), y = cellY(m), w = cellW - 1, h = cellH - 1;
                // à l'ouverture, les cases se retournent comme des cartes, en vague
                float flip = Math.max(0f, Math.min(1f, (now - openedAt - (c + m) * 70L) / 360f));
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
                int count = counts[idx];
                int border = idx == selected ? COVER_DARK : count > 0 ? BTN_BORDER : DASH;
                g.fill(x, y, x + w, y + h, border);
                boolean shinyCell = shiny[idx];
                // couple brillant : fond doré pâle (le cadre garde sa couleur normale)
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, shinyCell ? (hover ? 0xFFF8EBB8 : 0xFFF3DE96) : hover ? BTN_HOVER : count > 0 ? PAGE : PAGE_DARK);
                if (idx == selected) g.fill(x + 1, y + 1, x + w - 1, y + 2, COVER);
                int aw = HorsePixelArt.W * scale, ah = HorsePixelArt.H * scale;
                // la case choisie : son cheval fait un petit saut
                int hop = 0;
                if (idx == selected && now - selectedAt < 650) hop = -(int) Math.round(Math.sin((now - selectedAt) / 650.0 * Math.PI) * 4);
                if (count == 0) {
                    // robe pas encore trouvée : juste une ombre grise
                    HorsePixelArt.silhouette(g, x + (w - aw) / 2, y + (h - ah) / 2 + hop, scale, 0xFFC4B794);
                } else {
                    HorsePixelArt.draw(g, x + (w - aw) / 2, y + (h - ah) / 2 + hop, scale, c, m);
                }
                if (count > 0) {
                    double diag = (c + m) / (double) (HorseInfo.COLOR_COUNT + HorseInfo.MARKING_COUNT - 2);
                    double dd = Math.abs(sweep - diag);
                    if (dd < 0.07) {
                        int sx = x + w - 6, sy = y + 4, r = dd < 0.03 ? 2 : 1;
                        g.fill(sx - r, sy, sx + r + 1, sy + 1, 0xFFF0D470);
                        g.fill(sx, sy - r, sx + 1, sy + r + 1, 0xFFF0D470);
                        g.fill(sx, sy, sx + 1, sy + 1, 0xFFFFFBE6);
                    }
                    // pastille : or = 1 exemplaire, vert = 2 ou plus
                    g.fill(x + w - 5, y + h - 5, x + w - 1, y + h - 1, count >= 2 ? GREEN : GOLD);
                    // robe toute neuve : petit badge doré qui scintille
                    if (nb.seenCoats != null && !nb.seenCoats.contains(idx)) newBadge(g, x + 1, y + 1, now);
                }
                // les 2 meilleurs reproducteurs de cette robe sont « brillants » : la carte brille aussi
                if (shinyCell) shinyCard(g, x, y, w, h, now, c + m * 7);
                // colonne de la couleur cliquée : elle brille un instant
                if (c == glowColor && now - glowAt < 900) {
                    int a = (int) (Math.sin((now - glowAt) / 900.0 * Math.PI) * 150);
                    int gc = a << 24 | 0xF0D470;
                    g.fill(x, y, x + w, y + 1, gc);
                    g.fill(x, y + h - 1, x + w, y + h, gc);
                    g.fill(x, y, x + 1, y + h, gc);
                    g.fill(x + w - 1, y, x + w, y + h, gc);
                    g.fill(x + 1, y + 1, x + w - 1, y + h - 1, (a / 4) << 24 | 0xF0D470);
                }
                if (flip < 1f) g.pose().popMatrix();
            }
        }

        // ----- Page de droite : la robe sélectionnée -----
        int idx = selected;
        title(g, HorseInfo.name(idx), rightX, top, pageW);
        // le grand cheval est vivant : il remue la queue et cligne des yeux de temps en temps
        long life = Math.max(0, now - openedAt); // peut être négatif pendant que la page tourne
        long tp = Math.floorMod(life, 2600L);
        HorsePixelArt.tailSwish = tp < 600 ? new int[]{-1, 0, 1, 0}[(int) Math.min(3, tp / 150)] : 0;
        HorsePixelArt.blink = life % 3700 < 140;
        HorsePixelArt.draw(g, rightX, top + 18, 3, HorseInfo.colorOf(idx), HorseInfo.markingOf(idx));
        HorsePixelArt.tailSwish = 0;
        HorsePixelArt.blink = false;
        int count = counts[idx];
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

        text(g, L.t("coat.best_two"), rightX, top + 62, INK);
        g.fill(rightX, top + 71, rightX + pageW, top + 72, DASH);
        List<HorseRecord> best = nb.ofCoat(idx);
        if (best.isEmpty()) {
            paragraph(g, L.t("coat.none"), rightX, cardY(0) + 4, pageW, INK_LIGHT, 10);
        }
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

    // ---------- petites animations ----------

    /** Vrai si on a 2 reproducteurs de cette robe dont la moyenne des scores atteint le seuil « brillant » des Paramètres. */
    private static boolean shinyPair(Notebook nb, int coat) {
        List<HorseRecord> best = nb.ofCoat(coat);
        if (best.size() < 2) return false;
        return isShiny((best.get(0).score() + best.get(1).score()) / 2.0);
    }

}
