package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

/** Archiver une monture : vendue, donnée, morte, perdue, relâchée… avec une note (à qui ?). */
public class ArchiveDialogScreen extends BookScreen {

    private final HorseRecord horse;
    private String reason = "sold";
    private EditBox noteBox;

    public ArchiveDialogScreen(HorseRecord horse, Screen parent) {
        super(parent);
        this.horse = horse;
    }

    @Override
    protected Section section() {
        return Section.ARCHIVES;
    }

    @Override
    protected boolean isSubPage() {
        return true;
    }

    @Override
    protected void initPage() {
        String[] reasons = RecordListScreen.reasons();
        int half = (pageW - 4) / 2;
        for (int i = 0; i < reasons.length; i++) {
            String r = reasons[i];
            int x = rightX + (i % 2) * (half + 4);
            int y = top + 20 + (i / 2) * 18;
            toggle(x, y, half, 15, () -> L.t("reason." + r), () -> reason.equals(r), () -> reason = r);
        }
        String old = noteBox == null ? "" : noteBox.getValue();
        noteBox = field(rightX, top + 92, pageW, old, 60);

        button(rightX, bottom - 18, half, 15, L.t("btn.archive"), () -> {
            // le tampon tombe sur le dessin de la monture, page encore ouverte
            startEffect(FX_ARCHIVE, horse, leftX, top + 14, pageW, 72);
            horse.archive(reason, noteBox.getValue().trim());
            if (Locator.isTracking(horse)) Locator.stop();
            Notebook.markDirty();
            Notebook.save();
            closeAfterEffect(() -> this.minecraft.gui.setScreen(parent));
        });
        button(rightX + half + 4, bottom - 18, half, 15, L.t("btn.cancel"), this::onClose);
    }

    @Override
    protected void drawPage(GuiGraphicsExtractor g, int mx, int my) {
        title(g, L.t("archive.dialog_title"), leftX, top, pageW);
        HorsePixelArt.drawRecord(g, leftX + (pageW - 48) / 2, top + 22, 3, horse);
        centered(g, fit(horse.displayName(), pageW), leftX + pageW / 2, top + 64, INK);
        centered(g, fit(horse.kindName(), pageW), leftX + pageW / 2, top + 75, INK_LIGHT);
        paragraph(g, L.t("archive.explain"), leftX, top + 96, pageW, INK_LIGHT, 10);

        title(g, L.t("archive.reason"), rightX, top, pageW);
        text(g, fit(L.t("archive.note_label"), pageW), rightX, top + 80, INK_LIGHT);
    }
}
