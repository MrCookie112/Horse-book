package com.horsebook;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Écran de réglages pour Mod Menu, au style normal de Minecraft (pas les pages du livre) :
 * tous les paramètres du livre + un bouton pour changer les touches (J et K).
 */
public class ConfigScreen extends Screen {

    private final Screen parent;
    private static final int[] DURATIONS = {0, 30, 60, 120, 180, 300, 600};
    private boolean confirmReset = false;

    public ConfigScreen(Screen parent) {
        super(Component.literal(L.t("title")));
        this.parent = parent;
    }

    private static String yesNo(boolean b) {
        return b ? L.t("yes") : L.t("no");
    }

    private static int step(int[] values, int current, int dir) {
        int i = 0;
        for (int k = 0; k < values.length; k++) if (values[k] == current) i = k;
        return values[Math.floorMod(i + dir, values.length)];
    }

    /** Un bouton dont le texte est recalculé à chaque clic. */
    private void button(int x, int y, int w, Supplier<String> label, Runnable action) {
        this.addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            action.run();
            Settings.save();
            this.rebuildWidgets();
        }).bounds(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        int colW = 155, gap = 10;
        int x1 = this.width / 2 - colW - gap / 2, x2 = this.width / 2 + gap / 2;
        int y0 = 34, row = 23;

        // ----- Colonne de gauche : repère et carnet -----
        int y = y0;
        button(x1, y, colW, () -> L.t("settings.duration") + " : " + (s.markerSeconds == 0 ? L.t("settings.until_arrival")
                : s.markerSeconds < 60 ? s.markerSeconds + " s" : s.markerSeconds / 60 + " min"),
                () -> s.markerSeconds = step(DURATIONS, s.markerSeconds, 1));
        y += row;
        button(x1, y, colW, () -> L.t("settings.arrive") + " : " + s.arriveDistance + " bl",
                () -> s.arriveDistance = s.arriveDistance >= 30 ? 1 : s.arriveDistance + 1);
        y += row;
        button(x1, y, colW, () -> L.t("settings.beam") + " : " + yesNo(s.beam), () -> s.beam = !s.beam);
        y += row;
        button(x1, y, colW, () -> L.t("settings.icon") + " : " + yesNo(s.icon), () -> s.icon = !s.icon);
        y += row;
        button(x1, y, colW, () -> L.t("settings.auto_dead") + " : " + yesNo(s.autoArchiveDead), () -> s.autoArchiveDead = !s.autoArchiveDead);
        y += row;
        button(x1, y, colW, () -> L.t("settings.animation") + " : " + yesNo(s.pageAnimation), () -> s.pageAnimation = !s.pageAnimation);
        y += row;
        button(x1, y, colW, () -> L.t("settings.auto_record") + " : " + yesNo(s.autoRecord), () -> s.autoRecord = !s.autoRecord);
        y += row;
        button(x1, y, colW, () -> L.t("settings.auto_remount") + " : " + yesNo(s.autoRemount), () -> s.autoRemount = !s.autoRemount);

        // ----- Colonne de droite : affichage et score -----
        y = y0;
        int small = 20;
        this.addRenderableWidget(Button.builder(Component.literal("−"), b -> {
            s.shinyThreshold = Math.max(1, s.shinyThreshold - 1);
            Settings.save();
            this.rebuildWidgets();
        }).bounds(x2, y, small, 20).build());
        button(x2 + small + 2, y, colW - 2 * small - 4, () -> L.t("settings.shiny") + " " + s.shinyThreshold + " %",
                () -> s.shinyThreshold = Math.min(100, s.shinyThreshold + 5));
        this.addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            s.shinyThreshold = Math.min(100, s.shinyThreshold + 1);
            Settings.save();
            this.rebuildWidgets();
        }).bounds(x2 + colW - small, y, small, 20).build());
        y += row;
        button(x2, y, colW, () -> L.t("settings.shiny_anim") + " : " + yesNo(s.shinyAnimation), () -> s.shinyAnimation = !s.shinyAnimation);
        y += row;
        button(x2, y, colW, () -> L.t("panel." + s.infoPanel.toLowerCase()), () -> {
            String[] all = InventoryPanel.PLACES;
            int i = 0;
            for (int k = 0; k < all.length; k++) if (all[k].equals(s.infoPanel)) i = k;
            s.infoPanel = all[(i + 1) % all.length];
        });
        y += row;
        button(x2, y, colW, () -> L.t("settings.fixed_page") + " : " + yesNo(s.fixedPage), () -> s.fixedPage = !s.fixedPage);
        y += row;
        if (s.fixedPage) {
            button(x2, y, colW, () -> "→ " + BookScreen.sectionName(BookScreen.startSection()), () -> {
                BookScreen.Section[] all = BookScreen.START_PAGES;
                int i = 0;
                for (int k = 0; k < all.length; k++) if (all[k].name().equals(s.fixedSection)) i = k;
                s.fixedSection = all[(i + 1) % all.length].name();
            });
        }
        y += row;
        int third = (colW - 4) / 3;
        button(x2, y, third, () -> (s.scoreSpeed ? "✔ " : "✖ ") + L.t("stat.speed"), () -> { s.scoreSpeed = !s.scoreSpeed; Notebook.invalidate(); });
        button(x2 + third + 2, y, third, () -> (s.scoreJump ? "✔ " : "✖ ") + L.t("stat.jump"), () -> { s.scoreJump = !s.scoreJump; Notebook.invalidate(); });
        button(x2 + 2 * (third + 2), y, third, () -> (s.scoreHealth ? "✔ " : "✖ ") + L.t("stat.hearts"), () -> { s.scoreHealth = !s.scoreHealth; Notebook.invalidate(); });
        y += row;
        // les touches (J et K) : on ouvre l'écran des touches de Minecraft
        Screen keys = keyBindsScreen();
        if (keys != null) {
            this.addRenderableWidget(Button.builder(Component.literal(L.t("settings.keys")),
                    b -> this.minecraft.gui.setScreen(keyBindsScreen())).bounds(x2, y, colW, 20).build());
        }
        y += row;
        this.addRenderableWidget(Button.builder(Component.literal(confirmReset ? L.t("settings.reset_confirm") : L.t("settings.reset")), b -> {
            if (!confirmReset) {
                confirmReset = true;
            } else {
                confirmReset = false;
                Settings.reset();
            }
            this.rebuildWidgets();
        }).bounds(x2, y, colW, 20).build());

        // Terminé
        this.addRenderableWidget(Button.builder(Component.literal(I18n.get("gui.done")), b -> this.onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    /** L'écran « Commandes » de Minecraft (cherché par son nom, qui change selon les versions). */
    private Screen keyBindsScreen() {
        String[] names = {"net.minecraft.client.gui.screens.options.controls.KeyBindsScreen",
                "net.minecraft.client.gui.screens.controls.KeyBindsScreen"};
        for (String n : names) {
            try {
                Class<?> c = Class.forName(n);
                for (var ctor : c.getConstructors()) {
                    Class<?>[] p = ctor.getParameterTypes();
                    if (p.length == 2 && p[0] == Screen.class && p[1].isInstance(this.minecraft.options)) {
                        return (Screen) ctor.newInstance(this, this.minecraft.options);
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        String title = L.t("title") + " — " + L.t("tab.settings");
        g.text(this.font, title, (this.width - this.font.width(title)) / 2, 14, 0xFFFFFFFF, true);
    }

    @Override
    public void onClose() {
        Settings.save();
        this.minecraft.gui.setScreen(parent);
    }
}
