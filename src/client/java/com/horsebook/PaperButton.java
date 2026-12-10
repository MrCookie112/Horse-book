package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/**
 * Bouton du carnet : il ne dessine PAS la texture de pierre de Minecraft,
 * c'est la page qui choisit son apparence (papier, lien, coin replié, invisible…).
 */
public class PaperButton extends Button {

    public interface Painter {
        void paint(GuiGraphicsExtractor g, PaperButton b, int mouseX, int mouseY);
    }

    private final Painter painter;
    /** Dernière position de la souris : sert à savoir si on a cliqué à gauche ou à droite du bouton. */
    public int lastMouseX;
    public int lastMouseY;
    /** Pas de « clic » sonore (zones invisibles qui jouent leur propre son). */
    public boolean silent;
    /** Position exacte du dernier clic. */
    public double clickX, clickY;

    public PaperButton(int x, int y, int w, int h, OnPress onPress, Painter painter) {
        super(x, y, w, h, Component.empty(), onPress, DEFAULT_NARRATION);
        this.painter = painter;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        clickX = event.x();
        clickY = event.y();
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void playDownSound(SoundManager sounds) {
        if (!silent) super.playDownSound(sounds);
    }


    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        painter.paint(g, this, mouseX, mouseY);
    }
}
