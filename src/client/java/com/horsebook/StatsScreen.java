package com.horsebook;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Statistiques, sur 3 doubles pages, toutes animées :
 *  1. mes chiffres (tuiles) | moyennes (barres qui montent) + champion de la barre choisie
 *  2. podium (blocs or/argent/bronze, chevaux qui sautillent) | robes
 *  3. espèces (anneau qui s'écarte au survol) | répartition des scores
 * Survol = info en bas de page ; clic = petit « pop » + son (ou ouvre la fiche / la liste).
 */
public class StatsScreen extends BookScreen {

    private int spread;

    private static final Map<String, Integer> SPECIES_COLORS = new LinkedHashMap<>();
    static {
        SPECIES_COLORS.put(HorseInfo.HORSE, 0xFFB0602A);
        SPECIES_COLORS.put("minecraft:donkey", 0xFF8B7D6B);
        SPECIES_COLORS.put("minecraft:mule", 0xFF4A3322);
        SPECIES_COLORS.put("minecraft:skeleton_horse", 0xFFCFCFBE);
        SPECIES_COLORS.put("minecraft:zombie_horse", 0xFF5E8C4A);
        SPECIES_COLORS.put("minecraft:llama", 0xFFE0C9A0);
        SPECIES_COLORS.put("minecraft:camel", 0xFFC9A26B);
        SPECIES_COLORS.put("minecraft:camel_husk", 0xFF8E7A5A);
    }

    private static final int BRONZE = 0xFFB07A3A;

    /** Zone cliquable de la page (recalculée à chaque image). */
    private record Zone(int x, int y, int w, int h, Runnable action) {
        boolean has(double mx, double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    private final List<Zone> zones = new ArrayList<>();
    private String popKey = "";
    private long popAt = 0;
    private String tipLeft = null, tipRight = null;
    private static int selectedStat = 3; // barre choisie dans les moyennes (3 = score)

    public StatsScreen() {
        this(0);
    }

    public StatsScreen(int spread) {
        super(null);
        this.spread = spread;
    }

    @Override
    protected Section section() {
        return Section.STATS;
    }

    @Override
    protected int internalPageCount() {
        return 3;
    }

    @Override
    protected int internalPage() {
        return spread;
    }

    @Override
    protected void setInternalPage(int p) {
        spread = p;
        openedAt = flipEnd(); // les barres attendent que la page soit tournée
        zones.clear();
    }

    @Override
    protected void initPage() {
        if (openAtEnd) {
            spread = 2;
            openAtEnd = false;
        }
    }

    // ---------- petites mécaniques d'animation ----------

    private long now() {
        return System.currentTimeMillis();
    }

    /** 0 → 1 en douceur à l'ouverture de la double page (barres qui montent…). */
    private float grow() {
        float t = Math.max(0f, Math.min(1f, (now() - openedAt) / 1200f));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** Petit rebond (0 → 1 → 0) juste après un clic sur l'élément « key ». */
    private float pop(String key) {
        if (!key.equals(popKey)) return 0;
        long d = now() - popAt;
        return d > 550 ? 0 : (float) Math.sin(d / 550.0 * Math.PI);
    }

    private void click(String key, float pitch) {
        popKey = key;
        popAt = now();
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, pitch, 0.6F));
    }

    private boolean hover(int x, int y, int w, int h, int mx, int my) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void zone(int x, int y, int w, int h, Runnable action) {
        zones.add(new Zone(x, y, w, h, action));
    }

    @Override
    protected boolean wantsPageClicks() {
        return true;
    }

    @Override
    protected boolean onPageClick(double mx, double my) {
        lastClickX = mx;
        lastClickY = my;
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (z.has(mx, my)) {
                z.action().run();
                return true;
            }
        }
        return false;
    }

    private void openSheet(HorseRecord r) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.0F));
        this.minecraft.gui.setScreen(new HorseScreen(r, this, false));
    }

    // ---------- dessin ----------

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        zones.clear();
        tipLeft = null;
        tipRight = null;
        Notebook nb = Notebook.get();
        if (nb == null) return;
        switch (spread) {
            case 0 -> { drawNumbers(g, nb, mx, my); drawAverages(g, nb, mx, my); }
            case 1 -> { drawPodium(g, nb, mx, my); drawCoats(g, nb, mx, my); }
            default -> { drawSpecies(g, nb, mx, my); drawScores(g, nb, mx, my); }
        }
        // ligne d'info en bas de chaque page (ce qu'on survole)
        tip(g, tipLeft, leftX);
        tip(g, tipRight, rightX);
    }

    private void tip(GuiGraphicsExtractor g, String s, int x) {
        int y = bottom - 9;
        g.fill(x, y - 3, x + pageW, y - 2, DASH);
        // centré (pour ne pas passer sous les coins de page), en taille normale pour rester lisible
        String line = fit(s == null ? L.t("stats.hint") : s, pageW - 40);
        text(g, line, x + (pageW - this.font.width(line)) / 2, y - 1, s == null ? INK_LIGHT : INK);
    }

    private static String distance(double meters) {
        return meters < 1000 ? (int) meters + " m" : String.format(Locale.ROOT, "%.2f km", meters / 1000);
    }

    private static double pct(double v, double min, double max) {
        return Math.max(0, Math.min(100, (v - min) / (max - min) * 100));
    }

    // ====================== double page 1 ======================

    private void drawNumbers(GuiGraphicsExtractor g, Notebook nb, int mx, int my) {
        title(g, L.t("stats.numbers"), leftX, top, pageW);
        int sold = 0, given = 0;
        for (HorseRecord r : nb.archivedList()) {
            if ("sold".equals(r.archiveReason)) sold++;
            if ("given".equals(r.archiveReason)) given++;
        }
        int gridTop = top + 17, gridBottom = bottom - 14;
        int tw = (pageW - 4) / 2, th = (gridBottom - gridTop - 9) / 4;
        Object[][] tiles = {
                {"ridden", Sprites.SADDLE, distance(nb.stats.ridden), null},
                {"tamed", Sprites.HEART, String.valueOf(nb.stats.tamed), null},
                {"born", Sprites.GOLDEN_APPLE, String.valueOf(nb.stats.born), null},
                {"died", Sprites.LIGHTNING, String.valueOf(nb.stats.died), null},
                {"sold", Sprites.EMERALD, String.valueOf(sold), (Runnable) () -> goTo(Section.ARCHIVES, 1)},
                {"given", Sprites.LEAD, String.valueOf(given), (Runnable) () -> goTo(Section.ARCHIVES, 1)},
                {"recorded", Sprites.HAY, String.valueOf(nb.activeCount()), (Runnable) () -> {
                    RecordListScreen.LIST_QUERY.reset();
                    goTo(Section.LIST, 1);
                }},
                {"favorites", Sprites.HEART, String.valueOf(nb.favoriteCount()), (Runnable) () -> {
                    RecordListScreen.LIST_QUERY.reset();
                    RecordListScreen.LIST_QUERY.favOnly = true;
                    goTo(Section.LIST, 1);
                }},
        };
        for (int i = 0; i < tiles.length; i++) {
            String key = (String) tiles[i][0];
            String[] sprite = (String[]) tiles[i][1];
            String value = (String) tiles[i][2];
            Runnable link = (Runnable) tiles[i][3];
            int x = leftX + (i % 2) * (tw + 4), y = gridTop + (i / 2) * (th + 3);
            // les tuiles arrivent l'une après l'autre
            float appear = Math.max(0, Math.min(1, (now() - openedAt - i * 90) / 420f));
            if (appear <= 0) continue;
            y += (int) ((1 - appear) * 6);
            boolean hv = hover(x, y, tw, th, mx, my);
            float p = pop("tile" + i);
            g.fill(x, y, x + tw, y + th, hv ? GOLD : DASH);
            g.fill(x + 1, y + 1, x + tw - 1, y + th - 1, hv ? BTN_HOVER : PAGE_DARK);
            // le titre de la case en haut, puis l'icône et le grand chiffre
            String label = fit(L.t("stats.tile." + key), tw - 6);
            text(g, label, x + (tw - this.font.width(label)) / 2, y + 4, INK);
            g.fill(x + 4, y + 13, x + tw - 4, y + 14, DASH);
            int bob = (int) (p * -3);
            Sprites.draw(g, sprite, x + 6, y + 19 + bob, 2);
            float sc = 1.5f + p * 0.4f;
            g.pose().pushMatrix();
            g.pose().translate(x + tw - 6 - this.font.width(value) * sc, y + 22 - p * 2);
            g.pose().scale(sc);
            g.text(this.font, value, 0, 0, COVER_DARK, false);
            g.pose().popMatrix();
            if (p > 0) sparkle(g, x + tw - 6, y + 20, p);
            if (hv) tipLeft = L.t("stats.tip." + key) + (link != null ? " " + L.t("stats.tip.click") : "");
            final int idx = i;
            zone(x, y, tw, th, link != null ? link : () -> click("tile" + idx, 1.2F + idx * 0.08F));
        }
    }

    private void sparkle(GuiGraphicsExtractor g, int x, int y, float p) {
        int r = 2 + (int) (p * 3);
        int c = (int) (p * 255) << 24 | 0xF0D470;
        g.fill(x - r, y, x + r + 1, y + 1, c);
        g.fill(x, y - r, x + 1, y + r + 1, c);
    }

    private void drawAverages(GuiGraphicsExtractor g, Notebook nb, int mx, int my) {
        title(g, L.t("stats.averages"), rightX, top, pageW);
        List<HorseRecord> horses = new ArrayList<>();
        for (HorseRecord r : nb.active()) if (r.isHorse()) horses.add(r);
        if (horses.isEmpty()) {
            paragraph(g, L.t("stats.no_horse"), rightX, top + 20, pageW, INK_LIGHT, 10);
            return;
        }
        List<ToDoubleFunction<HorseRecord>> pcts = List.of(
                r -> pct(r.speed, HorseInfo.SPEED_MIN, HorseInfo.SPEED_MAX),
                r -> pct(r.jump, HorseInfo.JUMP_MIN, HorseInfo.JUMP_MAX),
                r -> pct(r.hearts, HorseInfo.HEARTS_MIN, HorseInfo.HEARTS_MAX),
                HorseRecord::score);
        List<ToDoubleFunction<HorseRecord>> raw = List.of(r -> r.speed, r -> r.jump, r -> r.hearts, HorseRecord::score);
        String[] units = {" b/s", " bl", " ♥", " %"};
        String[] labels = {L.t("stat.speed"), L.t("stat.jump"), L.t("stat.hearts"), L.t("stat.score")};
        int n = horses.size();
        double[] values = new double[4], rawAvg = new double[4];
        HorseRecord[] champ = new HorseRecord[4];
        for (int i = 0; i < 4; i++) {
            for (HorseRecord r : horses) {
                values[i] += pcts.get(i).applyAsDouble(r);
                rawAvg[i] += raw.get(i).applyAsDouble(r);
                if (champ[i] == null || pcts.get(i).applyAsDouble(r) > pcts.get(i).applyAsDouble(champ[i])) champ[i] = r;
            }
            values[i] /= n;
            rawAvg[i] /= n;
        }
        text(g, fit(L.t("stats.average_of", n), pageW), rightX, top + 15, INK_LIGHT);

        // Barres qui montent à l'ouverture ; survol = détail, clic = choisir la barre
        int chartTop = top + 38, chartH = 62, chartBottom = chartTop + chartH;
        // seulement les stats comptées dans les Paramètres (+ le score)
        java.util.List<Integer> visList = new java.util.ArrayList<>();
        if (HorseInfo.useSpeed()) visList.add(0);
        if (HorseInfo.useJump()) visList.add(1);
        if (HorseInfo.useHealth()) visList.add(2);
        visList.add(3);
        int[] vis = visList.stream().mapToInt(Integer::intValue).toArray();
        if (!visList.contains(selectedStat)) selectedStat = 3;
        int colW = pageW / vis.length;
        // lignes de repère 25 / 50 / 75 %
        for (int q = 1; q <= 3; q++) {
            int ly = chartBottom - chartH * q / 4;
            for (int x = rightX; x < rightX + pageW; x += 4) g.fill(x, ly, x + 2, ly + 1, 0x20000000);
        }
        g.fill(rightX, chartBottom, rightX + pageW, chartBottom + 1, INK_LIGHT);
        float gr = grow();
        for (int k = 0; k < vis.length; k++) {
            int i = vis[k];
            int bw = 22;
            int x = rightX + k * colW + (colW - bw) / 2;
            boolean hv = hover(rightX + k * colW, chartTop - 12, colW, chartH + 24, mx, my);
            float p = pop("bar" + i);
            int h = (int) (chartH * values[i] / 100.0 * gr);
            int color = i == 3 ? COVER : values[i] >= 66 ? GREEN : values[i] >= 40 ? GOLD : RED;
            if (i == selectedStat) g.fill(x - 3, chartBottom - h - 3, x + bw + 3, chartBottom, 0x30C9A227);
            int lift = (int) (p * 3);
            g.fill(x, chartBottom - h - lift, x + bw, chartBottom, hv ? lighten(color) : color);
            g.fill(x + bw - 3, chartBottom - h - lift, x + bw, chartBottom, 0x30000000);
            g.fill(x, chartBottom - h - lift, x + bw, chartBottom - h - lift + 1, 0x40FFFFFF);
            double shown = values[i] * gr;
            statEase = gr; // le chiffre monte, mais garde sa couleur finale
            pct(g, values[i], x + bw / 2 + this.font.width(HorseInfo.pctText(shown)) / 2, chartBottom - h - lift - 10, true);
            statEase = 1f;
            String lab = fit(labels[i], colW - 2);
            centered(g, lab, x + bw / 2, chartBottom + 4, i == selectedStat ? COVER_DARK : INK);
            if (i == selectedStat) g.fill(x + bw / 2 - this.font.width(lab) / 2, chartBottom + 13, x + bw / 2 + this.font.width(lab) / 2, chartBottom + 14, COVER_DARK);
            if (hv) tipRight = L.t("stats.tip.average", labels[i], HorseInfo.fmt1(rawAvg[i]) + units[i]);
            final int idx = i;
            zone(rightX + k * colW, chartTop - 12, colW, chartH + 24, () -> {
                selectedStat = idx;
                click("bar" + idx, 0.9F + idx * 0.15F);
            });
        }

        // Champion de la barre choisie (clic = sa fiche)
        int y = chartBottom + 20;
        HorseRecord c = champ[selectedStat];
        text(g, fit(L.t("stats.champion", labels[selectedStat]), pageW), rightX, y, INK);
        g.fill(rightX, y + 9, rightX + pageW, y + 10, DASH);
        y += 13;
        y = horseCard(g, c, rightX, y, HorseInfo.fmt1(raw.get(selectedStat).applyAsDouble(c)) + units[selectedStat], "champ", mx, my, true);

        // Monture la plus chevauchée
        HorseRecord most = null;
        for (HorseRecord r : nb.horses) if (most == null || r.ridden > most.ridden) most = r;
        if (most != null && most.ridden > 0 && y + 36 < bottom - 12) {
            y += 4;
            text(g, L.t("stats.most_ridden"), rightX, y, INK);
            g.fill(rightX, y + 9, rightX + pageW, y + 10, DASH);
            horseCard(g, most, rightX, y + 13, distance(most.ridden), "most", mx, my, true);
        }
    }

    /** Petite carte cliquable : dessin du cheval, nom, valeur. Renvoie le y suivant. */
    private int horseCard(GuiGraphicsExtractor g, HorseRecord r, int x, int y, String value, String key, int mx, int my, boolean rightPage) {
        int h = 22;
        boolean hv = hover(x, y, pageW, h, mx, my);
        g.fill(x, y, x + pageW, y + h, hv ? BTN_HOVER : r.favorite ? 0xFFEBD3D9 : PAGE_DARK);
        int hop = hv ? (int) Math.round(-Math.abs(Math.sin(now() / 150.0)) * 2) : 0;
        HorsePixelArt.drawRecord(g, x + 3, y + 5 + hop, 1, r);
        text(g, fit(r.displayName(), pageW - 30 - this.font.width(value) - 6), x + 23, y + 7, INK);
        right(g, value, x + pageW - 3, y + 7, COVER_DARK);
        if (hv) {
            if (rightPage) tipRight = L.t("stats.tip.open", r.displayName());
            else tipLeft = L.t("stats.tip.open", r.displayName());
        }
        zone(x, y, pageW, h, () -> openSheet(r));
        return y + h + 2;
    }

    private static int lighten(int c) {
        int r = Math.min(255, (c >> 16 & 0xFF) + 30), gg = Math.min(255, (c >> 8 & 0xFF) + 30), b = Math.min(255, (c & 0xFF) + 30);
        return 0xFF000000 | r << 16 | gg << 8 | b;
    }

    // ====================== double page 2 ======================

    private void drawPodium(GuiGraphicsExtractor g, Notebook nb, int mx, int my) {
        title(g, L.t("stats.podium"), leftX, top, pageW);
        List<HorseRecord> best = new ArrayList<>(nb.active());
        best.sort(Comparator.comparingDouble(HorseRecord::score).reversed());
        if (best.isEmpty()) {
            paragraph(g, L.t("stats.no_horse"), leftX, top + 20, pageW, INK_LIGHT, 10);
            return;
        }
        // Blocs : 2e à gauche, 1er au milieu, 3e à droite
        int[] order = {1, 0, 2};
        int[] heights = {26, 40, 18};
        int[] colors = {SILVER, GOLD, BRONZE};
        int base = top + 112;
        int bw = (pageW - 8) / 3;
        float gr = grow();
        for (int k = 0; k < 3; k++) {
            int rank = order[k];
            int x = leftX + k * (bw + 4);
            int h = (int) (heights[k] * gr);
            int c = colors[rank];
            g.fill(x, base - h, x + bw, base, c);
            g.fill(x, base - h, x + bw, base - h + 2, lighten(c));
            g.fill(x + bw - 3, base - h, x + bw, base, 0x30000000);
            if (h > 10) centered(g, String.valueOf(rank + 1), x + bw / 2, base - h + 4, 0xFFFFFFFF);
            if (rank >= best.size()) continue;
            HorseRecord r = best.get(rank);
            boolean hv = hover(x, base - h - 30, bw, h + 30, mx, my);
            float p = pop("podium" + rank);
            int hop = hv ? (int) Math.round(-Math.abs(Math.sin(now() / 140.0)) * 4) : 0;
            hop -= (int) (p * 6);
            HorsePixelArt.drawRecord(g, x + bw / 2 - 16, base - h - 25 + hop, 2, r);
            if (rank == 0) crown(g, x + bw / 2 - 5, base - h - 34 + hop);
            String name = fitSmall(r.displayName(), bw);
            small(g, name, x + (bw - (int) (this.font.width(name) * 0.75f)) / 2, base + 4, INK);
            String s = HorseInfo.pctText(r.score());
            scorePct(g, r, x + bw / 2 + this.font.width(s) / 2, base + 12, true);
            if (hv) tipLeft = L.t("stats.tip.open", r.displayName());
            zone(x, base - h - 30, bw, h + 46, () -> openSheet(r));
        }
        g.fill(leftX, base, leftX + pageW, base + 1, INK_LIGHT);

        // La suite du classement
        int y = base + 26;
        if (best.size() > 3) {
            text(g, L.t("stats.ranking"), leftX, y, INK);
            g.fill(leftX, y + 9, leftX + pageW, y + 10, DASH);
            y += 12;
        }
        for (int i = 3; i < best.size() && y + 12 < bottom - 12; i++) {
            HorseRecord r = best.get(i);
            boolean hv = hover(leftX, y, pageW, 12, mx, my);
            if (hv) g.fill(leftX, y - 1, leftX + pageW, y + 11, BTN_HOVER);
            text(g, (i + 1) + ".", leftX + 1, y + 1, INK_LIGHT);
            HorsePixelArt.drawRecord(g, leftX + 16, y - 1, 1, r);
            text(g, fit(r.displayName(), pageW - 70), leftX + 36, y + 1, INK);
            scorePct(g, r, leftX + pageW - 2, y + 1, true);
            if (hv) tipLeft = L.t("stats.tip.open", r.displayName());
            zone(leftX, y - 1, pageW, 12, () -> openSheet(r));
            y += 13;
        }
    }

    private void crown(GuiGraphicsExtractor g, int x, int y) {
        String[] px = {"#..#..#..#", "##.##.##.#", "##########", "##########"};
        for (int r = 0; r < px.length; r++)
            for (int c = 0; c < px[r].length(); c++)
                if (px[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, r == 3 ? GOLD_DARK : GOLD);
        g.fill(x + 4, y + 2, x + 6, y + 3, 0xFFC2407A);
    }

    private void drawCoats(GuiGraphicsExtractor g, Notebook nb, int mx, int my) {
        title(g, L.t("stats.coats"), rightX, top, pageW);
        int owned = nb.coatsOwned();
        int y = top + 16;
        // Progression de la collection
        text(g, L.t("stats.collection", owned, HorseInfo.TOTAL), rightX, y, INK);
        y += 10;
        g.fill(rightX, y, rightX + pageW, y + 6, BTN_BORDER);
        g.fill(rightX + 1, y + 1, rightX + pageW - 1, y + 5, PAGE_DARK);
        int fillW = (int) ((pageW - 2) * owned / (double) HorseInfo.TOTAL * grow());
        g.fill(rightX + 1, y + 1, rightX + 1 + fillW, y + 5, COVER);
        g.fill(rightX + 1, y + 1, rightX + 1 + fillW, y + 2, 0x40FFFFFF);
        if (hover(rightX, y - 10, pageW, 16, mx, my)) tipRight = L.t("stats.missing", HorseInfo.TOTAL - owned);
        zone(rightX, y - 10, pageW, 16, () -> goTo(Section.COLLECTION, 1));
        y += 12;

        int common = -1, rare = -1;
        for (int i = 0; i < HorseInfo.TOTAL; i++) {
            int c = nb.count(i);
            if (c == 0) continue;
            if (common < 0 || c > nb.count(common)) common = i;
            if (rare < 0 || c < nb.count(rare)) rare = i;
        }
        if (common < 0) {
            paragraph(g, L.t("stats.no_horse"), rightX, y, pageW, INK_LIGHT, 10);
            return;
        }
        y = coatCard(g, L.t("stats.most_common"), common, nb.count(common), y, mx, my);
        y = coatCard(g, L.t("stats.rarest"), rare, nb.count(rare), y + 2, mx, my);

        // Répartition par couleur (barres qui montent ; clic = la liste filtrée)
        y += 4;
        text(g, L.t("stats.by_color"), rightX, y, INK);
        int chartTop = y + 24, chartBottom = bottom - 22, chartH = chartBottom - chartTop;
        int[] counts = new int[HorseInfo.COLOR_COUNT];
        int max = 1;
        for (HorseRecord r : nb.active()) if (r.isHorse()) counts[r.color]++;
        for (int c : counts) max = Math.max(max, c);
        int colW = pageW / HorseInfo.COLOR_COUNT;
        g.fill(rightX, chartBottom, rightX + pageW, chartBottom + 1, INK_LIGHT);
        float gr = grow();
        for (int c = 0; c < HorseInfo.COLOR_COUNT; c++) {
            int x = rightX + c * colW + 3, w = colW - 6;
            boolean hv = hover(rightX + c * colW, chartTop - 10, colW, chartH + 18, mx, my);
            int h = counts[c] == 0 ? 0 : Math.max(2, (int) (chartH * counts[c] / (double) max * gr));
            int col = 0xFF000000 | HorseInfo.COAT_RGB[c];
            g.fill(x, chartBottom - h, x + w, chartBottom, hv ? lighten(col) : col);
            g.fill(x, chartBottom - h, x + w, chartBottom - h + 1, 0x40000000);
            if (counts[c] > 0) centered(g, String.valueOf(counts[c]), x + w / 2, chartBottom - h - 9, INK);
            g.fill(x, chartBottom + 3, x + w, chartBottom + 6, col);
            if (hv) {
                g.fill(x - 1, chartBottom + 7, x + w + 1, chartBottom + 8, INK);
                tipRight = L.t("stats.tip.color", HorseInfo.colorName(c), counts[c]);
            }
            final int color = c;
            if (counts[c] > 0) zone(rightX + c * colW, chartTop - 10, colW, chartH + 18, () -> {
                RecordListScreen.LIST_QUERY.reset();
                RecordListScreen.LIST_QUERY.species = 0;
                RecordListScreen.LIST_QUERY.color = color;
                goTo(Section.LIST, 1);
            });
        }
    }

    private int coatCard(GuiGraphicsExtractor g, String label, int coat, int count, int y, int mx, int my) {
        int h = 30;
        boolean hv = hover(rightX, y, pageW, h, mx, my);
        g.fill(rightX, y, rightX + pageW, y + h, hv ? BTN_HOVER : PAGE_DARK);
        small(g, label, rightX + 3, y + 3, INK_LIGHT);
        int hop = hv ? (int) Math.round(-Math.abs(Math.sin(now() / 150.0)) * 2) : 0;
        HorsePixelArt.draw(g, rightX + 3, y + 12 + hop, 1, HorseInfo.colorOf(coat), HorseInfo.markingOf(coat));
        text(g, fit(HorseInfo.name(coat), pageW - 50), rightX + 23, y + 15, INK);
        right(g, "×" + count, rightX + pageW - 3, y + 15, COVER_DARK);
        if (hv) tipRight = L.t("stats.tip.coat");
        zone(rightX, y, pageW, h, () -> {
            CollectionScreen.select(coat);
            goTo(Section.COLLECTION, 1);
        });
        return y + h + 2;
    }

    // ====================== double page 3 ======================

    private void drawSpecies(GuiGraphicsExtractor g, Notebook nb, int mx, int my) {
        title(g, L.t("stats.species"), leftX, top, pageW);
        Map<String, Integer> counts = new LinkedHashMap<>();
        int total = 0;
        for (HorseRecord r : nb.active()) {
            String s = SPECIES_COLORS.containsKey(r.species) ? r.species : HorseInfo.HORSE;
            counts.merge(s, 1, Integer::sum);
            total++;
        }
        if (total == 0) {
            paragraph(g, L.t("stats.no_horse"), leftX, top + 20, pageW, INK_LIGHT, 10);
            return;
        }
        List<String> keys = new ArrayList<>(counts.keySet());
        double[] ends = new double[keys.size()];
        double acc = 0;
        for (int i = 0; i < keys.size(); i++) {
            acc += counts.get(keys.get(i)) / (double) total;
            ends[i] = acc * Math.PI * 2;
        }
        int cx = leftX + pageW / 2, cy = top + 66, R = 40, r0 = 21;
        float gr = grow();
        double sweep = gr * Math.PI * 2; // l'anneau se dessine en tournant

        // quelle part est survolée ? (anneau ou légende)
        int hoverIdx = -1;
        double mdx = mx - cx, mdy = my - cy, md = Math.sqrt(mdx * mdx + mdy * mdy);
        if (md >= r0 - 2 && md <= R + 5) {
            double a = Math.atan2(mdx, -mdy);
            if (a < 0) a += Math.PI * 2;
            hoverIdx = 0;
            while (hoverIdx < ends.length - 1 && a > ends[hoverIdx]) hoverIdx++;
        }
        int legendTop = cy + R + 12;
        int lw = (pageW - 4) / 2;
        for (int i = 0; i < keys.size(); i++) {
            int lx = leftX + (i % 2) * (lw + 4), ly = legendTop + (i / 2) * 12;
            if (hover(lx, ly - 1, lw, 11, mx, my)) hoverIdx = i;
        }

        for (int dy = -R - 4; dy <= R + 4; dy++) {
            int runStart = 0, runColor = 0;
            for (int dx = -R - 4; dx <= R + 5; dx++) {
                int color = 0;
                double d2 = dx * dx + dy * dy;
                if (dx <= R + 4 && d2 >= r0 * r0) {
                    double a = Math.atan2(dx, -dy);
                    if (a < 0) a += Math.PI * 2;
                    if (a <= sweep) {
                        int k = 0;
                        while (k < ends.length - 1 && a > ends[k]) k++;
                        int outer = k == hoverIdx ? R + 4 : R;
                        if (d2 <= outer * outer) {
                            color = SPECIES_COLORS.get(keys.get(k));
                            if (k == hoverIdx) color = lighten(color);
                            if (d2 >= (outer - 2) * (outer - 2)) color = darken(color);
                        }
                    }
                }
                if (color != runColor) {
                    if (runColor != 0) g.fill(cx + runStart, cy + dy, cx + dx, cy + dy + 1, runColor);
                    runStart = dx;
                    runColor = color;
                }
            }
        }
        // au centre : le total, ou la part survolée
        String big, sub;
        if (hoverIdx >= 0) {
            int c = counts.get(keys.get(hoverIdx));
            big = String.valueOf(c);
            sub = Math.round(c * 100.0 / total) + " %";
        } else {
            big = String.valueOf(total);
            sub = L.t("stats.mounts");
        }
        float p = pop("species");
        float sc = 2f + p * 0.5f;
        bigText(g, big, cx, cy - 10 - (int) (p * 2), COVER_DARK, sc);
        String subFit = fitSmall(sub, r0 * 2 - 4);
        small(g, subFit, cx - (int) (this.font.width(subFit) * 0.375f), cy + 8, INK_LIGHT);

        // légende sur 2 colonnes
        for (int i = 0; i < keys.size(); i++) {
            String k = keys.get(i);
            int lx = leftX + (i % 2) * (lw + 4), ly = legendTop + (i / 2) * 12;
            if (i == hoverIdx) g.fill(lx - 1, ly - 2, lx + lw, ly + 9, BTN_HOVER);
            g.fill(lx, ly, lx + 6, ly + 6, SPECIES_COLORS.get(k));
            String cnt = String.valueOf(counts.get(k));
            text(g, fit(HorseInfo.speciesName(k), lw - 12 - this.font.width(cnt) - 2), lx + 9, ly - 1, INK);
            right(g, cnt, lx + lw - 2, ly - 1, COVER_DARK);
            final int idx = i;
            zone(lx - 1, ly - 2, lw + 1, 11, () -> cheer(keys.get(idx), cx, cy));
        }
        if (hoverIdx >= 0) tipLeft = L.t("stats.tip.species", HorseInfo.speciesName(keys.get(hoverIdx)));
        zone(cx - R - 4, cy - R - 4, (R + 4) * 2, (R + 4) * 2, () -> {
            double ddx = lastClickX - cx, ddy = lastClickY - cy, dd = Math.sqrt(ddx * ddx + ddy * ddy);
            if (dd < r0 - 2 || dd > R + 5) return;
            double a = Math.atan2(ddx, -ddy);
            if (a < 0) a += Math.PI * 2;
            int k = 0;
            while (k < ends.length - 1 && a > ends[k]) k++;
            cheer(keys.get(k), cx, cy);
        });
    }

    private double lastClickX, lastClickY;


    /** Clic sur une espèce : son cri et des petits coeurs. */
    private void cheer(String species, int cx, int cy) {
        popKey = "species";
        popAt = now();
        petAnimal(species, cx, cy - 18);
    }

    private static int darken(int c) {
        int r = (c >> 16 & 0xFF) * 4 / 5, gg = (c >> 8 & 0xFF) * 4 / 5, b = (c & 0xFF) * 4 / 5;
        return 0xFF000000 | r << 16 | gg << 8 | b;
    }

    private void drawScores(GuiGraphicsExtractor g, Notebook nb, int mx, int my) {
        title(g, L.t("stats.score_spread"), rightX, top, pageW);
        List<HorseRecord> all = nb.active();
        if (all.isEmpty()) {
            paragraph(g, L.t("stats.no_horse"), rightX, top + 20, pageW, INK_LIGHT, 10);
            return;
        }
        int chartTop = top + 28, chartH = 70, chartBottom = chartTop + chartH;
        int[] buckets = new int[10];
        int max = 1;
        for (HorseRecord r : all) buckets[Math.min(9, (int) (r.score() / 10))]++;
        for (int b : buckets) max = Math.max(max, b);
        int colW = pageW / 10;
        for (int q = 1; q <= 3; q++) {
            int ly = chartBottom - chartH * q / 4;
            for (int x = rightX; x < rightX + pageW; x += 4) g.fill(x, ly, x + 2, ly + 1, 0x20000000);
        }
        g.fill(rightX, chartBottom, rightX + pageW, chartBottom + 1, INK_LIGHT);
        float gr = grow();
        for (int b = 0; b < 10; b++) {
            int x = rightX + b * colW + 1, w = colW - 2;
            boolean hv = hover(rightX + b * colW, chartTop - 10, colW, chartH + 12, mx, my);
            float p = pop("bucket" + b);
            int h = buckets[b] == 0 ? 0 : Math.max(2, (int) (chartH * buckets[b] / (double) max * gr));
            int color = b >= 7 ? GREEN : b >= 4 ? GOLD : RED;
            int lift = (int) (p * 3);
            g.fill(x, chartBottom - h - lift, x + w, chartBottom, hv ? lighten(color) : color);
            if (h > 0) g.fill(x, chartBottom - h - lift, x + w, chartBottom - h - lift + 1, 0x40FFFFFF);
            if (buckets[b] > 0 && (hv || p > 0)) centered(g, String.valueOf(buckets[b]), x + w / 2, chartBottom - h - lift - 9, INK);
            if (hv) tipRight = L.t("stats.tip.bucket", buckets[b], b * 10, b * 10 + 9);
            final int idx = b;
            zone(rightX + b * colW, chartTop - 10, colW, chartH + 12, () -> click("bucket" + idx, 0.7F + idx * 0.1F));
        }
        text(g, "0 %", rightX, chartBottom + 3, INK_LIGHT);
        right(g, "100 %", rightX + pageW, chartBottom + 3, INK_LIGHT);

        // Chiffres clés
        double sum = 0;
        HorseRecord top1 = null;
        int shiny = 0, good = 0;
        for (HorseRecord r : all) {
            sum += r.score();
            if (top1 == null || r.score() > top1.score()) top1 = r;
            if (isShiny(r.score())) shiny++;
            if (r.score() >= 66) good++;
        }
        int y = chartBottom + 18;
        y = keyRow(g, L.t("stats.avg_score"), y);
        pct(g, sum / all.size(), rightX + pageW, y - 13, true);
        y = keyRow(g, L.t("stats.good_count"), y);
        right(g, good + " / " + all.size(), rightX + pageW, y - 13, COVER_DARK);
        y = keyRow(g, L.t("stats.shiny_count"), y);
        if (Settings.get().shinyThreshold > 100) right(g, "—", rightX + pageW, y - 13, INK_LIGHT);
        else right(g, String.valueOf(shiny), rightX + pageW, y - 13, COVER_DARK);
        y += 2;
        text(g, L.t("stats.best_score"), rightX, y, INK);
        g.fill(rightX, y + 9, rightX + pageW, y + 10, DASH);
        if (y + 37 < bottom - 12) horseCard(g, top1, rightX, y + 13, HorseInfo.pctText(top1.score()), "best", mx, my, true);
    }

    private int keyRow(GuiGraphicsExtractor g, String label, int y) {
        text(g, fit(label, pageW - 50), rightX, y, INK);
        g.fill(rightX, y + 10, rightX + pageW, y + 11, 0x18000000);
        return y + 13;
    }
}
