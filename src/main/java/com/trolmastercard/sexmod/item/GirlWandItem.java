package com.trolmastercard.sexmod.item;

import com.trolmastercard.sexmod.GirlEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The girl wand: right-click a character to open the wardrobe (bone visibility editor). */
public class GirlWandItem extends Item {
    public GirlWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof GirlEntity girl)) return InteractionResult.PASS;
        if (player.level().isClientSide()) GirlEntity.openWardrobe.accept(girl);
        return InteractionResult.SUCCESS;
    }
}
