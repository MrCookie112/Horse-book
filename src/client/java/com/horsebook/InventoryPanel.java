package com.horsebook;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;

/**
 * Petite fiche « style carnet » à côté de l'inventaire de la monture.
 * Emplacement réglable dans les paramètres : à gauche (défaut), à droite,
 * dans l'inventaire (zone grise), ou dans un coin de l'écran.
 * Dessinée en dehors de l'inventaire par défaut, pour cohabiter avec d'autres mods.
 */
public final class InventoryPanel {

    private InventoryPanel() {}

    public static final String[] PLACES = {"LEFT", "RIGHT", "INSIDE", "TOP_LEFT", "TOP_RIGHT", "BOTTOM_LEFT", "BOTTOM_RIGHT", "HIDDEN"};

    private static final int W = 116;
    private static final int PAGE = 0xFFF2E6C4, PAGE_DARK = 0xFFE4D3A6, COVER = 0xFF4F7A3A, COVER_DARK = 0xFF2F4A22;
    private static final int GOLD = 0xFFC9A227, INK = 0xFF3B2A1A, INK_LIGHT = 0xFF6B573F, GREEN = 0xFF3E7A2A, RED = 0xFFA8321E;
    private static final int BTN = 0xFFDCC99A, BTN_HOVER = 0xFFEADBB0, BTN_BORDER = 0xFF8A7350;

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof HorseInventoryScreen)) return;
            AbstractHorse horse = HorseInfo.targetHorse(mc);
            if (horse == null) return;
            String place = Settings.get().infoPanel;
            if ("HIDDEN".equals(place)) return; // l'utilisateur a choisi de ne rien afficher
            if ("INSIDE".equals(place)) setupInside(mc, screen, w, h, horse);
            else setupCard(mc, screen, w, h, horse, place);
        });
    }

    // ---------- petite fiche « carnet » ----------

    private static int cardHeight(String species) {
        int lines = 2 + 3; // nom + marques/force, 3 stats
        if (!HorseInfo.hasJump(species)) lines--;
        return 8 + 20 + (lines - 2) * 14 + 6 + 10 + 4 + 15 + 6;
    }

    private static void setupCard(Minecraft mc, Screen screen, int w, int h, AbstractHorse horse, String place) {
        int left = (w - 176) / 2, top = (h - 166) / 2;
        String species = HorseInfo.speciesId(horse);
        int ch = cardHeight(species);
        int x, y;
        switch (place) {
            case "RIGHT" -> { x = left + 176 + 4; y = top; }
            case "TOP_LEFT" -> { x = 4; y = 4; }
            case "TOP_RIGHT" -> { x = w - W - 4; y = 4; }
            case "BOTTOM_LEFT" -> { x = 4; y = h - ch - 4; }
            case "BOTTOM_RIGHT" -> { x = w - W - 4; y = h - ch - 4; }
            default -> { x = left - W - 4; y = top; }
        }
        if (x < 2) x = left + 176 + 4;         // pas la place à gauche : à droite
        if (x + W > w - 2) x = Math.max(2, w - W - 2);
        final int cx = x, cy = y;

        // Le bouton ne se dessine pas lui-même : on le dessine APRÈS le cadre, sinon le cadre le cache.
        PaperButton button = new PaperButton(cx + 6, cy + ch - 21, W - 12, 15,
                b -> Tracker.registerTarget(mc, null), (g, b, mx, my) -> { });
        Screens.getWidgets(screen).add(button);

        ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
            CUTS.clear();
            drawCard(g, mc.font, horse, species, cx, cy, ch);
            paperButton(g, mc.font, button, mx, my, label(horse));
            cutTooltip(g, mc.font, mx, my, s.width);
        });
    }

    private static String label(AbstractHorse horse) {
        Notebook nb = Notebook.get();
        HorseRecord r = nb == null ? null : nb.find(horse.getUUID().toString());
        return r == null ? L.t("inv.record") : L.t("inv.open");
    }

    private static void paperButton(GuiGraphicsExtractor g, Font font, PaperButton b, int mx, int my, String label) {
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
        boolean hover = mx >= x && my >= y && mx < x + w && my < y + h;
        g.fill(x, y, x + w, y + h, BTN_BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hover ? BTN_HOVER : BTN);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x22000000);
        g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, INK, false);
    }

    private static void drawCard(GuiGraphicsExtractor g, Font font, AbstractHorse horse, String species, int x, int y, int h) {
        // cadre : ombre, couverture verte, page beige, coins dorés
        g.fill(x + 3, y + 3, x + W + 3, y + h + 3, 0x55000000);
        g.fill(x, y, x + W, y + h, COVER_DARK);
        g.fill(x + 1, y + 1, x + W - 1, y + h - 1, COVER);
        g.fill(x + 3, y + 3, x + W - 3, y + h - 3, PAGE);
        g.fill(x, y, x + 4, y + 4, GOLD);
        g.fill(x + W - 4, y, x + W, y + 4, GOLD);
        g.fill(x, y + h - 4, x + 4, y + h, GOLD);
        g.fill(x + W - 4, y + h - 4, x + W, y + h, GOLD);

        int tx = x + 7, tw = W - 14;
        int yy = y + 7;
        String line1, line2;
        if (horse instanceof Horse hz) {
            int m = hz.getMarkings().ordinal();
            line1 = HorseInfo.colorName(hz.getVariant().ordinal());
            line2 = m == 0 ? L.t("marking.none_long") : L.t("marking." + m);
        } else {
            line1 = HorseInfo.speciesName(species);
            line2 = horse instanceof Llama ll ? HorseInfo.llamaColor(ll.getVariant().ordinal()) + " · " + L.t("stat.strength_short", ll.getStrength()) : "";
        }
        fitText(g, font, line1, tx, yy, tw, INK);
        if (!line2.isEmpty()) fitText(g, font, line2, tx, yy + 10, tw, INK_LIGHT);
        yy += 22;
        g.fill(tx, yy - 3, tx + tw, yy - 2, 0xFFCDB98A);

        if (HorseInfo.useSpeed()) yy = stat(g, font, L.t("stat.speed"), HorseInfo.fmt1(HorseInfo.readSpeed(horse)),
                pct(HorseInfo.readSpeed(horse), HorseInfo.SPEED_MIN, HorseInfo.SPEED_MAX), tx, yy, tw, HorseInfo.isFixed(species, HorseInfo.STAT_SPEED));
        if (HorseInfo.hasJump(species) && HorseInfo.useJump()) {
            yy = stat(g, font, L.t("stat.jump"), HorseInfo.fmt1(HorseInfo.readJump(horse)),
                    pct(HorseInfo.readJump(horse), HorseInfo.JUMP_MIN, HorseInfo.JUMP_MAX), tx, yy, tw, HorseInfo.isFixed(species, HorseInfo.STAT_JUMP));
        }
        if (HorseInfo.useHealth()) yy = stat(g, font, L.t("stat.hearts"), HorseInfo.fmt1(HorseInfo.readHearts(horse)),
                pct(HorseInfo.readHearts(horse), HorseInfo.HEARTS_MIN, HorseInfo.HEARTS_MAX), tx, yy, tw, HorseInfo.isFixed(species, HorseInfo.STAT_HEALTH));

        Notebook nb = Notebook.get();
        HorseRecord r = nb == null ? null : nb.find(horse.getUUID().toString());
        String status = r == null ? L.t("inv.not_saved") : r.archived ? L.t("inv.archived") : L.t("inv.saved");
        fitText(g, font, status, tx, yy + 2, tw, r == null || r.archived ? 0xFF8A6A0E : GREEN);
    }

    private static double pct(double v, double min, double max) {
        return Math.max(0, Math.min(100, (v - min) / (max - min) * 100));
    }

    private static int stat(GuiGraphicsExtractor g, Font font, String label, String value, double pct, int x, int y, int w, boolean fixed) {
        g.text(font, label, x, y, INK, false);
        if (fixed) {
            BookScreen.lock(g, x + font.width(label) + 3, y, BookScreen.FIXED); // stat fixe pour cette espèce
            CUTS.add(new Object[]{x + font.width(label) + 2, y - 1, 7, 9, L.t("stat.fixed")});
        }
        if (fixed) pct = 100;                                // fixe = le maximum de l'espèce
        String p = HorseInfo.pctText(pct);
        boolean shiny = !fixed && BookScreen.isShiny(pct);
        int pc = fixed ? BookScreen.FIXED : shiny ? 0xFFC99A1E : pct >= 66 ? GREEN : pct >= 40 ? 0xFF8A6A0E : RED;
        g.text(font, p, x + w - font.width(p), y, pc, false);
        g.text(font, value, x + w - font.width(p) - 6 - font.width(value), y, INK_LIGHT, false);
        g.fill(x, y + 9, x + w, y + 11, PAGE_DARK);
        g.fill(x, y + 9, x + (int) (w * pct / 100.0), y + 11, shiny ? 0xFFE0B83A : pc);
        return y + 14;
    }

    /** Textes coupés « … » (et cadenas) de la carte : leur texte complet s'affiche au survol. */
    private static final java.util.List<Object[]> CUTS = new java.util.ArrayList<>();

    private static void fitText(GuiGraphicsExtractor g, Font font, String s, int x, int y, int maxWidth, int color) {
        String shown = fit(font, s, maxWidth);
        g.text(font, shown, x, y, color, false);
        if (!shown.equals(s)) CUTS.add(new Object[]{x, y - 1, font.width(shown), 10, s});
    }

    /** Petite étiquette de papier, comme dans le livre. */
    private static void cutTooltip(GuiGraphicsExtractor g, Font font, int mx, int my, int screenW) {
        for (Object[] c : CUTS) {
            int x = (int) c[0], y = (int) c[1], w = (int) c[2], h = (int) c[3];
            if (mx < x || mx >= x + w || my < y || my >= y + h) continue;
            String full = (String) c[4];
            int tw = font.width(full);
            int tx = Math.min(mx + 8, screenW - tw - 10), ty = Math.max(4, my - 18);
            g.fill(tx - 1, ty - 1, tx + tw + 7, ty + 15, BTN_BORDER);
            g.fill(tx, ty, tx + tw + 6, ty + 14, 0xFFF8EFD0);
            g.text(font, full, tx + 3, ty + 3, INK, false);
            return;
        }
    }

    private static String fit(Font font, String s, int maxWidth) {
        if (font.width(s) <= maxWidth) return s;
        while (!s.isEmpty() && font.width(s + "…") > maxWidth) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    // ---------- ancien mode : dans la zone grise de l'inventaire ----------

    private static void setupInside(Minecraft mc, Screen screen, int w, int h, AbstractHorse horse) {
        int left = (w - 176) / 2, top = (h - 166) / 2;
        PaperButton button = new PaperButton(left + 176 + 4, top, 70, 15,
                b -> Tracker.registerTarget(mc, null),
                (g, b, mx, my) -> paperButton(g, mc.font, b, mx, my, label(horse)));
        Screens.getWidgets(screen).add(button);
        String species = HorseInfo.speciesId(horse);
        boolean chest = horse instanceof net.minecraft.world.entity.animal.equine.AbstractChestedHorse c && c.hasChest();
        int x = chest ? left + 176 + 4 : left + 82;
        int y = chest ? top + 20 : top + 20;
        boolean shadow = chest;
        int ink = chest ? 0xFFFFFFFF : 0xFF404040;

        ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
            int yy = y;
            if (horse instanceof Horse hz) {
                int m = hz.getMarkings().ordinal();
                g.text(mc.font, HorseInfo.colorName(hz.getVariant().ordinal()), x, yy, ink, shadow);
                g.text(mc.font, m == 0 ? L.t("marking.none_long") : L.t("marking." + m), x, yy + 9, ink, shadow);
            } else {
                g.text(mc.font, HorseInfo.speciesName(species), x, yy, ink, shadow);
            }
            yy += 21;
            g.text(mc.font, L.t("inv.speed", HorseInfo.fmt1(HorseInfo.readSpeed(horse))), x, yy, ink, shadow);
            if (HorseInfo.hasJump(species)) {
                yy += 9;
                g.text(mc.font, L.t("inv.jump", HorseInfo.fmt1(HorseInfo.readJump(horse))), x, yy, ink, shadow);
            }
            g.text(mc.font, L.t("inv.hearts", HorseInfo.fmt1(HorseInfo.readHearts(horse))), x, yy + 9, ink, shadow);
        });
    }
}
