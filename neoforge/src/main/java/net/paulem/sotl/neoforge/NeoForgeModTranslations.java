package net.paulem.sotl.neoforge;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.paulem.sotl.common.language.TranslationFiles;
import net.paulem.sotl.common.wrapper.LoggerWrapper;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

final class NeoForgeModTranslations {
    private NeoForgeModTranslations() {
    }

    static Map<String, String> blockNames(String locale, LoggerWrapper logger) {
        Map<String, String> names = new HashMap<>();
        String suffix = "/lang/" + locale + ".json";
        for (IModFileInfo mod : ModList.get().getModFiles()) {
            // Vanilla names are downloaded from Mojang
            if (mod.getMods().stream().anyMatch(info -> info.getModId().equals("minecraft"))) {
                continue;
            }
            mod.getFile().getContents().visitContent("assets", (path, resource) -> {
                if (!path.endsWith(suffix)) {
                    return;
                }
                try (Reader reader = resource.bufferedReader(StandardCharsets.UTF_8)) {
                    names.putAll(TranslationFiles.readBlockNames(reader));
                } catch (Exception e) {
                    logger.warn("Could not read " + path + " of " + mod.getFile().getFileName() + ": " + e);
                }
            });
        }
        return names;
    }
}
