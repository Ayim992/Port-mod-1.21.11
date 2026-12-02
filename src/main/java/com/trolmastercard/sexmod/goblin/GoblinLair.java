package com.trolmastercard.sexmod.goblin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jspecify.annotations.Nullable;

/**
 * Goblin lairs (the original's generateChunk): in solid rock beside a cave, a sealed 11x8x11 throne room with a queen on her throne.
 * The original tried one random spot per new chunk, inside the chunk; so does this, from {@link com.trolmastercard.sexmod.worldgen.WorldGenEvents}.
 * The lairs found are remembered for /locatenearestgoblinlair.
 */
@EventBusSubscriber(modid = Main.MODID)
public final class GoblinLair extends SavedData {
    public static final Identifier TEMPLATE = Main.id("goblin");
    public static final Codec<GoblinLair> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.listOf().fieldOf("lairs").forGetter(data -> data.lairs)).apply(instance, GoblinLair::new));
    public static final SavedDataType<GoblinLair> TYPE = new SavedDataType<>("sexmod_goblin_lairs", GoblinLair::new, CODEC);

    private final List<BlockPos> lairs = new ArrayList<>();

    public GoblinLair() {}

    private GoblinLair(List<BlockPos> loaded) {
        this.lairs.addAll(loaded);
    }

    public static GoblinLair get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<BlockPos> lairs() {
        return this.lairs;
    }

    public void add(BlockPos pos) {
        for (BlockPos known : this.lairs) {
            if (known.distSqr(pos) < 4.0) return;
        }
        this.lairs.add(pos);
        this.setDirty();
    }

    public @Nullable BlockPos nearest(BlockPos from) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos lair : this.lairs) {
            double distance = lair.distSqr(from);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = lair;
            }
        }
        return best;
    }

    private static boolean solid(BlockState state) {
        return !state.isAir() && state.blocksMotion() && state.getFluidState().isEmpty();
    }

    /**
     * Looks for a lair spot in the chunk: a 12x8x12 block of rock with a solid floor and ceiling, one to four cave openings in
     * the ring around it, then builds the room facing the opening. Returns the queen when one was made.
     */
    public static @Nullable GirlEntity tryPlace(ServerLevel level, ChunkPos chunk, RandomSource random) {
        int minY = level.getMinY() + 2;
        int maxY = Math.min(255, level.getMaxY() - 9);
        if (maxY <= minY) return null;
        BlockPos origin = new BlockPos(chunk.getMinBlockX() + 3, minY + random.nextInt(maxY - minY), chunk.getMinBlockZ() + 3);
        return tryPlaceAt(level, origin, random);
    }

    public static @Nullable GirlEntity tryPlaceAt(ServerLevel level, BlockPos origin, RandomSource random) {
        List<BlockPos> spots = new ArrayList<>();
        for (int x = 0; x <= 11; x++) {
            for (int y = -1; y <= 6; y++) {
                for (int z = 0; z <= 11; z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!solid(state) && (y == -1 || y == 6)) return null;
                    if ((x == 0 || x == 11 || z == 0 || z == 11) && y == 0 && state.isAir() && level.getBlockState(pos.above()).isAir()) spots.add(pos);
                }
            }
        }
        if (spots.isEmpty() || spots.size() > 4) return null;
        BlockPos center = origin.offset(6, 0, 6);
        BlockPos candidate = null;
        for (BlockPos spot : spots) {
            BlockPos relative = spot.subtract(center);
            int ax = Math.abs(relative.getX());
            int az = Math.abs(relative.getZ());
            if (ax != az && ax != az - 1 && ax - 1 != az) {
                candidate = relative;
                break;
            }
        }
        if (candidate == null) return null;
        Rotation rotation;
        Vec3 seat;
        BlockPos shift;
        float yaw;
        if (candidate.getZ() == -6) {
            rotation = Rotation.NONE;
            seat = GoblinQueen.THRONE_YAW_180;
            shift = BlockPos.ZERO;
            yaw = 180.0F;
        } else if (candidate.getX() == 5) {
            rotation = Rotation.CLOCKWISE_90;
            seat = GoblinQueen.THRONE_YAW_NEG_90;
            shift = new BlockPos(10, 0, 0);
            yaw = -90.0F;
        } else if (candidate.getZ() == 5) {
            rotation = Rotation.CLOCKWISE_180;
            seat = GoblinQueen.THRONE_YAW_0;
            shift = new BlockPos(10, 0, 10);
            yaw = 0.0F;
        } else {
            rotation = Rotation.COUNTERCLOCKWISE_90;
            seat = GoblinQueen.THRONE_YAW_90;
            shift = new BlockPos(0, 0, 10);
            yaw = 90.0F;
        }
        var template = level.getServer().getStructureManager().get(TEMPLATE);
        if (template.isEmpty()) {
            Main.LOGGER.error("The goblin lair template {} is missing", TEMPLATE);
            return null;
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        BlockPos at = origin.offset(0, -1, 0).offset(shift);
        template.get().placeInWorld(level, at, at, settings, random, 2);
        Vec3 throne = new Vec3(origin.getX() + seat.x + 0.5, origin.getY() + seat.y, origin.getZ() + seat.z + 0.5);
        GirlEntity queen = Main.GIRLS.get(GirlType.GOBLIN).get().create(level, EntitySpawnReason.STRUCTURE);
        if (queen == null) return null;
        queen.goblinBrain().queen().crown(throne, yaw);
        level.addFreshEntity(queen);
        get(level).add(BlockPos.containing(throne));
        return queen;
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("locatenearestgoblinlair").executes(context -> {
            CommandSourceStack source = context.getSource();
            ServerLevel level = source.getLevel();
            if (level.dimension() != Level.OVERWORLD) {
                Component where = level.dimension() == Level.NETHER ? Component.translatable("msg.sexmod.lair.nether").withStyle(ChatFormatting.RED)
                        : Component.translatable("msg.sexmod.lair.end").withStyle(ChatFormatting.DARK_PURPLE);
                source.sendSuccess(() -> where.copy().withStyle(ChatFormatting.YELLOW), false);
                return 0;
            }
            BlockPos lair = get(level).nearest(BlockPos.containing(source.getPosition()));
            if (lair == null) {
                source.sendSuccess(() -> Component.translatable("msg.sexmod.lair.none").withStyle(ChatFormatting.RED), false);
                return 0;
            }
            source.sendSuccess(() -> Component.translatable("msg.sexmod.lair.found", Component.literal(String.valueOf(lair.getX())).withStyle(ChatFormatting.RED),
                    Component.literal(String.valueOf(lair.getY())).withStyle(ChatFormatting.GREEN), Component.literal(String.valueOf(lair.getZ())).withStyle(ChatFormatting.BLUE))
                    .withStyle(ChatFormatting.YELLOW), false);
            return 1;
        }));
    }
}
