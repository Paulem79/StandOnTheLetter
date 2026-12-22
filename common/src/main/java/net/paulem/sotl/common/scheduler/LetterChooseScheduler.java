package net.paulem.sotl.common.scheduler;

import net.paulem.sotl.api.SOTLApi;
import net.paulem.sotl.api.SOTLListener;
import net.paulem.sotl.common.SOTLConfig;
import net.paulem.sotl.common.SOTLSettings;
import net.paulem.sotl.common.destruction.DestructionRunner;
import net.paulem.sotl.common.language.BlockLanguage;
import net.paulem.sotl.common.language.Languages;
import net.paulem.sotl.common.language.Letter;
import net.paulem.sotl.common.language.Round;
import net.paulem.sotl.common.utils.AlphabetUtils;
import net.paulem.sotl.common.wrapper.LoggerWrapper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * Picks a letter per client language for each world every {@link SOTLConfig#roundIntervalSeconds()}, spins it,
 * announces it then destroys every block none of whose words starts with it. Call {@link #tick()} once per server tick.
 *
 * @param <W> world type
 * @param <K> key identifying a world
 */
public abstract class LetterChooseScheduler<W, K> implements Runnable, SOTLApi<W> {
    private final Map<K, Random> randoms = new HashMap<>();
    private final Map<K, Map<String, Character>> lastChars = new HashMap<>();
    private final Languages languages;

    private final List<PendingSurvey> pendingSurveys = new ArrayList<>();
    private final List<Roll> rolls = new ArrayList<>();
    private final List<PendingDestruction> pendingDestructions = new ArrayList<>();
    private final List<ActiveDestruction> destructions = new ArrayList<>();
    /**
     * Worlds with a round in progress */
    private final Set<K> busyWorlds = new HashSet<>();

    private int ticksSinceLastRound = 0;

    private boolean runningByDefault = true;
    /** Worlds which are not in the default state */
    private final Set<K> toggledWorlds = new HashSet<>();
    /** Rounds asked through {@link #startRound}, started on the next tick */
    private final List<W> requestedRounds = new ArrayList<>();
    /** Listener calls, delivered by the ticking thread */
    private final Queue<Consumer<SOTLListener<W>>> events = new ConcurrentLinkedQueue<>();
    private final List<SOTLListener<W>> listeners;
    private final LoggerWrapper logger;

    /** @param listeners thread safe list, which may outlive the scheduler */
    protected LetterChooseScheduler(Languages languages, List<SOTLListener<W>> listeners, LoggerWrapper logger) {
        this.languages = languages;
        this.listeners = listeners;
        this.logger = logger;
    }

    protected abstract Iterable<W> worlds();

    protected abstract K worldKey(W world);

    protected abstract long worldSeed(W world);

    /**
     * Blocks around the players of the world who take part in the round, spectators excluded.
     * May complete on any thread: the result is read back on the ticking one.
     */
    protected abstract CompletableFuture<BlockSurvey> survey(W world);

    protected abstract void showLetter(W world, Round round, LetterDisplay display);

    protected abstract DestructionRunner createDestruction(W world, Round round);

    @Override
    public void run() {
        tick();
    }

    // ---- API ----

    @Override
    public synchronized void start() {
        runningByDefault = true;
        toggledWorlds.clear();
    }

    @Override
    public synchronized void stop() {
        runningByDefault = false;
        toggledWorlds.clear();
        cancel(new ArrayList<>(busyWorlds));
    }

    @Override
    public synchronized void start(W world) {
        setRunning(worldKey(world), true);
    }

    @Override
    public synchronized void stop(W world) {
        K key = worldKey(world);
        setRunning(key, false);
        cancel(List.of(key));
    }

    @Override
    public synchronized boolean isRunning(W world) {
        return isRunningKey(worldKey(world));
    }

    @Override
    public synchronized boolean startRound(W world) {
        if (!busyWorlds.add(worldKey(world))) {
            return false;
        }
        requestedRounds.add(world);
        return true;
    }

    @Override
    public synchronized boolean isRoundInProgress(W world) {
        return busyWorlds.contains(worldKey(world));
    }

    @Override
    public void addListener(SOTLListener<W> listener) {
        listeners.add(listener);
    }

    @Override
    public void removeListener(SOTLListener<W> listener) {
        listeners.remove(listener);
    }

    private boolean isRunningKey(K key) {
        return runningByDefault != toggledWorlds.contains(key);
    }

    private void setRunning(K key, boolean running) {
        if (running == runningByDefault) {
            toggledWorlds.remove(key);
        } else {
            toggledWorlds.add(key);
        }
    }

    private void cancel(List<K> keys) {
        for (K key : keys) {
            requestedRounds.removeIf(world -> release(key, worldKey(world)));
            pendingSurveys.removeIf(pending -> release(key, worldKey(pending.world)));
            rolls.removeIf(roll -> cancelBeforeDestruction(key, roll.world, roll.round));
            pendingDestructions.removeIf(pending -> cancelBeforeDestruction(key, pending.world, pending.round));

            // The world stays busy until it is restored
            for (ActiveDestruction destruction : destructions) {
                if (destruction.key.equals(key)) {
                    destruction.cancelled = true;
                    destruction.runner.cancel();
                }
            }
        }
    }

    private boolean release(K cancelled, K key) {
        if (!cancelled.equals(key)) {
            return false;
        }
        busyWorlds.remove(key);
        return true;
    }

    private boolean cancelBeforeDestruction(K cancelled, W world, Round round) {
        if (!release(cancelled, worldKey(world))) {
            return false;
        }
        events.add(listener -> listener.onRoundEnd(world, round, true));
        return true;
    }

    // ---- Ticking ----

    public void tick() {
        synchronized (this) {
            prepareRounds();
        }
        // Listeners are called without holding the lock
        dispatchEvents();
        synchronized (this) {
            runDestructions();
        }
        dispatchEvents();
    }

    private void dispatchEvents() {
        Consumer<SOTLListener<W>> event;
        while ((event = events.poll()) != null) {
            for (SOTLListener<W> listener : listeners) {
                try {
                    event.accept(listener);
                } catch (RuntimeException e) {
                    logger.error("A SOTL listener failed: " + e);
                }
            }
        }
    }

    private void prepareRounds() {
        requestedRounds.forEach(world -> pendingSurveys.add(new PendingSurvey(world, survey(world))));
        requestedRounds.clear();

        if (++ticksSinceLastRound >= SOTLSettings.config().roundIntervalTicks()) {
            ticksSinceLastRound = 0;
            startRounds();
        }

        pendingSurveys.removeIf(pending -> {
            if (!pending.future.isDone()) {
                return false;
            }
            if (pending.future.isCompletedExceptionally()) {
                busyWorlds.remove(worldKey(pending.world));
            } else {
                startRound(pending.world, pending.future.join());
            }
            return true;
        });

        rolls.removeIf(roll -> {
            if (!roll.tick()) {
                return false;
            }
            end(roll.world, roll.round);
            return true;
        });

        pendingDestructions.removeIf(pending -> {
            if (--pending.remainingTicks > 0) {
                return false;
            }
            DestructionRunner runner = createDestruction(pending.world, pending.round);
            destructions.add(new ActiveDestruction(pending.world, pending.round, runner));
            events.add(listener -> listener.onDestructionStart(pending.world, pending.round));
            return true;
        });
    }

    private void runDestructions() {
        destructions.removeIf(destruction -> {
            if (!destruction.runner.tick()) {
                return false;
            }
            busyWorlds.remove(destruction.key);
            boolean cancelled = destruction.cancelled;
            events.add(listener -> listener.onRoundEnd(destruction.world, destruction.round, cancelled));
            return true;
        });
    }

    private void startRounds() {
        for (W world : worlds()) {
            K key = worldKey(world);
            if (isRunningKey(key) && !busyWorlds.contains(key)) {
                pendingSurveys.add(new PendingSurvey(world, survey(world)));
                busyWorlds.add(key);
            }
        }
    }

    private void startRound(W world, BlockSurvey survey) {
        K key = worldKey(world);
        if (!survey.hasPlayers()) {
            busyWorlds.remove(key);
            return;
        }

        Random random = randoms.computeIfAbsent(key, k -> new Random(worldSeed(world) ^ System.currentTimeMillis()));

        // Locales falling back to English share the English letter
        Map<BlockLanguage, Draw> draws = new LinkedHashMap<>();
        Map<String, BlockLanguage> localeLanguages = new LinkedHashMap<>();
        Map<String, Letter> letters = new LinkedHashMap<>();
        Map<String, Character> lastLetters = lastChars.computeIfAbsent(key, k -> new HashMap<>());

        for (String locale : survey.locales()) {
            BlockLanguage language = languages.get(locale);
            localeLanguages.put(locale, language);
            Draw draw = draws.computeIfAbsent(language, l -> draw(l, survey, lastLetters.get(l.locale()), random));
            letters.put(locale, new Letter(language, draw.letter()));
        }
        draws.forEach((language, draw) -> lastLetters.put(language.locale(), draw.letter()));

        rolls.add(new Roll(world, new Round(letters), localeLanguages, draws, random));
    }

    private static Draw draw(BlockLanguage language, BlockSurvey survey, Character lastLetter, Random random) {
        Map<Character, Double> weights = survey.letterWeights(language);
        if (weights.isEmpty()) {
            weights = language.globalWeights();
        }

        // Avoid drawing the same letter twice in a row, unless it is the only one possible
        Map<Character, Double> candidates = new HashMap<>(weights);
        if (candidates.size() > 1) {
            candidates.remove(lastLetter);
        }

        return new Draw(AlphabetUtils.pickLetter(candidates, language.alphabet(), random), weights);
    }

    private void end(W world, Round round) {
        showLetter(world, round, LetterDisplay.FINAL);
        events.add(listener -> listener.onLetterChosen(world, round));
        pendingDestructions.add(new PendingDestruction(world, round, SOTLSettings.config().destructionDelayTicks()));
    }

    private record Draw(char letter, Map<Character, Double> weights) {
    }

    private final class ActiveDestruction {
        private final W world;
        private final K key;
        private final Round round;
        private final DestructionRunner runner;
        private boolean cancelled = false;

        private ActiveDestruction(W world, Round round, DestructionRunner runner) {
            this.world = world;
            this.key = worldKey(world);
            this.round = round;
            this.runner = runner;
        }
    }

    private final class PendingSurvey {
        private final W world;
        private final CompletableFuture<BlockSurvey> future;

        private PendingSurvey(W world, CompletableFuture<BlockSurvey> future) {
            this.world = world;
            this.future = future;
        }
    }

    private final class Roll {
        private final W world;
        private final Round round;
        private final Map<String, BlockLanguage> localeLanguages;
        private final Map<BlockLanguage, Draw> draws;
        private final Random random;
        private int remaining = SOTLSettings.ROLL_COUNT;
        private int tickCounter = 0;

        private Roll(W world, Round round, Map<String, BlockLanguage> localeLanguages, Map<BlockLanguage, Draw> draws,
                     Random random) {
            this.world = world;
            this.round = round;
            this.localeLanguages = localeLanguages;
            this.draws = draws;
            this.random = random;
        }

        /** @return {@code true} once the spinning is over */
        private boolean tick() {
            if (tickCounter++ % SOTLSettings.ROLL_INTERVAL_TICKS != 0) {
                return false;
            }
            if (remaining <= 0) {
                return true;
            }
            showLetter(world, spin(), LetterDisplay.SPINNING);
            remaining--;
            return false;
        }

        private Round spin() {
            Map<BlockLanguage, Letter> spinning = new HashMap<>();
            draws.forEach((language, draw) -> spinning.put(language,
                    new Letter(language, AlphabetUtils.pickLetter(draw.weights(), language.alphabet(), random))));

            Map<String, Letter> letters = new LinkedHashMap<>();
            localeLanguages.forEach((locale, language) -> letters.put(locale, spinning.get(language)));
            return new Round(letters);
        }
    }

    private final class PendingDestruction {
        private final W world;
        private final Round round;
        private int remainingTicks;

        private PendingDestruction(W world, Round round, int remainingTicks) {
            this.world = world;
            this.round = round;
            this.remainingTicks = remainingTicks;
        }
    }
}
