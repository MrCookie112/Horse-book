package com.horsebook;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

/** Robes, espèces, conversions de stats et score. */
public final class HorseInfo {

    private HorseInfo() {}

    public static final int COLOR_COUNT = 7;   // ordre de l'enum Variant
    public static final int MARKING_COUNT = 5; // ordre de l'enum Markings
    public static final int TOTAL = COLOR_COUNT * MARKING_COUNT;

    public static final String HORSE = "minecraft:horse";
    /** Les autres montures suivies par le carnet. */
    public static final String[] OTHER_SPECIES = {
            "minecraft:donkey", "minecraft:mule", "minecraft:skeleton_horse", "minecraft:zombie_horse",
            "minecraft:llama", "minecraft:camel", "minecraft:camel_husk"};

    // Plages vanilla des attributs d'un cheval
    public static final double SPEED_MUL = 42.16;
    public static final double SPEED_ATTR_MIN = 0.1125, SPEED_ATTR_MAX = 0.3375;
    public static final double JUMP_ATTR_MIN = 0.4, JUMP_ATTR_MAX = 1.0;
    public static final double HEALTH_MIN = 15, HEALTH_MAX = 30;

    public static final double SPEED_MIN = SPEED_ATTR_MIN * SPEED_MUL, SPEED_MAX = SPEED_ATTR_MAX * SPEED_MUL;
    public static final double JUMP_MIN = jumpBlocks(JUMP_ATTR_MIN), JUMP_MAX = jumpBlocks(JUMP_ATTR_MAX);
    public static final double HEARTS_MIN = HEALTH_MIN / 2, HEARTS_MAX = HEALTH_MAX / 2;

    // ---------- robes ----------

    public static int index(int color, int marking) { return color * MARKING_COUNT + marking; }
    public static int colorOf(int index) { return index / MARKING_COUNT; }
    public static int markingOf(int index) { return index % MARKING_COUNT; }

    public static String colorName(int color) { return L.t("color." + color); }
    public static String markingShort(int marking) { return L.t("marking.short." + marking); }

    /** Nom complet d'une marque, avec une majuscule (« Taches blanches », « Sans marques »). */
    public static String markingLong(int marking) {
        String s = marking == 0 ? L.t("marking.none_long") : L.t("marking." + marking);
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Nom complet d'une robe, ex. « Alezan pie ». */
    public static String name(int index) {
        int m = markingOf(index);
        String c = colorName(colorOf(index));
        return m == 0 ? L.t("coat.plain", c) : L.t("coat.full", c, L.t("marking." + m));
    }

    // ---------- espèces ----------

    /** Identifiant de l'espèce ; le lama de marchand est rangé avec le lama. */
    public static String speciesId(AbstractHorse h) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(h.getType()).toString();
        return "minecraft:trader_llama".equals(id) ? "minecraft:llama" : id;
    }

    public static boolean isTraderLlama(AbstractHorse h) {
        return "minecraft:trader_llama".equals(BuiltInRegistries.ENTITY_TYPE.getKey(h.getType()).toString());
    }

    public static boolean isHorse(String species) {
        return species == null || species.isEmpty() || species.equals(HORSE);
    }

    public static boolean isLlama(String species) {
        return species != null && species.endsWith("llama");
    }

    public static boolean isCamel(String species) {
        return species != null && species.contains("camel");
    }

    public static final int STAT_SPEED = 0, STAT_JUMP = 1, STAT_HEALTH = 2;

    // ---------- Les 10 cases de « Autres montures » ----------
    // ligne 1 : les 4 lamas ; ligne 2 : âne + mule ; ligne 3 : squelette + zombie ; ligne 4 : chameau + chameau momifié
    public static final String[] SLOT_SPECIES = {
            "minecraft:llama", "minecraft:llama", "minecraft:llama", "minecraft:llama",
            "minecraft:donkey", "minecraft:mule", "minecraft:skeleton_horse", "minecraft:zombie_horse",
            "minecraft:camel", "minecraft:camel_husk"};
    public static final int SLOTS = SLOT_SPECIES.length;

    /** Couleur du lama de la case (0-3), -1 pour les autres espèces. */
    public static int slotVariant(int slot) {
        return slot < 4 ? slot : -1;
    }

