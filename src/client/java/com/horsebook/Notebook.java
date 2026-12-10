package com.horsebook;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Le carnet d'un joueur sur un serveur (ou une sauvegarde solo).
 * Fichier : config/horse-book/notebooks/<joueur>__<serveur>.json
 */
public class Notebook {

    public List<HorseRecord> horses = new ArrayList<>();
    public Stats stats = new Stats();

    /** Statistiques de jeu (comptées par le client, près du joueur). */
    public static class Stats {
        public double ridden = 0;   // mètres parcourus à dos de monture
        public int tamed = 0;       // montures apprivoisées par le joueur
        public int born = 0;        // bébés nés près du joueur
        public int died = 0;        // montures mortes près du joueur (y compris tuées par une machine)
    }
    /** Robes déjà « vues » dans la Collection (les autres, possédées, ont le badge « Nouveau ! »). Null = ancien carnet. */
    public List<Integer> seenCoats = null;
    /** La collection complète a déjà été fêtée. */
    public boolean completeCelebrated = false;
    /** Fête « 2 chevaux de chaque robe » déjà jouée. */
    public boolean doubleCelebrated = false;
    /** Fête « toutes les cartes brillantes » déjà jouée. */
    public boolean shinyCelebrated = false;
    /** Fête « 1 de chaque autre monture » (les 4 couleurs de lama comptent à part) déjà jouée. */
    public boolean othersCelebrated = false;
    /** Fête « 2 de chaque autre monture » déjà jouée. */
    public boolean othersDoubleCelebrated = false;
    /** Fête « toutes les autres montures brillantes » déjà jouée. */
    public boolean othersShinyCelebrated = false;
    /** Cases des autres montures déjà « vues » (badge « Nouveau ! »). Null = ancien carnet. */
    public List<Integer> seenOthers = null;
    public String breedA = "";
    public String breedB = "";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Notebook current;
    private static String currentKey;
    private static String currentLabel = "";
    private static boolean dirty;

    /** Le carnet en cours, ou null si on n'est pas dans un monde. */
    public static Notebook get() {
        return current;
    }

    /** « Solo : Mon monde » ou « Serveur : play.exemple.fr ». */
    public static String label() {
        return currentLabel;
    }

    public static void markDirty() {
        dirty = true;
        version++;
    }

    /**
     * À appeler quand un cheval change (score, archivage…) : les listes rangées à l'avance seront refaites
     * à la prochaine lecture. markDirty() et save() le font déjà.
     */
    public static void invalidate() {
        version++;
    }

    // ---------- rangement à l'avance (rien de tout ça n'est enregistré dans le fichier : « transient ») ----------
    /** Numéro de version du carnet : il augmente à chaque changement. */
    private static long version = 0;
    private transient long cacheVersion = -1;
    private transient int cacheSize = -1;
    /** Chevaux non archivés rangés par groupe (robe, ou espèce + couleur de lama), du meilleur au moins bon. */
    private transient java.util.Map<String, List<HorseRecord>> byGroup;
    private transient java.util.Map<String, List<HorseRecord>> bySpecies;
    private transient java.util.Map<Integer, List<HorseRecord>> bySlot;
    /** Répertoire : numéro du cheval -> sa fiche. */
    private transient java.util.Map<String, HorseRecord> byId;
    private transient int byIdSize = -1;

    private static String groupKey(HorseRecord h) {
        return h.isHorse() ? "c" + h.coat() : h.species + "#" + h.variant;
    }

