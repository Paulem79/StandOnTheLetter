package net.paulem.sotl.common.language;

import net.paulem.sotl.common.wrapper.LoggerWrapper;

import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

public final class Languages {
    private static final long RETRY_DELAY_NANOS = Duration.ofMinutes(5).toNanos();

    private final List<BlockName> blocks;
    private final Function<String, Map<String, String>> modNames;
    private final LoggerWrapper logger;
    private final MojangTranslations mojang;
    private final BlockLanguage english;

    private final Map<String, BlockLanguage> loaded = new ConcurrentHashMap<>();
    /** Last load start, to not retry right away. */
    private final Map<String, Long> attempts = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "SOTL-languages");
        thread.setDaemon(true);
        return thread;
    });

    /** @param blocks every block of the game but air */
    public Languages(List<BlockName> blocks, String minecraftVersion, Path cacheDirectory,
                     Function<String, Map<String, String>> modNames, LoggerWrapper logger) {
        this.blocks = List.copyOf(blocks);
        this.modNames = modNames;
        this.logger = logger;
        this.mojang = new MojangTranslations(minecraftVersion, cacheDirectory);
        this.english = new BlockLanguage(Locales.ENGLISH, null, this.blocks);
        loaded.put(Locales.ENGLISH, english);
    }

    /** NO BLOCKING!!!! English until the language is downloaded. */
    public BlockLanguage get(String clientLocale) {
        String locale = Locales.normalize(clientLocale);
        BlockLanguage language = loaded.get(locale);
        if (language != null) {
            return language;
        }

        long now = System.nanoTime();
        Long lastAttempt = attempts.get(locale);
        if (lastAttempt == null || now - lastAttempt >= RETRY_DELAY_NANOS) {
            attempts.put(locale, now);
            executor.execute(() -> load(locale));
        }
        return english;
    }

    private void load(String locale) {
        try {
            Map<String, String> names = mojang.blockNames(locale);
            if (names == null) {
                logger.warn("Minecraft has no translation for " + locale + ", using English");
                loaded.put(locale, english);
                return;
            }
            Map<String, String> allNames = new HashMap<>(names);
            allNames.putAll(modNames.apply(locale));
            loaded.put(locale, new BlockLanguage(locale, allNames, blocks));
            logger.info("Loaded the block names in " + locale);
        } catch (Exception e) {
            logger.warn("Could not load the block names in " + locale + ", using English for now: " + e);
        }
    }

    public void close() {
        executor.shutdownNow();
    }
}
