package com.horsebook;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Compatibilité avec Mod Menu : le bouton « Configurer » de Horse Book dans la liste des mods
 * ouvre un écran de réglages classique : tous les paramètres + les touches (et revient à Mod Menu).
 * Si Mod Menu n'est pas installé, cette classe n'est simplement jamais utilisée.
 */
public class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return ConfigScreen::new; // écran de réglages normal de Minecraft (pas les pages du livre)
    }
}
