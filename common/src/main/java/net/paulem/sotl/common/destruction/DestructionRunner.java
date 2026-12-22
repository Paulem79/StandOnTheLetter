package net.paulem.sotl.common.destruction;

import net.paulem.sotl.common.destruction.model.DestroyedBlock;
import net.paulem.sotl.common.destruction.model.StoredEntity;
import net.paulem.sotl.common.destruction.state.DestructionState;
import net.paulem.sotl.common.destruction.state.PreparationState;

import java.util.function.BooleanSupplier;

/** Drives one destruction through its states: preparation, destroying, waiting, restoring. */
public final class DestructionRunner {
    private final BooleanSupplier ticker;

    private final Runnable canceller;

    private DestructionRunner(BooleanSupplier ticker, Runnable canceller) {
        this.ticker = ticker;
        this.canceller = canceller;
    }

    /** Wraps a destruction that drives itself, e.g. by dispatching work to region threads; it is polled once per tick. */
    public static DestructionRunner of(BooleanSupplier ticker, Runnable canceller) {
        return new DestructionRunner(ticker, canceller);
    }

    public static <W, K, MD extends DestroyedBlock, ME extends StoredEntity> DestructionRunner of(
            DestructionContext<W, K, MD, ME> context) {
        Machine<DestructionContext<W, K, MD, ME>> machine = new Machine<>(context, new PreparationState<>());
        return new DestructionRunner(machine::tick, machine::cancel);
    }

    /**
     * Runs the destruction for the current tick.
     *
     * @return {@code true} once the destruction lifecycle has finished
     */
    public boolean tick() {
        return ticker.getAsBoolean();
    }

    /** Stops destroying and restores right away. Keep calling {@link #tick()} until it returns {@code true}. */
    public void cancel() {
        canceller.run();
    }

    private static final class Machine<C extends DestructionContext<?, ?, ?, ?>> {
        private final C context;
        private DestructionState<C> currentState;

        private Machine(C context, DestructionState<C> initialState) {
            this.context = context;
            this.currentState = initialState;
        }

        private void cancel() {
            if (currentState == null) {
                return;
            }

            DestructionState<C> nextState = currentState.cancel();
            if (nextState != currentState) {
                currentState = nextState;
                if (currentState != null) {
                    currentState.enter(context);
                }
            }
        }

        private boolean tick() {
            long startTime = System.nanoTime();

            while (currentState != null) {
                DestructionState<C> nextState = currentState.tick(context, startTime);

                if (nextState == currentState) {
                    // Current state needs more ticks to finish its work
                    break;
                }

                currentState = nextState;
                if (currentState != null) {
                    currentState.enter(context);
                }
            }

            return currentState == null;
        }
    }
}
