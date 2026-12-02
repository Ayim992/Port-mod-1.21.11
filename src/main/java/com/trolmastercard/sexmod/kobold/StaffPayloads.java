package com.trolmastercard.sexmod.kobold;

import com.trolmastercard.sexmod.Main;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/** The dragon staff's conversation between client and server: which screen to open, and what the player picked there. */
public final class StaffPayloads {
    public static final int OPEN_NAME = 0;
    public static final int OPEN_COMMANDS = 1;

    public static final int CLAIM = 0;
    public static final int MARK = 1;
    public static final int FOLLOW = 2;
    public static final int FELL_TREE = 3;
    public static final int MINE = 4;
    public static final int CANCEL = 5;
    public static final int EGG = 6;

    public record Open(int kind, UUID tribe, String summary) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(Main.id("staff_open"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Open::kind, UUIDUtil.STREAM_CODEC, Open::tribe,
                ByteBufCodecs.STRING_UTF8, Open::summary, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Command(int command, UUID tribe, BlockPos pos, int facing, String text) implements CustomPacketPayload {
        public static final Type<Command> TYPE = new Type<>(Main.id("staff_command"));
        public static final StreamCodec<ByteBuf, Command> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Command::command, UUIDUtil.STREAM_CODEC, Command::tribe,
                BlockPos.STREAM_CODEC, Command::pos, ByteBufCodecs.VAR_INT, Command::facing, ByteBufCodecs.STRING_UTF8, Command::text, Command::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server → client while the dragon staff is in hand: the colour of each member of the holder's tribe, for the sparks that orbit the staff's crystal. */
    public record Ring(int[] colors) implements CustomPacketPayload {
        public static final Type<Ring> TYPE = new Type<>(Main.id("staff_ring"));
        public static final StreamCodec<ByteBuf, Ring> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)), ring -> java.util.Arrays.stream(ring.colors).boxed().toList(),
                list -> new Ring(list.stream().mapToInt(Integer::intValue).toArray()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** What the client last heard about the tribe ring (set by the client entrypoint). */
    public static volatile int[] ringColors = new int[0];

    /** Sends the tribe's member colours to a player who holds the staff. */
    public static void sendRing(ServerPlayer player, ServerLevel level) {
        Tribe tribe = TribeManager.get(level).ofMaster(player.getUUID());
        java.util.List<Integer> colors = new java.util.ArrayList<>();
        if (tribe != null) {
            for (UUID member : tribe.members) {
                if (colors.size() >= 64) break;
                if (level.getEntity(member) instanceof com.trolmastercard.sexmod.GirlEntity kobold && kobold.isAlive()) colors.add(KoboldColor.byName(kobold.bodyColor()).dye.getTextureDiffuseColor() & 0xFFFFFF);
            }
        }
        if (player.connection != null && player.connection.hasChannel(Ring.TYPE)) PacketDistributor.sendToPlayer(player, new Ring(colors.stream().mapToInt(Integer::intValue).toArray()));
    }

    /** Client hook set by the client entrypoint. */
    public static java.util.function.Consumer<Open> openScreen = open -> {};

    private StaffPayloads() {}

    public static void openName(ServerPlayer player, Tribe tribe) {
        send(player, new Open(OPEN_NAME, tribe.id, ""));
    }

    public static void openCommands(ServerPlayer player, Tribe tribe) {
        send(player, new Open(OPEN_COMMANDS, tribe.id, summary(player.level() instanceof ServerLevel level ? level : null, tribe)));
    }

    private static void send(ServerPlayer player, Open open) {
        if (player.connection != null && player.connection.hasChannel(Open.TYPE)) PacketDistributor.sendToPlayer(player, open);
    }

    public static String summary(@Nullable ServerLevel level, Tribe tribe) {
        return tribe.name + "|" + tribe.members.size() + "|" + tribe.bedCount() + "|" + tribe.chests.size() + "|" + tribe.follow + "|" + tribe.tasks.size();
    }

    // --- server side: what the player picked ----------------------------------------------------------

    public static void handle(ServerPlayer player, Command command) {
        if (!(player.level() instanceof ServerLevel level)) return;
        if (!player.getMainHandItem().is(Main.DRAGON_STAFF.get()) && !player.getOffhandItem().is(Main.DRAGON_STAFF.get())) return;
        TribeManager manager = TribeManager.get(level);
        Tribe tribe = manager.tribe(command.tribe());
        if (tribe == null) return;
        if (command.command() == CLAIM) {
            if (TribeManager.claim(level, player, tribe, command.text())) StaffPayloads.openCommands(player, tribe);
            return;
        }
        if (!player.getUUID().equals(tribe.master)) return;
        switch (command.command()) {
            case MARK -> mark(player, level, tribe, command.pos());
            case FOLLOW -> {
                tribe.follow = !tribe.follow;
                player.displayClientMessage(Component.translatable(tribe.follow ? "msg.sexmod.tribe_follows" : "msg.sexmod.tribe_stays").withStyle(tribe.chat()), true);
            }
            case FELL_TREE -> order(player, level, tribe, KoboldTask.Type.FALL_TREE, command.pos(), Direction.from3DDataValue(command.facing()));
            case MINE -> order(player, level, tribe, KoboldTask.Type.MINE, command.pos(), Direction.from3DDataValue(command.facing()));
            case CANCEL -> {
                tribe.tasks.removeIf(task -> task.pos.equals(command.pos()));
                player.displayClientMessage(Component.translatable("msg.sexmod.task_cancelled"), true);
            }
            case EGG -> {
                ItemStack egg = com.trolmastercard.sexmod.item.KoboldEggItem.create(tribe.color, tribe.id);
                if (!player.getInventory().add(egg)) player.drop(egg, false);
            }
            default -> {}
        }
        manager.setDirty();
        openCommands(player, tribe);
    }

    private static void mark(ServerPlayer player, ServerLevel level, Tribe tribe, BlockPos pos) {
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 48.0 * 48.0) return;
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.BEDS)) {
            BlockPos other = pos.relative(net.minecraft.world.level.block.BedBlock.getConnectedDirection(state));
            if (tribe.beds.remove(pos)) {
                tribe.beds.remove(other);
                player.displayClientMessage(Component.translatable("msg.sexmod.bed_unmarked"), true);
            } else {
                tribe.beds.add(pos);
                tribe.beds.add(other);
                player.displayClientMessage(Component.translatable("msg.sexmod.bed_marked", tribe.bedCount(), tribe.members.size()), true);
            }
        } else if (state.getBlock() instanceof ChestBlock) {
            if (tribe.chests.remove(pos)) {
                player.displayClientMessage(Component.translatable("msg.sexmod.chest_unmarked"), true);
            } else {
                tribe.chests.add(pos);
                player.displayClientMessage(Component.translatable("msg.sexmod.chest_marked"), true);
            }
        } else {
            player.displayClientMessage(Component.translatable("msg.sexmod.mark_what"), true);
        }
    }

    private static void order(ServerPlayer player, ServerLevel level, Tribe tribe, KoboldTask.Type type, BlockPos pos, Direction facing) {
        if (!tribe.hasBedsForAll()) {
            player.displayClientMessage(Component.translatable("msg.sexmod.tribe_needs_beds", tribe.bedCount(), tribe.members.size()), false);
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (type == KoboldTask.Type.FALL_TREE && !state.is(BlockTags.LOGS)) {
            player.displayClientMessage(Component.translatable("msg.sexmod.not_a_log"), true);
            return;
        }
        if (type == KoboldTask.Type.MINE && (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F)) {
            player.displayClientMessage(Component.translatable("msg.sexmod.cannot_mine"), true);
            return;
        }
        for (KoboldTask existing : tribe.tasks) {
            if (existing.pos.equals(pos)) return;
        }
        tribe.tasks.add(new KoboldTask(type, pos, facing.getAxis().isHorizontal() ? facing : Direction.NORTH));
        player.displayClientMessage(Component.translatable(type == KoboldTask.Type.FALL_TREE ? "msg.sexmod.task_tree" : "msg.sexmod.task_mine"), true);
    }
}
