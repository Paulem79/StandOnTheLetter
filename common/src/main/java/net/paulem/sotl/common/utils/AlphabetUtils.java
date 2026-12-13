package net.paulem.sotl.common.utils;

import java.util.Map;
import java.util.Random;

public final class AlphabetUtils {
    private AlphabetUtils() {
    }

    /** Uniform over the alphabet if there is no weight. */
    public static char pickLetter(Map<Character, Double> weights, String alphabet, Random random) {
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

        return alphabet.charAt(random.nextInt(alphabet.length()));
    }
}
