package net.paulem.sotl.api;

import net.paulem.sotl.common.language.Round;

/**
 * Follows the rounds. Called on the server thread, or on the global region thread on Folia: there, go through the
 * entity or region scheduler before touching a player or a block.
 *
 * @param <W> world type
 */
public interface SOTLListener<W> {
    /** The spinning is over and the letters are shown: the destruction comes after the configured delay. */
    default void onLetterChosen(W world, Round round) {
    }

    /** The blocks are about to be destroyed. */
    default void onDestructionStart(W world, Round round) {
    }

    /**
     * The round is over and the world is restored.
     *
     * @param cancelled whether the round was stopped before its normal end
     */
    default void onRoundEnd(W world, Round round, boolean cancelled) {
    }
}
