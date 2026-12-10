package com.horsebook;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;

/**
 * Suit les montures enregistrées (100 % côté client).
 * Position mise à jour : dès qu'elles sont à portée de vue (toutes les 10 ticks),
 * et immédiatement quand tu descends de leur dos.
 * Si une monture enregistrée meurt sous tes yeux, elle est archivée « Morte ».
 */
public final class Tracker {

    private Tracker() {}

    /** Montures actuellement chargées autour du joueur, par UUID. */
    public static final Map<String, AbstractHorse> LOADED = new HashMap<>();

    private static AbstractHorse lastVehicle;
    private static int ticks;

    // Statistiques
    private static double lastRideX, lastRideZ;
    private static final Map<String, Boolean> TAMED_STATE = new HashMap<>();
    private static final Set<String> SEEN = new HashSet<>();
    private static final Set<String> DEATH_COUNTED = new HashSet<>();
    private static int settledTicks = 0;
    private static double lastPX, lastPZ;

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            LOADED.clear();
            lastVehicle = null;
            return;
        }
        Notebook.ensureLoaded(mc);
        Notebook nb = Notebook.get();
        if (nb == null) return;

        Entity v = mc.player.getVehicle();
        AbstractHorse now = v instanceof AbstractHorse h ? h : null;
        if (lastVehicle != null && lastVehicle != now) update(mc, nb, lastVehicle);

        // Distance parcourue à dos de monture
        if (now != null && now == lastVehicle) {
            double dx = now.getX() - lastRideX, dz = now.getZ() - lastRideZ;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 2.0) {              // ignore les téléportations
                nb.stats.ridden += d;
                HorseRecord r = nb.find(now.getUUID().toString());
                if (r != null) r.ridden += d;
                if (d > 0) Notebook.markDirty();
            }
        }
        if (now != null) {
            lastRideX = now.getX();
            lastRideZ = now.getZ();
        }
        lastVehicle = now;

        // Le joueur est-il « installé » quelque part ? (pour distinguer une naissance d'un chargement de zone)
        double mdx = mc.player.getX() - lastPX, mdz = mc.player.getZ() - lastPZ;
        settledTicks = mdx * mdx + mdz * mdz > 64 ? 0 : settledTicks + 1;
        lastPX = mc.player.getX();
        lastPZ = mc.player.getZ();

        ticks++;
        if (ticks % 10 == 0) {
            LOADED.clear();
            double range = Math.max(64, mc.options.getEffectiveRenderDistance() * 16);
            for (AbstractHorse h : mc.level.getEntitiesOfClass(AbstractHorse.class, mc.player.getBoundingBox().inflate(range))) {
                String id = h.getUUID().toString();
                HorseRecord r = nb.find(id);
                statsFor(mc, nb, h, id);
                if (h.isDeadOrDying()) {
                    if (r != null && !r.archived && Settings.get().autoArchiveDead) {
                        r.archive("dead", "");
                        Notebook.markDirty();
                        Notebook.save();
                        if (Locator.isTracking(r)) Locator.stop();
                        say(mc, "§c" + L.t("msg.died", r.displayName()));
                    }
                    continue;
                }
                LOADED.put(id, h);
                update(mc, nb, h);
            }
        }
        if (ticks % 600 == 0) Notebook.saveIfDirty();
    }

    /** Adoptions, naissances et morts observées près du joueur. */
    private static void statsFor(Minecraft mc, Notebook nb, AbstractHorse h, String id) {
        double dist = mc.player.distanceTo(h);
        // Naissance : un bébé qui apparaît tout près alors que le joueur ne bouge pas de zone
        if (SEEN.add(id) && h.isBaby() && dist < 16 && settledTicks > 200) {
            nb.stats.born++;
            Notebook.markDirty();
            autoRecord(mc, nb, h, "msg.auto_foal");
        }
        // Adoption : la monture devient apprivoisée pendant que le joueur est dessus
        boolean tamed = h.isTamed();
        Boolean before = TAMED_STATE.put(id, tamed);
        if (before != null && !before && tamed && mc.player.getVehicle() == h) {
            nb.stats.tamed++;
            Notebook.markDirty();
            autoRecord(mc, nb, h, "msg.auto_tamed");
        }
        // Mort près du joueur (même tuée par une machine)
        if (h.isDeadOrDying() && dist < 48 && DEATH_COUNTED.add(id)) {
            nb.stats.died++;
            Notebook.markDirty();
        }
    }

    /** Option « noter tout seul » : ajoute la monture au carnet (si elle n'y est pas déjà) et le dit dans le chat. */
    private static void autoRecord(Minecraft mc, Notebook nb, AbstractHorse h, String msgKey) {
        if (!Settings.get().autoRecord || h.isDeadOrDying() || nb.find(h.getUUID().toString()) != null) return;
        HorseRecord r = register(mc, nb, h);
        say(mc, "§a" + L.t(msgKey, r.displayName()));
    }

    /** À la déconnexion : on oublie ce qu'on a vu pendant la partie. */
    public static void resetSession() {
        TAMED_STATE.clear();
        SEEN.clear();
        DEATH_COUNTED.clear();
        settledTicks = 0;
        lastVehicle = null;
    }

    private static void say(Minecraft mc, String text) {
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal(text));
    }

    private static void update(Minecraft mc, Notebook nb, AbstractHorse h) {
        HorseRecord r = nb.find(h.getUUID().toString());
        if (r == null || mc.level == null) return;
        r.hasPos = true;
        r.x = h.getX();
        r.y = h.getY();
        r.z = h.getZ();
        r.dim = mc.level.dimension().identifier().toString();
        r.lastSeen = System.currentTimeMillis();
        r.leashed = h.isLeashed();
        syncName(r, h);
        Notebook.markDirty();
    }

    /**
     * Nom en jeu (étiquette) : il est repris dans le carnet à l'enregistrement, puis suivi s'il change.
     * Si on a écrit un autre nom à la main dans le carnet, on n'y touche pas.
     */
    private static void syncName(HorseRecord r, AbstractHorse h) {
        if (!h.hasCustomName()) return;
        String n = h.getCustomName().getString();
        if (n.equals(r.gameName)) return;
        if (r.name == null || r.name.isBlank() || r.name.equals(r.gameName)) r.name = n;
        r.gameName = n;
    }

    /** Fiche de la monture, remplie depuis le jeu mais PAS ajoutée au carnet (aperçu). */
    public static HorseRecord preview(Minecraft mc, AbstractHorse h) {
        HorseRecord r = new HorseRecord();
        r.id = h.getUUID().toString();
        r.addedAt = System.currentTimeMillis();
        r.species = HorseInfo.speciesId(h);
        if (h instanceof Horse horse) {
            r.color = horse.getVariant().ordinal();
            r.marking = horse.getMarkings().ordinal();
        }
        if (h instanceof Llama llama) {
            r.variant = llama.getVariant().ordinal();
            r.strength = llama.getStrength();
            if (HorseInfo.isTraderLlama(h)) r.rug = true;
        }
        r.speed = HorseInfo.readSpeed(h);
        r.jump = HorseInfo.readJump(h);
        r.hearts = HorseInfo.readHearts(h);
        if (h.hasCustomName()) {
            r.gameName = h.getCustomName().getString();
            r.name = r.gameName;
        }
        if (mc.level != null) {
            r.hasPos = true;
            r.x = h.getX();
            r.y = h.getY();
            r.z = h.getZ();
            r.dim = mc.level.dimension().identifier().toString();
            r.lastSeen = System.currentTimeMillis();
        }
        return r;
    }

    /** Enregistre (ou met à jour) la monture donnée et renvoie sa fiche. */
    public static HorseRecord register(Minecraft mc, Notebook nb, AbstractHorse h) {
        String id = h.getUUID().toString();
        HorseRecord r = nb.find(id);
        boolean created = r == null;
        if (r == null) {
            r = new HorseRecord();
            r.id = id;
            r.addedAt = System.currentTimeMillis();
            nb.horses.add(r);
        }
        r.species = HorseInfo.speciesId(h);
        if (h instanceof Horse horse) {
            r.color = horse.getVariant().ordinal();
            r.marking = horse.getMarkings().ordinal();
        }
        if (h instanceof Llama llama) {
            r.variant = llama.getVariant().ordinal();
            r.strength = llama.getStrength();
            if (HorseInfo.isTraderLlama(h)) r.rug = true;
        }
        r.speed = HorseInfo.readSpeed(h);
        r.jump = HorseInfo.readJump(h);
        r.hearts = HorseInfo.readHearts(h);
        syncName(r, h);
        if (r.archived) r.restore();
        // nouveau cheval à la 1re ou 2e place de sa robe : la carte de la Collection reprend le badge « Nouveau ! »
        if (created && r.isHorse() && nb.seenCoats != null && nb.rank(r) > 0) {
            nb.seenCoats.remove(Integer.valueOf(r.coat()));
        }
        // pareil pour les autres montures (chaque couleur de lama a sa case)
        if (created && !r.isHorse() && nb.seenOthers != null && nb.rank(r) > 0) {
            nb.seenOthers.remove(Integer.valueOf(HorseInfo.slotOf(r)));
        }
        LOADED.put(id, h);
        update(mc, nb, h);
        Notebook.save();
        return r;
    }

    /** Touche K / bouton Carnet : enregistre la monture visée et ouvre sa fiche. */
    public static void registerTarget(Minecraft mc, Screen parent) {
        if (mc.player == null) return;
        Notebook nb = Notebook.get();
        AbstractHorse h = HorseInfo.targetHorse(mc);
        if (nb == null || h == null) {
            say(mc, "§e" + L.t("msg.no_horse"));
            return;
        }
        boolean isNew = nb.find(h.getUUID().toString()) == null;
        HorseRecord r = register(mc, nb, h);
        mc.gui.setScreen(new HorseScreen(r, parent, isNew));
    }

    public static String newManualId() {
        return "manuel-" + UUID.randomUUID();
    }
}
