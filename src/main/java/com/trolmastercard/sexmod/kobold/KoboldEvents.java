package com.trolmastercard.sexmod.kobold;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Player.BedSleepingProblem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The tribes' clock: they work by day and sleep at night, and a tribe's beds are theirs. */
@EventBusSubscriber(modid = Main.MODID)
public final class KoboldEvents {
    private KoboldEvents() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != net.minecraft.world.level.Level.OVERWORLD || level.getGameTime() % 20 != 0) return;
        boolean night = level.getDayTime() % 24000L >= 12000L;
        TribeManager manager = TribeManager.get(level);
        for (Tribe tribe : manager.all()) {
            if (tribe.alertTicks > 0) tribe.alertTicks = Math.max(0, tribe.alertTicks - 20);
            boolean rest = tribe.forcedRest != null ? tribe.forcedRest : night;
            if (tribe.resting != rest) {
                tribe.resting = rest;
                if (rest && tribe.master != null && level.getPlayerByUUID(tribe.master) instanceof Player master) {
                    master.displayClientMessage(Component.translatable("kobold.dialogue.resting").withStyle(tribe.chat()), true);
                }
            }
        }
    }

    /** Nobody but the tribe sleeps in the beds the tribe uses. */
    @SubscribeEvent
    public static void onSleep(CanPlayerSleepEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        for (Tribe tribe : TribeManager.get(level).all()) {
            if (tribe.beds.contains(event.getPos())) {
                event.setProblem(BedSleepingProblem.OTHER_PROBLEM);
                return;
            }
        }
    }
}
