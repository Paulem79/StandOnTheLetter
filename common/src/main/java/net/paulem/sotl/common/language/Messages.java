package net.paulem.sotl.common.language;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.paulem.sotl.common.SOTLConfig;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** Only the default messages are translated. */
public enum Messages {
    SPINNING("sotl.message.spinning", SOTLConfig.DEFAULT_SPINNING_TEXT),
    FINAL("sotl.message.final", SOTLConfig.DEFAULT_FINAL_TEXT),
    DESTRUCTION("sotl.message.destruction", SOTLConfig.DEFAULT_DESTRUCTION_TEXT);

    private final String key;
    private final String englishDefault;

    Messages(String key, String englishDefault) {
        this.key = key;
        this.englishDefault = englishDefault;
    }

    public String translate(String configured, String locale) {
        if (!configured.equals(englishDefault)) {
            return configured;
        }
        return Files.of(Locales.normalize(locale)).getOrDefault(key, configured);
    }

    private static final class Files {
        private static final Map<String, Map<String, String>> CACHE = new ConcurrentHashMap<>();

        /** {@code fr_ca} falls back to {@code fr_fr}, and {@code zh_hk} to {@code zh_tw}. */
        static Map<String, String> of(String locale) {
            return CACHE.computeIfAbsent(locale, code -> {
                Map<String, String> texts = read(code);
                if (texts != null) {
                    return texts;
                }
                String language = Locales.language(code);
                // Hong Kong writes traditional characters, as Taiwan does
                Map<String, String> main = read(code.equals("zh_hk") ? "zh_tw" : language + "_" + language);
                return main != null ? main : Map.of();
            });
        }

        private static Map<String, String> read(String locale) {
            try (InputStream stream = Messages.class.getResourceAsStream("/assets/sotl/lang/" + locale + ".json")) {
                if (stream == null) {
                    return null;
                }
                JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                return json.entrySet().stream()
                        .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().getAsString()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
