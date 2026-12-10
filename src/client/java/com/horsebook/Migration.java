package com.horsebook;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Transfert automatique depuis l'ancien nom du mod (« Carnet Chevaux ») :
 * config/carnet-chevaux/carnets/*.json -> config/horse-book/notebooks/
 * config/carnet-chevaux/parametres.json -> config/horse-book/settings.json
 * L'ancien dossier n'est pas supprimé (sécurité).
 */
public final class Migration {

    private Migration() {}

    public static void run() {
        Path config = FabricLoader.getInstance().getConfigDir();
        Path oldDir = config.resolve("carnet-chevaux");
        Path newDir = config.resolve("horse-book");
        if (!Files.isDirectory(oldDir) || Files.exists(newDir)) return;
        try {
            Files.createDirectories(newDir.resolve("notebooks"));
            Path oldSettings = oldDir.resolve("parametres.json");
            if (Files.exists(oldSettings)) {
                Files.copy(oldSettings, newDir.resolve("settings.json"), StandardCopyOption.REPLACE_EXISTING);
            }
            Path oldBooks = oldDir.resolve("carnets");
            if (Files.isDirectory(oldBooks)) {
                try (Stream<Path> files = Files.list(oldBooks)) {
                    for (Path f : (Iterable<Path>) files::iterator) {
                        if (f.toString().endsWith(".json")) {
                            Files.copy(f, newDir.resolve("notebooks").resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
            }
            System.out.println("[Horse Book] Carnets transférés depuis config/carnet-chevaux");
        } catch (Exception e) {
            System.err.println("[Horse Book] Transfert impossible : " + e);
        }
    }
}
