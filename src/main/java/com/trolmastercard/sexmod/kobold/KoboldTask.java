package com.trolmastercard.sexmod.kobold;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;

/**
 * A work order of a tribe (the original's KoboldTask): fell the tree whose log was marked (one worker) or dig a corridor
 * through the marked block (up to three workers). Only the order is saved; the blocks are worked out again when needed.
 */
public final class KoboldTask {
    public enum Type {
        FALL_TREE(1), MINE(3);

        public final int maxWorkers;

        Type(int maxWorkers) {
            this.maxWorkers = maxWorkers;
        }
    }

    public static final Codec<KoboldTask> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("type").forGetter(task -> task.type.name()),
            BlockPos.CODEC.fieldOf("pos").forGetter(task -> task.pos),
            Codec.STRING.fieldOf("facing").forGetter(task -> task.facing.getName()),
            UUIDUtil.CODEC.listOf().fieldOf("workers").forGetter(task -> new ArrayList<>(task.workers))).apply(instance, KoboldTask::new));

    public final Type type;
    public final BlockPos pos;
    public final Direction facing;
    public final Set<UUID> workers = new LinkedHashSet<>();
    /** Blocks still to break, worked out when the first worker starts (not saved). */
    public transient List<BlockPos> blocks;
    public transient int index;

    public KoboldTask(Type type, BlockPos pos, Direction facing) {
        this.type = type;
        this.pos = pos;
        this.facing = facing;
    }

    private KoboldTask(String type, BlockPos pos, String facing, List<UUID> workers) {
        this(Type.valueOf(type), pos, Direction.byName(facing) == null ? Direction.NORTH : Direction.byName(facing));
        // workers are not kept across a restart: the kobolds pick the work up again
    }

    public boolean hasRoom() {
        return this.workers.size() < this.type.maxWorkers;
    }
}