    /** Refait les listes rangées si le carnet a changé depuis la dernière fois (un seul passage + un tri). */
    private void ensureCache() {
        if (byGroup != null && cacheVersion == version && cacheSize == horses.size()) return;
        java.util.Map<HorseRecord, Double> score = new java.util.IdentityHashMap<>();
        List<HorseRecord> active = new ArrayList<>();
        for (HorseRecord h : horses) {
            if (h.archived) continue;
            active.add(h);
            score.put(h, h.score());   // chaque score n'est calculé qu'une fois
        }
        // tri stable : à score égal, le plus ancien dans le carnet reste devant (comme avant)
        active.sort(Comparator.comparingDouble((HorseRecord h) -> score.get(h)).reversed());
        java.util.Map<String, List<HorseRecord>> g = new java.util.HashMap<>();
        java.util.Map<String, List<HorseRecord>> sp = new java.util.HashMap<>();
        java.util.Map<Integer, List<HorseRecord>> sl = new java.util.HashMap<>();
        for (HorseRecord h : active) {
            g.computeIfAbsent(groupKey(h), k -> new ArrayList<>()).add(h);
            if (h.species != null) sp.computeIfAbsent(h.species, k -> new ArrayList<>()).add(h);
            int slot = HorseInfo.slotOf(h);
            if (slot >= 0) sl.computeIfAbsent(slot, k -> new ArrayList<>()).add(h);
        }
        byGroup = g;
        bySpecies = sp;
        bySlot = sl;
        cacheVersion = version;
        cacheSize = horses.size();
    }

    private static List<HorseRecord> readOnly(List<HorseRecord> l) {
        return l == null ? List.of() : java.util.Collections.unmodifiableList(l);
    }

    // ---------- chargement / sauvegarde ----------

