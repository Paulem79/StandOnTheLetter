package net.paulem.sotl.paper.folia;

import net.paulem.sotl.common.destruction.PlayerArea;
import net.paulem.sotl.common.language.Round;
import net.paulem.sotl.paper.destruction.PaperDestructionContext;
import org.bukkit.Chunk;
import org.bukkit.World;

import java.util.List;

/**
 * The part of {@link PaperDestructionContext} which can be shared between Folia region threads: restoring, as long as
 * it is called from the thread owning the position. Everything which reaches other regions, or writes to the
 * collections of the context, throws.
 */
final class FoliaRestoreContext extends PaperDestructionContext {
    FoliaRestoreContext(World world, Round round) {
        super(world, round);
    }

    @Override
    public void announceDestruction() {
        throw unsupported();
    }

    @Override
    public List<PlayerArea<Chunk>> collectPlayerAreas() {
        throw unsupported();
    }

    @Override
    public void storeAndRemoveEntities(Chunk chunk) {
        throw unsupported();
    }

    @Override
    public void destroyBlockAt(Chunk chunk, int x, int y, int z) {
        throw unsupported();
    }

    @Override
    public void addChunkLetter(Chunk chunk, String locale) {
        throw unsupported();
    }

    @Override
    public boolean addChunk(Chunk chunk) {
        throw unsupported();
    }

    private static UnsupportedOperationException unsupported() {
        return new UnsupportedOperationException("Not thread safe on Folia");
    }
}
