package com.trolmastercard.sexmod.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trolmastercard.sexmod.Config;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * A girl's house: places one of the original structure templates on flat enough ground (or on the water
 * surface for Luna's). The templates carry the girl as an embedded entity, as in the original.
 */
public final class GirlHouseStructure extends Structure {
    public static final MapCodec<GirlHouseStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            Identifier.CODEC.fieldOf("template").forGetter(structure -> structure.template),
            Codec.INT.optionalFieldOf("max_height_diff", 2).forGetter(structure -> structure.maxHeightDiff),
            Codec.BOOL.optionalFieldOf("on_water", false).forGetter(structure -> structure.onWater)
    ).apply(instance, GirlHouseStructure::new));

    private final Identifier template;
    private final int maxHeightDiff;
    private final boolean onWater;

    public GirlHouseStructure(StructureSettings settings, Identifier template, int maxHeightDiff, boolean onWater) {
        super(settings);
        this.template = template;
        this.maxHeightDiff = maxHeightDiff;
        this.onWater = onWater;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!Config.GENERATE_HOUSES.get()) return Optional.empty();
        StructureTemplate structureTemplate = context.structureTemplateManager().getOrCreate(this.template);
        Rotation rotation = Rotation.getRandom(context.random());
        Vec3i size = structureTemplate.getSize(rotation);
        ChunkPos chunk = context.chunkPos();
        int x0 = chunk.getMiddleBlockX() - size.getX() / 2;
        int z0 = chunk.getMiddleBlockZ() - size.getZ() / 2;
        int x1 = x0 + size.getX() - 1;
        int z1 = z0 + size.getZ() - 1;
        int[][] samples = {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}, {(x0 + x1) / 2, (z0 + z1) / 2}};
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int[] sample : samples) {
            int height = context.chunkGenerator().getFirstOccupiedHeight(sample[0], sample[1],
                    Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
            low = Math.min(low, height);
            high = Math.max(high, height);
        }
        if (high - low > this.maxHeightDiff) return Optional.empty();
        int centerX = (x0 + x1) / 2;
        int centerZ = (z0 + z1) / 2;
        var column = context.chunkGenerator().getBaseColumn(centerX, centerZ, context.heightAccessor(), context.randomState());
        boolean liquid = !column.getBlock(low - 1).getFluidState().isEmpty();
        if (liquid != this.onWater) return Optional.empty();
        BlockPos origin = new BlockPos(x0, low, z0);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(
                new GirlHousePiece(context.structureTemplateManager(), this.template, origin, rotation))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.GIRL_HOUSE.get();
    }
}
