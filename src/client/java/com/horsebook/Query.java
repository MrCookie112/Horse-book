package com.horsebook;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.animal.equine.AbstractHorse;

/** Recherche, filtres et tri communs à la liste, aux archives et au choix des parents. */
public class Query {

    public enum Sort { NEAREST, SCORE, SPEED, JUMP, HEARTS, NAME, RECENT }

    public String text = "";
    public Sort sort = Sort.SCORE;
    public int color = -1;      // -1 = toutes
    public int marking = -1;    // -1 = toutes
    public int species = -1;    // -1 = toutes, 0 = chevaux, 1.. = HorseInfo.OTHER_SPECIES
    public boolean favOnly = false;

    private final Sort defaultSort;

    public Query(Sort sort) {
        this.sort = sort;
        this.defaultSort = sort;
    }

    /** Remet tous les filtres à zéro. */
    public void reset() {
        text = "";
        sort = defaultSort;
        color = -1;
        marking = -1;
        species = -1;
        favOnly = false;
    }

    public boolean isFiltered() {
        return !text.isEmpty() || sort != defaultSort || color >= 0 || marking >= 0 || species >= 0 || favOnly;
    }

    /** Les filtres de robe n'ont de sens que pour « toutes espèces » ou « chevaux ». */
    public boolean coatFiltersUseful() {
        return species <= 0;
    }

    /** Filtre « lamas » choisi : on peut alors trier par couleur de lama (color = 0 à 3). */
    public boolean llamaFilter() {
        return species > 0 && HorseInfo.isLlama(speciesFilterId(species));
    }

    public static String speciesFilterId(int i) {
        return i == 0 ? HorseInfo.HORSE : HorseInfo.OTHER_SPECIES[i - 1];
    }

    public static int speciesFilterCount() {
        return HorseInfo.OTHER_SPECIES.length + 1;
    }


    /** Distance au joueur, ou Double.MAX_VALUE si inconnue / autre dimension. */
    public static double distance(HorseRecord r, Minecraft mc) {
        if (mc.player == null || mc.level == null) return Double.MAX_VALUE;
        AbstractHorse live = Tracker.LOADED.get(r.id);
        if (live != null && !live.isRemoved()) return mc.player.position().distanceTo(live.position());
        if (!r.hasPos || !mc.level.dimension().identifier().toString().equals(r.dim)) return Double.MAX_VALUE;
        double dx = r.x - mc.player.getX(), dy = r.y - mc.player.getY(), dz = r.z - mc.player.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private boolean matches(HorseRecord r) {
        if (favOnly && !r.favorite) return false;
        if (species >= 0 && !speciesFilterId(species).equals(r.species == null ? HorseInfo.HORSE : r.species)) return false;
        if (llamaFilter()) {
            if (color >= 0 && r.variant != color) return false;   // couleur du lama
        } else {
            if ((color >= 0 || marking >= 0) && !r.isHorse()) return false;
            if (color >= 0 && r.color != color) return false;
        }
        if (marking >= 0 && r.marking != marking) return false;
        String t = text.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return true;
        String hay = (r.displayName() + " " + r.kindName() + " " + r.notes + " " + r.archiveNote).toLowerCase(Locale.ROOT);
        for (String word : t.split("\\s+")) if (!hay.contains(word)) return false;
        return true;
    }

    public List<HorseRecord> apply(List<HorseRecord> source, Minecraft mc) {
        List<HorseRecord> out = new ArrayList<>();
        for (HorseRecord r : source) if (matches(r)) out.add(r);

        // distance et score calculés une seule fois par cheval (pas à chaque comparaison du tri)
        java.util.Map<HorseRecord, Double> key = new java.util.IdentityHashMap<>();
        if (sort == Sort.NEAREST) for (HorseRecord r : out) key.put(r, distance(r, mc));
        if (sort == Sort.SCORE) for (HorseRecord r : out) key.put(r, r.score());
        Comparator<HorseRecord> cmp = switch (sort) {
            case NEAREST -> Comparator.comparingDouble((HorseRecord r) -> key.get(r));
            case SCORE -> Comparator.comparingDouble((HorseRecord r) -> key.get(r)).reversed();
            case SPEED -> Comparator.comparingDouble((HorseRecord r) -> r.speed).reversed();
            case JUMP -> Comparator.comparingDouble((HorseRecord r) -> r.jump).reversed();
            case HEARTS -> Comparator.comparingDouble((HorseRecord r) -> r.hearts).reversed();
            case NAME -> Comparator.comparing((HorseRecord r) -> r.displayName().toLowerCase(Locale.ROOT));
            case RECENT -> Comparator.comparingLong((HorseRecord r) -> Math.max(r.lastSeen, r.archivedAt)).reversed();
        };
        // Les favoris restent toujours en haut
        out.sort(Comparator.comparing((HorseRecord r) -> !r.favorite).thenComparing(cmp));
        return out;
    }
}
