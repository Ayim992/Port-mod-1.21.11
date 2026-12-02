package com.trolmastercard.sexmod.item;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.kobold.StaffPayloads;
import com.trolmastercard.sexmod.kobold.Tribe;
import com.trolmastercard.sexmod.kobold.TribeManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;

/**
 * The dragon staff, the tribe-command tool. Right-click a kobold of a tribe nobody owns to claim it (name it); right-click
 * anywhere else to command your tribe. It never places anything and never touches a bed or chest directly: tribe blocks are
 * marked from the command screen.
 */
public class DragonStaffItem extends Item {
    public DragonStaffItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            Tribe tribe = TribeManager.get(server).ofMaster(player.getUUID());
            if (tribe == null) {
                serverPlayer.displayClientMessage(Component.translatable("msg.sexmod.staff_no_tribe"), true);
            } else {
                StaffPayloads.openCommands(serverPlayer, tribe);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var state = context.getLevel().getBlockState(context.getClickedPos());
        if (state.getBlock() instanceof ChestBlock || state.is(BlockTags.BEDS)) return InteractionResult.FAIL; // tribe blocks are marked from the screen
        return this.use(context.getLevel(), context.getPlayer(), context.getHand());
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof GirlEntity kobold) || kobold.girlType() != GirlType.KOBOLD) return InteractionResult.PASS;
        if (player.level() instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            Tribe tribe = TribeManager.get(server).tribe(kobold.tribeId());
            if (tribe == null) {
                serverPlayer.displayClientMessage(Component.translatable("msg.sexmod.kobold_no_tribe"), true);
            } else if (!tribe.claimed()) {
                StaffPayloads.openName(serverPlayer, tribe);
            } else if (player.getUUID().equals(tribe.master)) {
                StaffPayloads.openCommands(serverPlayer, tribe);
            } else {
                serverPlayer.displayClientMessage(Component.translatable("msg.sexmod.tribe_not_yours"), true);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
