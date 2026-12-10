package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Paramètres sur 2 doubles pages (on tourne avec le coin) :
 *  1. à gauche le repère de localisation, à droite l'affichage ;
 *  2. l'aide.
 */
public class SettingsScreen extends BookScreen {

    private static final int[] DURATIONS = {0, 30, 60, 120, 180, 300, 600};

    private int spread = 0;
    private boolean confirmReset = false;
    private net.minecraft.client.gui.components.EditBox thresholdBox;

    public SettingsScreen() {
        this(0);
    }

    public SettingsScreen(int spread) {
        super(null);
        this.spread = spread;
    }


    @Override
    protected Section section() {
        return Section.SETTINGS;
    }

    @Override
    protected int internalPageCount() {
        return 2;
    }

    @Override
    protected int internalPage() {
        return spread;
    }

    @Override
    protected void setInternalPage(int p) {
        spread = p;
        this.rebuildWidgets();
    }

    private int rowY(int i) {
        return top + 22 + i * 21;
    }

    private static int step(int[] values, int current, int dir) {
        int i = 0;
        for (int k = 0; k < values.length; k++) if (values[k] == current) i = k;
        return values[Math.max(0, Math.min(values.length - 1, i + dir))];
    }

    @Override
    protected void initPage() {
        if (openAtEnd) {
            spread = 1;
            openAtEnd = false;
        }
        if (spread != 0) return;
        Settings s = Settings.get();

        // Page de gauche : repère
        int lx = leftX + pageW - 64;
        button(lx, rowY(0), 16, 14, "−", () -> { s.markerSeconds = step(DURATIONS, s.markerSeconds, -1); Settings.save(); });
        button(lx + 48, rowY(0), 16, 14, "+", () -> { s.markerSeconds = step(DURATIONS, s.markerSeconds, 1); Settings.save(); });
        button(lx, rowY(1), 16, 14, "−", () -> { s.arriveDistance = Math.max(1, s.arriveDistance - 1); Settings.save(); });
        button(lx + 48, rowY(1), 16, 14, "+", () -> { s.arriveDistance = Math.min(30, s.arriveDistance + 1); Settings.save(); });
        toggle(lx, rowY(2), 64, 14, () -> s.beam ? L.t("yes") : L.t("no"), () -> s.beam, () -> { s.beam = !s.beam; Settings.save(); });
        toggle(lx, rowY(3), 64, 14, () -> s.icon ? L.t("yes") : L.t("no"), () -> s.icon, () -> { s.icon = !s.icon; Settings.save(); });
        toggle(lx, rowY(5), 64, 14, () -> s.autoArchiveDead ? L.t("yes") : L.t("no"), () -> s.autoArchiveDead,
                () -> { s.autoArchiveDead = !s.autoArchiveDead; Settings.save(); });
        toggle(lx, rowY(6), 64, 14, () -> s.pageAnimation ? L.t("yes") : L.t("no"), () -> s.pageAnimation,
                () -> { s.pageAnimation = !s.pageAnimation; Settings.save(); });
        toggle(lx, rowY(7), 64, 14, () -> s.autoRecord ? L.t("yes") : L.t("no"), () -> s.autoRecord,
                () -> { s.autoRecord = !s.autoRecord; Settings.save(); })
                .setMessage(L.c("settings.auto_record_tip"));
        toggle(lx, rowY(8), 64, 14, () -> s.autoRemount ? L.t("yes") : L.t("no"), () -> s.autoRemount,
                () -> { s.autoRemount = !s.autoRemount; Settings.save(); })
                .setMessage(L.c("settings.auto_remount_tip"));

        // Page de droite : affichage
        int rx = rightX + pageW - 64;
        // seuil « brillant » : de 1 % à 100 %, avec − / + ou en tapant le chiffre
        if (s.shinyThreshold > 100) { s.shinyThreshold = 100; Settings.save(); } // l'ancien « jamais » n'existe plus
        button(rx, rowY(0), 16, 14, "−", () -> { s.shinyThreshold = Math.max(1, s.shinyThreshold - 1); Settings.save(); this.rebuildWidgets(); });
        button(rx + 48, rowY(0), 16, 14, "+", () -> { s.shinyThreshold = Math.min(100, s.shinyThreshold + 1); Settings.save(); this.rebuildWidgets(); });
        var box = field(rx + 19, rowY(0) + 3, 20, String.valueOf(s.shinyThreshold), 3);
        box.setResponder(txt -> {
            try {
                int n = Integer.parseInt(txt.trim());
                s.shinyThreshold = Math.max(1, Math.min(100, n)); // 0 → 1 %, plus de 100 → 100 %
                Settings.save();
                if (n > 100 || n < 1) thresholdBox.setValue(String.valueOf(s.shinyThreshold)); // la case affiche la vraie valeur
            } catch (NumberFormatException ignored) {
                // pas (encore) un nombre : on attend
            }
        });
        thresholdBox = box;
        toggle(rx, rowY(1), 64, 14, () -> s.shinyAnimation ? L.t("yes") : L.t("no"), () -> s.shinyAnimation,
                () -> { s.shinyAnimation = !s.shinyAnimation; Settings.save(); });
        cycle(rightX, rowY(4), pageW - 24, 14, () -> L.t("panel." + s.infoPanel.toLowerCase()), dir -> {
            String[] all = InventoryPanel.PLACES;
            int i = 0;
            for (int k = 0; k < all.length; k++) if (all[k].equals(s.infoPanel)) i = k;
            s.infoPanel = all[Math.floorMod(i + dir, all.length)];
            Settings.save();
        });

        // Page de départ : toujours la même (au choix) ou la dernière ouverte
        toggle(rx, rowY(5), 64, 14, () -> s.fixedPage ? L.t("yes") : L.t("no"), () -> s.fixedPage,
                () -> { s.fixedPage = !s.fixedPage; Settings.save(); this.rebuildWidgets(); });
        if (s.fixedPage) {
            cycle(rightX, rowY(6), pageW - 24, 14, () -> BookScreen.sectionName(startSection()), dir -> {
                Section[] all = START_PAGES;
                int i = 0;
                for (int k = 0; k < all.length; k++) if (all[k].name().equals(s.fixedSection)) i = k;
                s.fixedSection = all[Math.floorMod(i + dir, all.length)].name();
                Settings.save();
            });
        }

        // Ce que compte le score (vitesse / saut / vie)
        int third = (pageW - 8) / 3;
        toggle(rightX, rowY(8), third, 14, () -> L.t("stat.speed"), () -> s.scoreSpeed,
                () -> { s.scoreSpeed = !s.scoreSpeed; Settings.save(); });
        toggle(rightX + third + 4, rowY(8), third, 14, () -> L.t("stat.jump"), () -> s.scoreJump,
                () -> { s.scoreJump = !s.scoreJump; Settings.save(); });
        toggle(rightX + 2 * (third + 4), rowY(8), third, 14, () -> L.t("stat.hearts"), () -> s.scoreHealth,
                () -> { s.scoreHealth = !s.scoreHealth; Settings.save(); });

        // Remise à zéro (cliquer 2 fois)
        dangerButton(rightX, bottom - 16, pageW - 28, 14,
                () -> confirmReset ? L.t("settings.reset_confirm") : L.t("settings.reset"), () -> {
                    if (!confirmReset) {
                        confirmReset = true;
                        return;
                    }
                    confirmReset = false;
                    Settings.reset();
                    this.rebuildWidgets();
                });
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        statEase = 1f; // l'aperçu de la barre brillante n'est pas animé
        if (spread == 1) {
            drawHelp(g);
            return;
        }
        Settings s = Settings.get();
        int labelW = pageW - 70;

        // ----- Repère -----
        title(g, L.t("settings.title"), leftX, top, pageW);
        int lx = leftX + pageW - 64;
        text(g, fit(L.t("settings.duration"), labelW), leftX, rowY(0) + 3, INK);
        String d = s.markerSeconds == 0 ? L.t("settings.until_arrival")
                : s.markerSeconds < 60 ? s.markerSeconds + " s" : (s.markerSeconds / 60) + " min";
        centered(g, fit(d, 30), lx + 32, rowY(0) + 3, INK);
        text(g, fit(L.t("settings.arrive"), labelW), leftX, rowY(1) + 3, INK);
        centered(g, s.arriveDistance + " bl", lx + 32, rowY(1) + 3, INK);
        text(g, fit(L.t("settings.beam"), labelW), leftX, rowY(2) + 3, INK);
        text(g, fit(L.t("settings.icon"), labelW), leftX, rowY(3) + 3, INK);
        text(g, L.t("settings.other"), leftX, rowY(4) + 6, INK_LIGHT);
        g.fill(leftX, rowY(4) + 15, leftX + pageW, rowY(4) + 16, DASH);
        text(g, fit(L.t("settings.auto_dead"), labelW), leftX, rowY(5) + 3, INK);
        text(g, fit(L.t("settings.animation"), labelW), leftX, rowY(6) + 3, INK);
        text(g, fit(L.t("settings.auto_record"), labelW), leftX, rowY(7) + 3, INK);
        text(g, fit(L.t("settings.auto_remount"), labelW), leftX, rowY(8) + 3, INK);

        // ----- Affichage -----
        title(g, L.t("settings.display"), rightX, top, pageW);
        int rx = rightX + pageW - 64;
        text(g, fit(L.t("settings.shiny"), labelW), rightX, rowY(0) + 3, INK);
        // le chiffre se tape dans la petite case ; « % » à côté, ou « jamais » si la case est vide
        text(g, "%", rx + 40, rowY(0) + 3, INK);
        text(g, fit(L.t("settings.shiny_anim"), labelW), rightX, rowY(1) + 3, INK);
        // aperçu
        if (s.shinyThreshold <= 100) {
            text(g, L.t("settings.preview"), rightX, rowY(2) + 4, INK_LIGHT);
            pct(g, Math.max(s.shinyThreshold, 96), rightX + pageW, rowY(2) + 4, true);
            bar(g, rightX + 60, rowY(2) + 6, pageW - 100, Math.max(s.shinyThreshold, 96));
        }
        text(g, fit(L.t("settings.panel"), pageW), rightX, rowY(3) + 6, INK);
        text(g, fit(L.t("settings.fixed_page"), labelW), rightX, rowY(5) + 3, INK);
        text(g, fit(L.t("settings.score_uses"), pageW), rightX, rowY(7) + 6, INK_LIGHT);
        g.fill(rightX, rowY(7) + 15, rightX + pageW, rowY(7) + 16, DASH);
    }

    private void drawHelp(GuiGraphicsExtractor g) {
        title(g, L.t("help.title"), leftX, top, pageW);
        title(g, L.t("help.title2"), rightX, top, pageW);
        int y = top + 22;
        for (int i = 1; i <= 4; i++) y = paragraph(g, "• " + L.t("help." + i), leftX, y, pageW, INK, 11) + 6;
        y = top + 22;
        for (int i = 5; i <= 8; i++) y = paragraph(g, "• " + L.t("help." + i), rightX, y, pageW, INK, 11) + 6;
    }
}
