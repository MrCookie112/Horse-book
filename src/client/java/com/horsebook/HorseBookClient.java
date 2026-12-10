package com.horsebook;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * Horse Book — 100 % côté client, fonctionne sur un serveur vanilla.
 *  - J : ouvrir le carnet (à la dernière section ouverte)
 *  - K : noter la monture visée / montée
 */
public class HorseBookClient implements ClientModInitializer {

    public static final String MOD_ID = "horse-book";

    private static KeyMapping openKey;
    private static KeyMapping recordKey;

    @Override
    public void onInitializeClient() {
        Migration.run();
        Settings.load();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.horse-book.open", InputConstants.KEY_J, category));
        recordKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.horse-book.record", InputConstants.KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Tracker.tick(mc);
            Locator.tick(mc);
            AutoMount.tick(mc);
            Party.tickGlobal();
            while (openKey.consumeClick()) {
                Notebook nb = Notebook.get();
                if (nb == null) continue;
                Screen book = BookScreen.open(BookScreen.startSection());
                // à cheval : le livre s'ouvre directement sur la fiche de la monture (« Retour » mène au livre).
                // Si elle n'est pas encore notée, on voit juste sa fiche : rien n'est enregistré sans le bouton.
                if (mc.player != null && mc.player.getVehicle() instanceof AbstractHorse ridden) {
                    HorseRecord r = nb.find(ridden.getUUID().toString());
                    if (r != null) mc.gui.setScreen(new HorseScreen(r, book, false));
                    else mc.gui.setScreen(new HorseScreen(Tracker.preview(mc, ridden), book, false, ridden));
                } else {
                    mc.gui.setScreen(book);
                }
            }
            while (recordKey.consumeClick()) {
                Tracker.registerTarget(mc, null);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            Locator.stop();
            Notebook.unload();
            BookScreen.resetLastSection();
            Tracker.resetSession();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Notebook.unload());

        LevelRenderEvents.BEFORE_TRANSLUCENT_TERRAIN.register(Locator::renderBeam);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath(MOD_ID, "locator"), Locator::renderHud);
        // confettis de la fête quand le livre est fermé
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath(MOD_ID, "party"), Party::drawHud);

        // Petite fiche à côté de l'inventaire de la monture
        InventoryPanel.register();

    }
}
