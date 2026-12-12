package net.paulem.sotl.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Language of the letters, and of the block names they are compared to.
 * Two languages never share a letter, so a letter is enough to know its language.
 */
public enum Language {
    /** Uses the block ids, which are in English. */
    EN("ABCDEFGHIJKLMNOPQRSTUVWXYZ", null, Set.of(),
            SOTLConfig.DEFAULT_SPINNING_TEXT, SOTLConfig.DEFAULT_FINAL_TEXT, SOTLConfig.DEFAULT_DESTRUCTION_TEXT),
    /** Uses the names of the Ukrainian translation of the game. No word starts with a soft sign, so it is left out. */
    UK("АБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЮЯ", "/sotl/blocks/uk_ua.properties",
            // "Плита з чорної вовни": without this, every slab made of something would be safe with the letter З
            Set.of("з", "із", "зі", "в", "у", "для"),
            "Обираємо літеру...", "Зникнуть через " + SOTLConfig.SECONDS_PLACEHOLDER + " с", "Зникли!");

    private static final Pattern WORD_SEPARATOR = Pattern.compile("[_\\-\\s]+");

    private final String alphabet;
    /** Block names by block id, or {@code null} to use the ids themselves. */
    private final Properties blockNames;
    /** Words whose first letter does not count. */
    private final Set<String> ignoredWords;
    private final String spinningText;
    private final String finalText;
    private final String destructionText;

    private final Map<String, Set<Character>> initialsCache = new ConcurrentHashMap<>();

    Language(String alphabet, String blockNamesResource, Set<String> ignoredWords,
             String spinningText, String finalText, String destructionText) {
        this.alphabet = alphabet;
        this.blockNames = blockNamesResource == null ? null : loadBlockNames(blockNamesResource);
        this.ignoredWords = ignoredWords;
        this.spinningText = spinningText;
        this.finalText = finalText;
        this.destructionText = destructionText;
    }

    private static Properties loadBlockNames(String resource) {
        try (InputStream stream = Language.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("Missing resource " + resource);
            }
            Properties names = new Properties();
            names.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return names;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Language with this code, ignoring case, or {@code null} if there is none. */
    public static Language byCode(String code) {
        for (Language language : values()) {
            if (language.name().equalsIgnoreCase(code)) {
                return language;
            }
        }
        return null;
    }

    /** Language whose alphabet has this letter. */
    public static Language ofLetter(char letter) {
        for (Language language : values()) {
            if (language.alphabet.indexOf(letter) >= 0) {
                return language;
            }
        }
        throw new IllegalArgumentException("Not in any alphabet: " + letter);
    }

    /**
     * First letter of every word of the name of a block in this language, words being separated by underscores,
     * hyphens or spaces. {@code coal_ore} gives {@code [C, O]} in English and {@code [В, Р]} (Вугільна руда) in
     * Ukrainian. Empty if the block has no known name.
     *
     * @param blockId block id without its namespace, in any case
     */
    public Set<Character> initials(String blockId) {
        return initialsCache.computeIfAbsent(blockId, id -> {
            String name = blockNames == null ? id : blockNames.getProperty(id.toLowerCase(Locale.ROOT), "");
            Set<Character> initials = new LinkedHashSet<>();
            for (String word : WORD_SEPARATOR.split(name)) {
                if (word.isEmpty() || ignoredWords.contains(word)) {
                    continue;
                }
                char first = Character.toUpperCase(word.charAt(0));
                if (alphabet.indexOf(first) >= 0) {
                    initials.add(first);
                }
            }
            return Collections.unmodifiableSet(initials);
        });
    }

    public String alphabet() {
        return alphabet;
    }

    public String spinningText() {
        return spinningText;
    }

    public String finalText() {
        return finalText;
    }

    public String destructionText() {
        return destructionText;
    }
}
