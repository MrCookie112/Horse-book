package com.horsebook;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

/**
 * Option « Remonter tout seul » (désactivée par défaut) : pendant qu'on apprivoise un cheval sauvage,
 * s'il nous éjecte, on remonte dessus automatiquement (comme un clic droit, la main vide).
 * On ne remonte pas si on est descendu soi-même (touche s'accroupir), ni une fois le cheval apprivoisé.
 */
public final class AutoMount {

    private static AbstractHorse thrownBy;   // le cheval sauvage qui vient de nous éjecter
    private static AbstractHorse riding;     // le cheval sauvage qu'on monte en ce moment
    private static int wait = 0;             // petit délai avant de remonter (en ticks)
    private static Method interact;
    private static boolean lookedUp = false;

    private AutoMount() {}

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || !Settings.get().autoRemount) {
            thrownBy = null;
            riding = null;
            return;
        }
        var vehicle = mc.player.getVehicle();
        if (vehicle instanceof AbstractHorse h && !h.isTamed()) {
            riding = h;
            thrownBy = null;
            return;
        }
        if (riding != null && vehicle == null) {
            // on vient de tomber : éjecté, ou descendu volontairement ?
            boolean byChoice = mc.options.keyShift.isDown();
            if (!byChoice && !riding.isTamed() && riding.isAlive()) {
                thrownBy = riding;
                wait = 8;
            }
            riding = null;
        }
        if (thrownBy == null) return;
        if (!thrownBy.isAlive() || thrownBy.isTamed() || mc.player.distanceTo(thrownBy) > 4.5 || vehicle != null) {
            thrownBy = null;
            return;
        }
        if (--wait > 0) return;
        if (!mc.player.getMainHandItem().isEmpty()) return; // main vide, sinon on lui donnerait l'objet
        remount(mc, thrownBy);
        wait = 10; // si ça n'a pas marché, on réessaie un peu plus tard
    }

    /**
     * Fait comme un clic droit sur le cheval. Le nom et les paramètres de la méthode de Minecraft changent
     * d'une version à l'autre, alors on cherche une méthode « interact… » qui prend un joueur, une entité
     * et une main, et on lui donne ce qu'elle demande (y compris le « point visé » sur le cheval).
     */
    private static void remount(Minecraft mc, AbstractHorse h) {
        try {
            if (!lookedUp) {
                lookedUp = true;
                Method best = null;
                for (Method m : mc.gameMode.getClass().getMethods()) {
                    if (!m.getName().startsWith("interact")) continue;
                    boolean hasHand = false, hasEntity = false;
                    for (Class<?> p : m.getParameterTypes()) {
                        if (p == InteractionHand.class) hasHand = true;
                        if (net.minecraft.world.entity.Entity.class.isAssignableFrom(p)
                                && !net.minecraft.world.entity.player.Player.class.isAssignableFrom(p)) hasEntity = true;
                    }
                    if (!hasHand || !hasEntity) continue;
                    // on préfère « interact » (monter dessus) à « interactAt » (clic sur un point précis)
                    if (best == null || m.getName().equals("interact")) best = m;
                }
                interact = best;
            }
            if (interact == null) return;
            Class<?>[] types = interact.getParameterTypes();
            Object[] args = new Object[types.length];
            for (int i = 0; i < types.length; i++) {
                Class<?> t = types[i];
                if (t == InteractionHand.class) args[i] = InteractionHand.MAIN_HAND;
                else if (net.minecraft.world.entity.player.Player.class.isAssignableFrom(t)) args[i] = mc.player;
                else if (net.minecraft.world.entity.Entity.class.isAssignableFrom(t)) args[i] = h;
                else if (t.getSimpleName().equals("EntityHitResult")) args[i] = t.getConstructor(net.minecraft.world.entity.Entity.class).newInstance(h);
                else if (t.getSimpleName().equals("Vec3")) args[i] = h.position();
                else if (t == boolean.class) args[i] = false;
                else return; // paramètre inconnu : on n'essaie pas
            }
            interact.invoke(mc.gameMode, args);
        } catch (Throwable t) {
            interact = null; // si Minecraft a changé, l'option ne fait simplement rien
        }
    }

}
