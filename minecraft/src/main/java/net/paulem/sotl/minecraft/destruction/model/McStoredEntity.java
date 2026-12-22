package net.paulem.sotl.minecraft.destruction.model;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.paulem.sotl.common.destruction.model.StoredEntity;

public record McStoredEntity(CompoundTag snapshot, Vec3 pos) implements StoredEntity {
}