    /** Nom de la case : « Lama Crème », « Âne »… */
    public static String slotName(int slot) {
        String n = speciesName(SLOT_SPECIES[slot]);
        return slot < 4 ? n + " " + llamaColor(slot) : n;
    }

    /** Case d'une monture (-1 si c'est un cheval ou une espèce inconnue). */
    public static int slotOf(HorseRecord r) {
        if (r == null || r.species == null) return -1;
        String sp = "minecraft:trader_llama".equals(r.species) ? "minecraft:llama" : r.species;
        if (isLlama(sp)) return r.variant >= 0 && r.variant < 4 ? r.variant : -1;
        for (int i = 4; i < SLOTS; i++) if (SLOT_SPECIES[i].equals(sp)) return i;
        return -1;
    }

    /**
     * Score sur les seules stats qui changent d'un animal à l'autre (pour le « brillant » des autres montures).
     * S'il ne reste aucune stat (chameaux : tout est fixe), le score vaut 100.
     */
    public static double variableScore(HorseRecord r) {
        Settings set = Settings.get();
        boolean any = set.scoreSpeed || set.scoreJump || set.scoreHealth;
        boolean useS = (!any || set.scoreSpeed) && !isFixed(r.species, STAT_SPEED);
        boolean useJ = (!any || set.scoreJump) && hasJump(r.species) && !isFixed(r.species, STAT_JUMP);
        boolean useH = (!any || set.scoreHealth) && !isFixed(r.species, STAT_HEALTH);
        double sum = 0;
        int n = 0;
        if (useS) { sum += pct(r.speed, SPEED_MIN, SPEED_MAX); n++; }
        if (useJ) { sum += pct(r.jump, JUMP_MIN, JUMP_MAX); n++; }
        if (useH) { sum += pct(r.hearts, HEARTS_MIN, HEARTS_MAX); n++; }
        return n == 0 ? 100.0 : sum / n * 100.0;
    }

    /**
     * Vrai si cette stat est la même pour toutes les montures de l'espèce (elle ne dépend pas du hasard) :
     * âne et mule → vitesse et saut ; cheval squelette et zombie → vie et vitesse ; lama → vitesse ;
     * chameaux → tout.
     */
    public static boolean isFixed(String species, int stat) {
        if (species == null || isHorse(species)) return false;
        String s = species.replace("minecraft:", "");
        return switch (s) {
            case "donkey", "mule" -> stat == STAT_SPEED || stat == STAT_JUMP;
            case "skeleton_horse", "zombie_horse" -> stat == STAT_SPEED || stat == STAT_HEALTH;
            case "llama", "trader_llama" -> stat == STAT_SPEED;
            case "camel", "camel_husk" -> true;
            default -> false;
        };
    }

    /** Vrai si toutes les stats comptées dans le score sont fixes : le score aussi est alors fixe (toujours 100 %). */
    public static boolean scoreFixed(String species) {
        if (species == null || isHorse(species)) return false;
        Settings set = Settings.get();
        boolean useS = set.scoreSpeed, useJ = set.scoreJump && hasJump(species), useH = set.scoreHealth;
        if (!useS && !useJ && !useH) { useS = true; useJ = hasJump(species); useH = true; }
        if (!useS && !useJ && !useH) useH = true;
        return (!useS || isFixed(species, STAT_SPEED)) && (!useJ || isFixed(species, STAT_JUMP))
                && (!useH || isFixed(species, STAT_HEALTH));
    }

    public static boolean hasJump(String species) {
        return !isLlama(species) && !isCamel(species);
    }

    /** Nom traduit de l'espèce (utilise les noms du jeu). */
    public static String speciesName(String species) {
        String id = isHorse(species) ? HORSE : species;
        int i = id.indexOf(':');
        return I18n.get("entity." + id.substring(0, i) + "." + id.substring(i + 1));
    }

    public static String llamaColor(int variant) {
        return variant < 0 ? "" : L.t("llama." + variant);
    }

    // ---------- cible ----------

