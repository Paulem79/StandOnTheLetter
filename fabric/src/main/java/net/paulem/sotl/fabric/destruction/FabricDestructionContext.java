package net.paulem.sotl.fabric.destruction;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.paulem.sotl.common.SOTLSettings;
import net.paulem.sotl.common.destruction.DestructionContext;
import net.paulem.sotl.common.destruction.PlayerArea;
import net.paulem.sotl.common.language.Messages;
import net.paulem.sotl.common.language.Round;
import net.paulem.sotl.common.utils.ChunkUtils;
import net.paulem.sotl.fabric.FabricBlocks;
import net.paulem.sotl.fabric.destruction.model.FabricDestroyedBlock;
import net.paulem.sotl.fabric.destruction.model.FabricStoredEntity;
import net.paulem.sotl.fabric.utils.ContainerUtils;

import java.util.List;

public class FabricDestructionContext extends DestructionContext<ServerLevel, LevelChunk, FabricDestroyedBlock, FabricStoredEntity> {
    /** Sends the change to the clients without any side effect: no neighbor update, no drop, no falling block. */
    private static final int SILENT_UPDATE = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;

    private static final String ENTITIES = "entities";

    public FabricDestructionContext(ServerLevel world, Round round) {
        super(world, round);
    }

    @Override
    public long chunkKey(LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        return ChunkUtils.chunkKey(pos.getMinBlockX() >> 4, pos.getMinBlockZ() >> 4);
    }

    @Override
    public int minY() {
        return getWorld().getMinY();
    }

    @Override
    public int topY() {
        return getWorld().getMaxY() - 1;
    }

    @Override
    public void announceDestruction() {
        for (ServerPlayer player : getWorld().players()) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 70, 10));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(Messages.DESTRUCTION.translate(
                    SOTLSettings.config().destructionText(), player.clientInformation().language()))));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.empty()));
        }
    }

    @Override
    public List<PlayerArea<LevelChunk>> collectPlayerAreas() {
        return getWorld().players().stream()
                .filter(player -> !player.isSpectator())
                .map(player -> new PlayerArea<>(
                        Math.min(topY(), player.getBlockY() + SOTLSettings.config().playerHeightMargin()),
                        chunksAround(player),
                        player.clientInformation().language()
                ))
                .toList();
    }

    private List<LevelChunk> chunksAround(ServerPlayer player) {
        return ChunkUtils.getChunksAround(player.getBlockX() >> 4, player.getBlockZ() >> 4, SOTLSettings.config().playerChunkRadius(),
                (x, z) -> getWorld().getChunk(x, z));
    }

    @Override
    public void storeAndRemoveEntities(LevelChunk chunk) {
        ServerLevel level = getWorld();
        ChunkPos pos = chunk.getPos();
        AABB aabb = new AABB(pos.getMinBlockX(), level.getMinY(), pos.getMinBlockZ(), pos.getMaxBlockX() + 1, level.getMaxY(), pos.getMaxBlockZ() + 1);

        List<Entity> entities = level.getEntities((Entity) null, aabb, entity -> !(entity instanceof Player));
        for (Entity entity : entities) {
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            entity.save(output);
            // Not entity.position() (bc not same name before 1.21.9)
            Vec3 position = new Vec3(entity.getX(), entity.getY(), entity.getZ());
            getStoredEntities().add(new FabricStoredEntity(output.buildResult(), position));
            entity.discard();
        }
    }

    @Override
    public void destroyBlockAt(LevelChunk chunk, int x, int y, int z) {
        ChunkPos chunkPos = chunk.getPos();
        BlockPos pos = new BlockPos(chunkPos.getMinBlockX() + x, y, chunkPos.getMinBlockZ() + z);
        BlockState state = getWorld().getBlockState(pos);

        if (state.isAir() || !shouldDestroy(chunk, FabricBlocks.name(state.getBlock()))) {
            return;
        }

        List<ItemStack> contents = ContainerUtils.captureAndClearContainer(getWorld(), pos);
        getDestroyedBlocks().add(new FabricDestroyedBlock(pos.immutable(), state, contents));
        getWorld().setBlock(pos, Blocks.AIR.defaultBlockState(), SILENT_UPDATE);
    }

    @Override
    protected void placeBlock(FabricDestroyedBlock block) {
        getWorld().setBlock(block.pos(), block.state(), SILENT_UPDATE);
        ContainerUtils.restoreContainer(getWorld(), block.pos(), block.contents());
    }

    @Override
    protected void dropContents(FabricDestroyedBlock block) {
        ContainerUtils.dropContents(getWorld(), block.pos(), block.contents());
    }

    @Override
    protected boolean isFree(FabricDestroyedBlock block) {
        BlockState state = getWorld().getBlockState(block.pos());
        return state.isAir() || state.getBlock() instanceof LiquidBlock && !state.getFluidState().isSource();
    }

    @Override
    public void restoreEntity(FabricStoredEntity stored) {
        if (stored.snapshot() == null) {
            return;
        }

        ServerLevel world = getWorld();
        // workaround to avoid crashes
        ListTag list = new ListTag();
        list.add(stored.snapshot());
        CompoundTag root = new CompoundTag();
        root.put(ENTITIES, list);
        ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), root);

        EntityType.loadEntitiesRecursive(input.childrenListOrEmpty(ENTITIES), world, EntitySpawnReason.LOAD).forEach(entity -> {
            entity.setPos(stored.pos().x, stored.pos().y, stored.pos().z);
            world.tryAddFreshEntityWithPassengers(entity);
        });
    }
}