    private static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("horse-book").resolve("notebooks");
    }

    private static String sanitize(String s) {
        return s.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static String computeKey(Minecraft mc) {
        if (mc.player == null) return null;
        String who = mc.player.getGameProfile().name();
        String where;
        IntegratedServer solo = mc.getSingleplayerServer();
        if (solo != null) {
            Path p = solo.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            String world = p.getFileName() == null ? "monde" : p.getFileName().toString();
            where = "solo_" + world;
            currentLabel = L.t("label.solo", world);
        } else {
            ServerData sd = mc.getCurrentServer();
            String ip = sd != null ? sd.ip : "inconnu";
            where = "serveur_" + ip;
            currentLabel = L.t("label.server", ip);
        }
        return sanitize(who + "__" + where);
    }

    /** Appelé à chaque tick : charge le bon carnet si on change de monde/serveur. */
    public static void ensureLoaded(Minecraft mc) {
        String key = computeKey(mc);
        if (key == null) return;
        if (key.equals(currentKey) && current != null) return;
        save();
        currentKey = key;
        current = new Notebook();
        try {
            Path f = folder().resolve(key + ".json");
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    Notebook n = GSON.fromJson(r, Notebook.class);
                    if (n != null) current = n;
                }
            }
        } catch (Exception e) {
            System.err.println("[Horse Book] Lecture impossible : " + e);
        }
        if (current.horses == null) current.horses = new ArrayList<>();
        current.horses.removeIf(h -> h == null || h.id == null);
        if (current.stats == null) current.stats = new Stats();
        for (HorseRecord h : current.horses) {
            if (h.species == null || h.species.isEmpty()) h.species = HorseInfo.HORSE;
            if ("minecraft:trader_llama".equals(h.species)) { // fusion avec le lama
                h.species = "minecraft:llama";
                h.rug = true;
            }
            if (h.name == null) h.name = "";
            if (h.notes == null) h.notes = "";
            if (h.archiveReason == null) h.archiveReason = "";
            if (h.archiveNote == null) h.archiveNote = "";
            if (h.dim == null) h.dim = "";
        }
        if (current.breedA == null) current.breedA = "";
        if (current.breedB == null) current.breedB = "";
        dirty = false;
    }

    public static void save() {
        if (current == null || currentKey == null) return;
        try {
            Path f = folder().resolve(currentKey + ".json");
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                GSON.toJson(current, w);
            }
            dirty = false;
            version++;
        } catch (Exception e) {
            System.err.println("[Horse Book] Sauvegarde impossible : " + e);
        }
    }

    public static void saveIfDirty() {
        if (dirty) save();
    }

    public static void unload() {
        save();
        current = null;
        currentKey = null;
    }

    // ---------- requêtes ----------

    public HorseRecord find(String id) {
        if (id == null || id.isEmpty()) return null;
        // le répertoire est refait quand un cheval est ajouté ou retiré
        if (byId == null || byIdSize != horses.size()) {
            java.util.Map<String, HorseRecord> m = new java.util.HashMap<>();
            for (HorseRecord h : horses) if (h.id != null) m.putIfAbsent(h.id, h);
            byId = m;
            byIdSize = horses.size();
        }
        HorseRecord r = byId.get(id);
        if (r != null && id.equals(r.id)) return r;
        // pas dans le répertoire : on vérifie quand même tout le carnet (sécurité), et on refait le répertoire
        for (HorseRecord h : horses) {
            if (id.equals(h.id)) {
                byId = null;
                return h;
            }
        }
        return null;
    }

    public void remove(HorseRecord r) {
        horses.remove(r);
        byId = null;
        if (r.id.equals(breedA)) breedA = "";
        if (r.id.equals(breedB)) breedB = "";
        markDirty();
        save();
    }

    public List<HorseRecord> active() {
        List<HorseRecord> list = new ArrayList<>();
        for (HorseRecord h : horses) if (!h.archived) list.add(h);
        return list;
    }

    public List<HorseRecord> archivedList() {
        List<HorseRecord> list = new ArrayList<>();
        for (HorseRecord h : horses) if (h.archived) list.add(h);
        return list;
    }

    /** Chevaux (non archivés) d'une robe, du meilleur au moins bon. */
    public List<HorseRecord> ofCoat(int coat) {
        ensureCache();
        return readOnly(byGroup.get("c" + coat));
    }

    /** Montures (non archivées) d'une case des autres montures (un lama d'une couleur, l'âne…), de la meilleure à la moins bonne. */
    public List<HorseRecord> ofSlot(int slot) {
        ensureCache();
        return readOnly(bySlot.get(slot));
    }

    /** Montures (non archivées) d'une espèce, de la meilleure à la moins bonne. */
    public List<HorseRecord> ofSpecies(String species) {
        ensureCache();
        return readOnly(bySpecies.get(species));
    }

    public int count(int coat) {
        ensureCache();
        List<HorseRecord> l = byGroup.get("c" + coat);
        return l == null ? 0 : l.size();
    }

    public int coatsOwned() {
        int n = 0;
        for (int i = 0; i < HorseInfo.TOTAL; i++) if (count(i) > 0) n++;
        return n;
    }

    public int activeCount() {
        int n = 0;
        for (HorseRecord h : horses) if (!h.archived) n++;
        return n;
    }

    public int favoriteCount() {
        int n = 0;
        for (HorseRecord h : horses) if (!h.archived && h.favorite) n++;
        return n;
    }

    /** 1 = meilleur de sa robe/espèce, 2 = deuxième, 0 = sinon (ou archivé). */
    public int rank(HorseRecord r) {
        if (r.archived) return 0;
        ensureCache();
        List<HorseRecord> g = byGroup.get(groupKey(r));
        if (g == null) return 0;
        // la liste est déjà rangée : on regarde juste les 2 premières places
        if (g.size() > 0 && g.get(0) == r) return 1;
        if (g.size() > 1 && g.get(1) == r) return 2;
        return 0;
    }

    /** Les 2 meilleurs de la même catégorie que r, sans r. */
    public List<HorseRecord> bestOthers(HorseRecord r) {
        ensureCache();
        List<HorseRecord> list = new ArrayList<>(2);
        List<HorseRecord> g = byGroup.get(groupKey(r));
        if (g != null) for (HorseRecord h : g) {
            if (h == r) continue;
            list.add(h);
            if (list.size() == 2) break;
        }
        return list;
    }
}
