package net.paulem.sotl.common.destruction;

import net.paulem.sotl.common.SOTLSettings;
import net.paulem.sotl.common.destruction.model.DestroyedBlock;
import net.paulem.sotl.common.destruction.model.StoredEntity;
import net.paulem.sotl.common.language.BlockName;
import net.paulem.sotl.common.language.Letter;
import net.paulem.sotl.common.language.Round;

import java.util.*;

/**
 * State shared by all steps of one destruction, and the platform hooks they rely on.
 *
 * @param <W>  world type
 * @param <K>  chunk type
 * @param <MD> destroyed block model
 * @param <ME> stored entity model
 */
public abstract class DestructionContext<W, K, MD extends DestroyedBlock, ME extends StoredEntity> {
    private final W world;
    private final Round round;
    private final Map<Long, Set<Letter>> chunkLetters = new HashMap<>();
    private final long maxNanosPerTick;

    private final Set<Long> queuedChunkKeys = new HashSet<>();
    private final List<K> targetChunks = new ArrayList<>();
    private final List<MD> destroyedBlocks = new ArrayList<>();
    private final List<ME> storedEntities = new ArrayList<>();
    private final Map<Long, Integer> chunkStartHeights = new HashMap<>();

    private int maxStartHeight = Integer.MIN_VALUE;

    protected DestructionContext(W world, Round round, long maxNanosPerTick) {
        this.world = world;
        this.round = round;
        this.maxNanosPerTick = maxNanosPerTick;
    }

    protected DestructionContext(W world, Round round) {
        this(world, round, SOTLSettings.config().maxNanosPerTick());
    }

    // ---- Platform hooks ----

    /** Unique key of a chunk, used to track per-chunk data. */
    public abstract long chunkKey(K chunk);

    /** Lowest Y of the world. */
    public abstract int minY();

    /** Highest Y blocks can be destroyed from. */
    public abstract int topY();

    /** Tells the players the destruction starts. */
    public abstract void announceDestruction();

    /** Computes the area to destroy around each player of the world, spectators excluded. */
    public abstract List<PlayerArea<K>> collectPlayerAreas();

    /** Stores in {@link #getStoredEntities()} then removes every non-player entity of the chunk. */
    public abstract void storeAndRemoveEntities(K chunk);

    /** Destroys the block if it must be, and records it in {@link #getDestroyedBlocks()}. */
    public abstract void destroyBlockAt(K chunk, int x, int y, int z);

    /** Whether nothing was placed where the block was: air, or a fluid which only flowed in. */
    protected abstract boolean isFree(MD block);

    /** Puts the block and its contents back. */
    protected abstract void placeBlock(MD block);

    /** Drops the items the destroyed block contained, when it cannot be put back. */
    protected abstract void dropContents(MD block);

    public abstract void restoreEntity(ME entity);

    // ---- Shared logic ----

    /** Puts the block back, unless another one was placed there since: that one stays. */
    public final void restoreBlock(MD block) {
        if (isFree(block)) {
            placeBlock(block);
        } else {
            dropContents(block);
        }
    }

    public void addChunkLetter(K chunk, String locale) {
        chunkLetters.computeIfAbsent(chunkKey(chunk), key -> new HashSet<>()).add(round.letter(locale));
    }

    /** Kept if it matches the letter of any player around. */
    public boolean shouldDestroy(K chunk, BlockName block) {
        for (Letter letter : chunkLetters.getOrDefault(chunkKey(chunk), Set.of())) {
            if (letter.matches(block)) {
                return false;
            }
        }
        return true;
    }

    public boolean addChunk(K chunk) {
        if (queuedChunkKeys.add(chunkKey(chunk))) {
            targetChunks.add(chunk);
            return true;
        }
        return false;
    }

    public long getMaxNanosPerTick() {
        return maxNanosPerTick;
    }

    public boolean isOutOfBudget(long startTime) {
        return System.nanoTime() - startTime >= maxNanosPerTick;
    }

    public Map<Long, Integer> getChunkStartHeights() {
        return chunkStartHeights;
    }

    public int getMaxStartHeight() {
        return maxStartHeight;
    }

    public void setMaxStartHeight(int maxStartHeight) {
        this.maxStartHeight = maxStartHeight;
    }

    public List<MD> getDestroyedBlocks() {
        return destroyedBlocks;
    }

    public List<ME> getStoredEntities() {
        return storedEntities;
    }

    public List<K> getTargetChunks() {
        return targetChunks;
    }

    public W getWorld() {
        return world;
    }
}
