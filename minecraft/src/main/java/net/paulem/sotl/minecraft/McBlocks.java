package net.paulem.sotl.fabric;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.paulem.sotl.common.language.BlockName;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class FabricBlocks {
    private FabricBlocks() {
    }

    private static final Map<Block, BlockName> NAMES = new ConcurrentHashMap<>();

    public static BlockName name(Block block) {
        return NAMES.computeIfAbsent(block,
                b -> new BlockName(BuiltInRegistries.BLOCK.getKey(b).getPath(), b.getDescriptionId()));
    }
}
