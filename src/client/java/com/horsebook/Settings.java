package com.horsebook;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Paramètres du mod (communs à tous les mondes) : config/horse-book/settings.json */
public class Settings {

    public int markerSeconds = 120;   // 0 = jusqu'à l'arrivée seulement
    public int arriveDistance = 3;
    public boolean beam = true;
    public boolean icon = true;
    public boolean autoArchiveDead = true;
    public boolean pageAnimation = true;
    /** Pourcentage à partir duquel une stat brille (101 = jamais). */
    public int shinyThreshold = 96;
    public boolean shinyAnimation = true;
    /** Où afficher les infos dans l'inventaire du cheval. */
    public String infoPanel = "LEFT";
    /** Ouvrir toujours le carnet sur la même page (sinon : la dernière page ouverte). */
    public boolean fixedPage = false;
    public String fixedSection = "COLLECTION";
    /** Noter tout seul les poulains nés et les montures adoptées. */
    public boolean autoRecord = false;
    /** Remonter tout seul sur un cheval sauvage qui nous éjecte pendant qu'on l'apprivoise. */
    public boolean autoRemount = false;
    /** Ce que le score prend en compte (on peut ignorer une stat qui ne nous intéresse pas). */
    public boolean scoreSpeed = true;
    public boolean scoreJump = true;
    public boolean scoreHealth = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Settings instance = new Settings();

    public static Settings get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("horse-book").resolve("settings.json");
    }

    /** Remet tous les réglages par défaut. */
    public static void reset() {
        instance = new Settings();
        save();
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    Settings s = GSON.fromJson(r, Settings.class);
                    if (s != null) instance = s;
                }
            }
        } catch (Exception e) {
            System.err.println("[Horse Book] Paramètres illisibles : " + e);
        }
    }

    public static void save() {
        Notebook.invalidate(); // le choix des stats du score peut changer les classements
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, w);
            }
        } catch (Exception e) {
            System.err.println("[Horse Book] Paramètres non sauvegardés : " + e);
        }
    }
}
