package net.paulem.sotl.common.language;

import java.lang.Character.UnicodeScript;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class BlockLanguage {
    private static final Pattern WORD_SEPARATOR = Pattern.compile("[\\s_\\-()\\[\\]{},.;:/\\\\+«»\"]+");
    /** As in "d'acacia". */
    private static final Pattern ELISION = Pattern.compile("^(?:l|d|dell|all|nell|sull)['’]", Pattern.CASE_INSENSITIVE);
    private static final String ARABIC_ARTICLE = "ال";
    /** In the order of the Unicode syllables. */
    private static final String HANGUL_INITIALS = "ㄱㄱㄴㄷㄷㄹㅁㅂㅂㅅㅅㅇㅈㅈㅊㅋㅌㅍㅎ";
    private static final int SYLLABLES_PER_INITIAL = 21 * 28;

    private static final int MAX_LINKING_WORD_LENGTH = 3;
    private static final int MIN_LINKING_WORD_COUNT = 3;

    /** Minimum share of the initials for a script to be part of the alphabet. */
    private static final double MIN_SCRIPT_SHARE = 0.1;
    private static final int MIN_BLOCK_COUNT = 10;

    private final String locale;
    /** By translation key, {@code null} for English. */
    private final Map<String, String> names;
    private final Set<String> linkingWords;
    private final Set<UnicodeScript> scripts;
    private final String alphabet;
    private final Map<Character, Double> globalWeights;
    private final Map<BlockName, Set<Character>> cache = new ConcurrentHashMap<>();

    /** @param names block names by translation key, {@code null} for English */
    BlockLanguage(String locale, Map<String, String> names, Collection<BlockName> blocks) {
        this.locale = locale;
        this.names = names;
        this.linkingWords = names == null ? Set.of() : findLinkingWords(blocks);
        this.scripts = mainScripts(blocks);

        Map<Character, Integer> counts = new HashMap<>();
        for (BlockName block : blocks) {
            for (char initial : initials(block)) {
                counts.merge(initial, 1, Integer::sum);
            }
        }

        StringBuilder letters = new StringBuilder();
        new TreeSet<>(counts.keySet()).forEach(letters::append);
        this.alphabet = letters.isEmpty() ? "ABCDEFGHIJKLMNOPQRSTUVWXYZ" : letters.toString();

        // Squared to strongly favor the letters with many blocks
        Map<Character, Double> weights = new HashMap<>();
        counts.forEach((letter, count) -> {
            if (count >= MIN_BLOCK_COUNT) {
                weights.put(letter, (double) count * count);
            }
        });
        this.globalWeights = Collections.unmodifiableMap(weights);
    }

    public Set<Character> initials(BlockName block) {
        return cache.computeIfAbsent(block, b -> {
            Set<Character> initials = new LinkedHashSet<>();
            for (char initial : rawInitials(b)) {
                if (scripts.contains(UnicodeScript.of(initial))) {
                    initials.add(initial);
                }
            }
            return Collections.unmodifiableSet(initials);
        });
    }

    /** Short words only found inside names, such as "de" or "mit". */
    private Set<String> findLinkingWords(Collection<BlockName> blocks) {
        Set<String> edges = new HashSet<>();
        Map<String, Integer> inside = new HashMap<>();
        for (BlockName block : blocks) {
            List<String> words = words(block);
            for (int i = 0; i < words.size(); i++) {
                String word = words.get(i).toLowerCase(Locale.ROOT);
                if (i == 0 || i == words.size() - 1) {
                    edges.add(word);
                } else {
                    inside.merge(word, 1, Integer::sum);
                }
            }
        }

        Set<String> found = new HashSet<>();
        inside.forEach((word, count) -> {
            if (word.length() <= MAX_LINKING_WORD_LENGTH && count >= MIN_LINKING_WORD_COUNT && !edges.contains(word)) {
                found.add(word);
            }
        });
        return found;
    }

    private List<String> words(BlockName block) {
        String name = names == null ? block.id() : names.getOrDefault(block.translationKey(), block.id());

        List<String> words = new ArrayList<>();
        for (String word : WORD_SEPARATOR.split(name)) {
            String significant = ELISION.matcher(word).replaceFirst("");
            if (significant.startsWith(ARABIC_ARTICLE) && significant.length() > 3) {
                significant = significant.substring(ARABIC_ARTICLE.length());
            }
            if (!significant.isEmpty()) {
                words.add(significant);
            }
        }
        return words;
    }

    private Set<Character> rawInitials(BlockName block) {
        Set<Character> initials = new LinkedHashSet<>();
        for (String word : words(block)) {
            char first = word.charAt(0);
            if (!linkingWords.contains(word.toLowerCase(Locale.ROOT)) && Character.isLetter(first)) {
                initials.add(baseLetter(Character.toUpperCase(first)));
            }
        }
        return initials;
    }

    /** É is E, أ is ا and 참 is ㅊ, but Cyrillic accents like Й make distinct letters. */
    private static char baseLetter(char letter) {
        return switch (UnicodeScript.of(letter)) {
            case LATIN, GREEK, ARABIC -> Normalizer.normalize(String.valueOf(letter), Normalizer.Form.NFD).charAt(0);
            case HANGUL -> initialConsonant(letter);
            default -> letter;
        };
    }

    /** Double consonants count as the simple ones, as ㄲ is ㄱ. */
    private static char initialConsonant(char syllable) {
        if (syllable < '가' || syllable > '힣') {
            return syllable;
        }
        return HANGUL_INITIALS.charAt((syllable - '가') / SYLLABLES_PER_INITIAL);
    }

    /** Leaves out the script of the few untranslated names. */
    private Set<UnicodeScript> mainScripts(Collection<BlockName> blocks) {
        Map<UnicodeScript, Integer> counts = new EnumMap<>(UnicodeScript.class);
        int total = 0;
        for (BlockName block : blocks) {
            for (char initial : rawInitials(block)) {
                counts.merge(UnicodeScript.of(initial), 1, Integer::sum);
                total++;
            }
        }

        Set<UnicodeScript> main = EnumSet.noneOf(UnicodeScript.class);
        for (Map.Entry<UnicodeScript, Integer> entry : counts.entrySet()) {
            if (entry.getValue() >= total * MIN_SCRIPT_SHARE) {
                main.add(entry.getKey());
            }
        }
        return main;
    }

    public String locale() {
        return locale;
    }

    public String alphabet() {
        return alphabet;
    }

    /** Used when no block was found around the players. */
    public Map<Character, Double> globalWeights() {
        return globalWeights;
    }
}
