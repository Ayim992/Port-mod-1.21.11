package com.trolmastercard.sexmod.item;

import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.kobold.KoboldColor;
import com.trolmastercard.sexmod.kobold.KoboldEggEntity;
import com.trolmastercard.sexmod.registry.ModComponents;
import com.trolmastercard.sexmod.registry.ModComponents.EggData;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.Nullable;

/** A kobold egg: placed on a block it becomes an egg entity that hatches after ten minutes into a member of the egg's tribe. */
public class KoboldEggItem extends Item {
    public KoboldEggItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(KoboldColor color, @Nullable UUID tribe) {
        ItemStack stack = new ItemStack(Main.KOBOLD_EGG.get());
        stack.set(ModComponents.EGG.get(), new EggData(color.name(), Optional.ofNullable(tribe)));
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        EggData data = context.getItemInHand().getOrDefault(ModComponents.EGG.get(), new EggData(KoboldColor.DEFAULT.name(), Optional.empty()));
        BlockPos at = context.getClickedPos().relative(context.getClickedFace());
        KoboldEggEntity egg = Main.KOBOLD_EGG_ENTITY.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (egg == null) return InteractionResult.FAIL;
        egg.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, context.getRotation(), 0.0F);
        egg.setColor(KoboldColor.byName(data.color()));
        egg.setTribe(data.tribe().orElse(null));
        level.addFreshEntity(egg);
        if (context.getPlayer() == null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
