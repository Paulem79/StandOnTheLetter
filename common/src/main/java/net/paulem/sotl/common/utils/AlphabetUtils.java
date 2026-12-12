package net.paulem.sotl.common.utils;

import net.paulem.sotl.common.Language;
import net.paulem.sotl.common.SOTLSettings;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

public final class AlphabetUtils {
    private AlphabetUtils() {
    }

    public static final int DEFAULT_MIN_BLOCK_COUNT = 10;

    private static final Map<Language, Map<Character, Double>> LETTER_WEIGHTS = new ConcurrentHashMap<>();

    /** First letter of every word of the name of a block in the current language, see {@link Language#initials}. */
    public static Set<Character> initials(String blockId) {
        return SOTLSettings.config().language().initials(blockId);
    }

    /**
     * Whether a word of the name of the block starts with the letter. The name is in the language of the letter,
     * which is not the current one if the configuration changed since the letter was picked.
     */
    public static boolean matches(String blockId, char letter) {
        return Language.ofLetter(letter).initials(blockId).contains(letter);
    }

    /** Computes the letter weights of every language, so that the language can change at any time. */
    public static <T> void computeAndSetWeights(Collection<T> elements, Function<T, String> nameExtractor, int minCount) {
        for (Language language : Language.values()) {
            LETTER_WEIGHTS.put(language, computeWeights(language, elements, nameExtractor, minCount));
        }
    }

    private static <T> Map<Character, Double> computeWeights(Language language, Collection<T> elements, Function<T, String> nameExtractor, int minCount) {
        Map<Character, Integer> rawCounts = new HashMap<>();
        for (T element : elements) {
            String name = nameExtractor.apply(element);
            if (name != null && !name.isEmpty()) {
                for (char initial : language.initials(name)) {
                    rawCounts.merge(initial, 1, Integer::sum);
                }
            }
        }

        Map<Character, Double> weights = new HashMap<>();
        for (Map.Entry<Character, Integer> entry : rawCounts.entrySet()) {
            int count = entry.getValue();
            if (count >= minCount) {
                // Square the count so letters with many blocks are strongly favored
                // and letters with very few blocks are eliminated or extremely rare
                weights.put(entry.getKey(), (double) count * count);
            }
        }

        return weights;
    }

    /** Letter weights over every block of the game in the current language, used when no block was found around the players. */
    public static Map<Character, Double> getWeights() {
        return LETTER_WEIGHTS.getOrDefault(SOTLSettings.config().language(), Map.of());
    }

    public static char getRandomLetter() {
        return getRandomLetter(ThreadLocalRandom.current());
    }

    public static char getRandomLetter(Random random) {
        return pickLetter(getWeights(), random);
    }

    /** Picks a letter with a probability proportional to its weight, or uniformly if there is no weight. */
    public static char pickLetter(Map<Character, Double> weights, Random random) {
        double totalWeight = 0;
        for (double weight : weights.values()) {
            totalWeight += weight;
        }

        if (totalWeight > 0) {
            double roll = random.nextDouble() * totalWeight;
            double current = 0;

            for (Map.Entry<Character, Double> entry : weights.entrySet()) {
                current += entry.getValue();
                if (roll < current) {
                    return entry.getKey();
                }
            }
        }

        String alphabet = SOTLSettings.config().language().alphabet();
        return alphabet.charAt(random.nextInt(alphabet.length()));
    }
}
