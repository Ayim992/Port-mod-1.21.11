package com.trolmastercard.sexmod.worldgen;

import com.trolmastercard.sexmod.Config;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.goblin.GoblinLair;
import com.trolmastercard.sexmod.kobold.TribeManager;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The original's per-chunk generation hooks for what is not a structure: a kobold tribe in 0.4% of new overworld chunks, and one goblin
 * lair attempt per new chunk. New chunks are queued and handled a few at a time once the chunk is fully loaded.
 */
@EventBusSubscriber(modid = Main.MODID)
public final class WorldGenEvents {
    public static final double TRIBE_CHANCE = 0.004;
    private static final int PER_TICK = 2;
    private static final Map<ResourceKey<Level>, ArrayDeque<ChunkPos>> QUEUES = new HashMap<>();

    private WorldGenEvents() {}

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.isNewChunk() || level.dimension() != Level.OVERWORLD) return;
        if (!Config.GENERATE_HOUSES.get() || level.isFlat()) return;
        QUEUES.computeIfAbsent(level.dimension(), key -> new ArrayDeque<>()).add(event.getChunk().getPos());
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ArrayDeque<ChunkPos> queue = QUEUES.get(level.dimension());
        if (queue == null || queue.isEmpty()) return;
        for (int i = 0; i < PER_TICK && !queue.isEmpty(); i++) {
            ChunkPos pos = queue.poll();
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk == null) continue;
            generate(level, pos);
        }
    }

    /** Everything the original did when it populated a chunk. */
    public static void generate(ServerLevel level, ChunkPos pos) {
        var random = level.getRandom();
        if (random.nextDouble() <= TRIBE_CHANCE) {
            int x = pos.getMinBlockX() + 8;
            int z = pos.getMinBlockZ() + 8;
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            BlockPos ground = new BlockPos(x, y - 1, z);
            if (level.getBlockState(ground).getFluidState().isEmpty() && level.getBlockState(ground).blocksMotion()) {
                TribeManager.spawnTribe(level, new Vec3(x + 0.5, y, z + 0.5));
            }
        }
        GoblinLair.tryPlace(level, pos, random);
    }
}
