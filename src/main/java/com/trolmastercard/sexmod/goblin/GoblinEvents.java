package com.trolmastercard.sexmod.goblin;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** A goblin on someone's shoulder follows them through a portal (the original cloned her into the new dimension). */
@EventBusSubscriber(modid = Main.MODID)
public final class GoblinEvents {
    private GoblinEvents() {}

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel to)) return;
        ServerLevel from = to.getServer().getLevel(event.getFrom());
        if (from == null || from == to) return;
        List<GirlEntity> carried = new ArrayList<>();
        for (Entity entity : from.getAllEntities()) {
            if (entity instanceof GirlEntity girl && girl.girlType() == GirlType.GOBLIN && !girl.isRemoved() && !girl.isPlayerForm()
                    && player.getUUID().equals(girl.carrierId()) && girl.goblinBrain().carried()) {
                carried.add(girl);
            }
        }
        for (GirlEntity old : carried) {
            GirlEntity copy = Main.GIRLS.get(GirlType.GOBLIN).get().create(to, EntitySpawnReason.MOB_SUMMONED);
            if (copy == null) continue;
            copy.setPos(player.getX(), player.getY(), player.getZ());
            copy.setDna(old.dna());
            copy.setTamed(true);
            copy.setCarrier(player.getUUID());
            copy.goblinBrain().setMode(GoblinBrain.Mode.SHOULDER);
            old.goblinBrain().setStolen(net.minecraft.world.item.ItemStack.EMPTY);
            old.discard();
            to.addFreshEntity(copy);
        }
    }
}
