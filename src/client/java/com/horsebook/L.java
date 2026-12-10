package com.horsebook;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/** Traductions : tous les textes viennent de lang/fr_fr.json et lang/en_us.json. */
public final class L {

    private L() {}

    public static String t(String key, Object... args) {
        return I18n.get("horse-book." + key, args);
    }

    public static Component c(String key, Object... args) {
        return Component.literal(t(key, args));
    }
}
