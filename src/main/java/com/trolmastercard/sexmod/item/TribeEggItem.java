package com.trolmastercard.sexmod.item;

import com.trolmastercard.sexmod.kobold.TribeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Right-click a block: a whole new kobold tribe (four kobolds of one colour, the biggest leads) appears there. */
public class TribeEggItem extends Item {
    public TribeEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var spot = context.getClickedPos().relative(context.getClickedFace());
        TribeManager.spawnTribe(level, net.minecraft.world.phys.Vec3.atBottomCenterOf(spot));
        if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
