package net.paulem.sotl.api;

/**
 * Controls the game. Every method is thread safe, and only records what was asked: it happens on the next tick.
 * <p>
 * A world is either <em>running</em>, with a round every configured interval, or <em>stopped</em>. Every world is
 * running until told otherwise, and nothing is saved across server restarts.
 *
 * @param <W> world type: {@code org.bukkit.World} on Paper, {@code ServerLevel} on Fabric
 */
public interface SOTLApi<W> {
    /** Runs the game in every world, including the ones created later. */
    void start();

    /** Stops the game in every world, including the ones created later, and cancels the rounds in progress. */
    void stop();

    /** Runs the game in this world. */
    void start(W world);

    /**
     * Stops the game in this world and cancels its round in progress: destroyed blocks and entities are restored right
     * away, over a few ticks. {@link SOTLListener#onRoundEnd} tells when the world is back.
     */
    void stop(W world);

    /** Whether automatic rounds are enabled in this world. */
    boolean isRunning(W world);

    /**
     * Starts a round now, even if the world is stopped. Nothing happens if there is no player but spectators in it.
     *
     * @return {@code false} if a round is already in progress in this world
     */
    boolean startRound(W world);

    /** Whether a round is in progress in this world, its restoration included. */
    boolean isRoundInProgress(W world);

    void addListener(SOTLListener<W> listener);

    void removeListener(SOTLListener<W> listener);
}