    /** La monture montée, sinon celle sous le viseur. */
    public static AbstractHorse targetHorse(Minecraft mc) {
        if (mc.player == null) return null;
        if (mc.player.getVehicle() instanceof AbstractHorse h) return h;
        if (mc.crosshairPickEntity instanceof AbstractHorse h) return h;
        return null;
    }

    public static double readSpeed(AbstractHorse h) { return h.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * SPEED_MUL; }
    public static double readJump(AbstractHorse h) { return jumpBlocks(h.getAttributeBaseValue(Attributes.JUMP_STRENGTH)); }
    public static double readHearts(AbstractHorse h) { return h.getAttributeBaseValue(Attributes.MAX_HEALTH) / 2.0; }

    // ---------- calculs ----------

    /** Force de saut -> hauteur en blocs (formule de la communauté). */
    public static double jumpBlocks(double j) {
        return -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367;
    }

    /** Hauteur en blocs -> force de saut (inverse par dichotomie). */
    public static double jumpAttr(double blocks) {
        double lo = 0.2, hi = 1.3;
        for (int i = 0; i < 50; i++) {
            double mid = (lo + hi) / 2;
            if (jumpBlocks(mid) < blocks) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2;
    }

    private static double pct(double v, double min, double max) {
        return Math.max(0, Math.min(1, (v - min) / (max - min)));
    }

    /** Stats prises en compte (Paramètres) : celles qu'on n'a pas cochées ne sont plus affichées non plus. */
    public static boolean useSpeed() { return anyUsed() ? Settings.get().scoreSpeed : true; }
    public static boolean useJump() { return anyUsed() ? Settings.get().scoreJump : true; }
    public static boolean useHealth() { return anyUsed() ? Settings.get().scoreHealth : true; }
    private static boolean anyUsed() {
        Settings s = Settings.get();
        return s.scoreSpeed || s.scoreJump || s.scoreHealth;
    }

    /** Score global 0-100 : moyenne des stats en % du maximum possible pour un cheval. */
    public static double score(String species, double speed, double jump, double hearts) {
        Settings set = Settings.get();
        boolean useS = set.scoreSpeed, useJ = set.scoreJump && hasJump(species), useH = set.scoreHealth;
        if (!useS && !useJ && !useH) { // rien de coché : on compte tout
            useS = true;
            useJ = hasJump(species);
            useH = true;
        }
        double sum = 0;
        int n = 0;
        // les vraies valeurs, comparées au meilleur cheval possible (même pour une stat fixe) : ainsi on peut
        // comparer toutes les espèces entre elles (un cheval squelette ne passe pas devant un très bon cheval)
        if (useS) { sum += pct(speed, SPEED_MIN, SPEED_MAX); n++; }
        if (useJ) { sum += pct(jump, JUMP_MIN, JUMP_MAX); n++; }
        if (useH) { sum += pct(hearts, HEARTS_MIN, HEARTS_MAX); n++; }
        if (n == 0) { sum = pct(hearts, HEARTS_MIN, HEARTS_MAX); n = 1; } // seulement le saut, pour une monture qui ne saute pas
        return sum / n * 100.0;
    }

    public static double score(double speed, double jump, double hearts) {
        return score(HORSE, speed, jump, hearts);
    }

    public static String fmt(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    public static String fmt1(double v) { return String.format(Locale.ROOT, "%.1f", v); }
    public static String pctText(double v) { return String.format(Locale.ROOT, "%.0f %%", v); }

    public static String distText(double d) {
        if (d == Double.MAX_VALUE) return "?";
        return d < 1000 ? (int) d + " m" : String.format(Locale.ROOT, "%.1f km", d / 1000);
    }

    // Couleurs RGB des dessins pixel
    public static final int[] COAT_RGB = {0xEDEDED, 0xD8B98A, 0xB0602A, 0x7A4A28, 0x2B2B2B, 0x8C8C8C, 0x4A2E1B};
    public static final int[] MANE_RGB = {0xBDBDBD, 0x9C7A4E, 0x6E3516, 0x2A1A10, 0x111111, 0x4F4F4F, 0x1E120A};
    public static final int[] LLAMA_RGB = {0xE5D3B3, 0xF0F0F0, 0x8A5A3B, 0x9A9A9A};
}
