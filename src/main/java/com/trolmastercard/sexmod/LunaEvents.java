package com.trolmastercard.sexmod;

import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Creepers keep away from Luna, as in the original. */
@EventBusSubscriber(modid = Main.MODID)
public final class LunaEvents {
    private LunaEvents() {}

    @SubscribeEvent
    public static void onCreeperJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Creeper creeper)) return;
        creeper.goalSelector.addGoal(3, new AvoidEntityGoal<>(creeper, GirlEntity.class, 6.0F, 1.0, 1.2,
                other -> other instanceof GirlEntity girl && girl.girlType() == GirlType.LUNA));
    }
}
