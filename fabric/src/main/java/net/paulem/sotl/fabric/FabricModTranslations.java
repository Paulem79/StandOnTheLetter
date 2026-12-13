package net.paulem.sotl.fabric;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.paulem.sotl.common.language.TranslationFiles;
import net.paulem.sotl.common.wrapper.LoggerWrapper;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class FabricModTranslations {
    private FabricModTranslations() {
    }

    static Map<String, String> blockNames(String locale, LoggerWrapper logger) {
        Map<String, String> names = new HashMap<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            Optional<Path> assets = mod.findPath("assets");
            // Vanilla names are downloaded from Mojang
            if (assets.isEmpty() || mod.getMetadata().getId().equals("minecraft")) {
                continue;
            }
            try (DirectoryStream<Path> namespaces = Files.newDirectoryStream(assets.get())) {
                for (Path namespace : namespaces) {
                    Path file = namespace.resolve("lang").resolve(locale + ".json");
                    if (Files.exists(file)) {
                        names.putAll(TranslationFiles.readBlockNames(file));
                    }
                }
            } catch (IOException | RuntimeException e) {
                logger.warn("Could not read the " + locale + " translation of " + mod.getMetadata().getId() + ": " + e);
            }
        }
        return names;
    }
}
