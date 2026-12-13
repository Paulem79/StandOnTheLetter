package net.paulem.sotl.common.scheduler;

import net.paulem.sotl.common.SOTLConfig;
import net.paulem.sotl.common.SOTLSettings;
import net.paulem.sotl.common.language.BlockLanguage;
import net.paulem.sotl.common.language.BlockName;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Blocks found around the players of a world, used to pick the next letter. */
public final class BlockSurvey {
    private final Map<BlockName, Integer> blockCounts = new HashMap<>();
    private final Set<BlockName> inventoryBlocks = new HashSet<>();
    private final Set<String> locales = new LinkedHashSet<>();

    /** Records a player taking part in the round. */
    public void addPlayer(String locale) {
        locales.add(locale);
    }

    public void addBlocks(BlockName block, int count) {
        blockCounts.merge(block, count, Integer::sum);
    }

    public void addInventoryBlock(BlockName block) {
        inventoryBlocks.add(block);
    }

    public boolean hasPlayers() {
        return !locales.isEmpty();
    }

    public Set<String> locales() {
        return locales;
    }

    /**
     * Weight of each letter: every block found weighs more the rarer it is, slightly more if a player carries it,
     * and its weight is shared between the initials of its words.
     */
    public Map<Character, Double> letterWeights(BlockLanguage language) {
        Map<Character, Double> weights = new HashMap<>();
        SOTLConfig config = SOTLSettings.config();

        for (Map.Entry<BlockName, Integer> entry : blockCounts.entrySet()) {
            Set<Character> initials = language.initials(entry.getKey());
            if (initials.isEmpty()) {
                continue;
            }

            double weight = 1.0 / Math.pow(entry.getValue(), config.rarityExponent());
            if (inventoryBlocks.contains(entry.getKey())) {
                weight *= config.inventoryWeightMultiplier();
            }

            double share = weight / initials.size();
            for (char initial : initials) {
                weights.merge(initial, share, Double::sum);
            }
        }

        return weights;
    }
}
