package com.trolmastercard.sexmod.registry;

import com.trolmastercard.sexmod.Main;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The horny potion: a short-lived marker effect that makes scenes free and opens the girl picker. */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Main.MODID);
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, Main.MODID);

    /** Original colour 16736968 (0xFF4848). Duration 3600 ticks; the original removes it again after 100 ticks. */
    public static final DeferredHolder<MobEffect, MobEffect> HORNY = EFFECTS.register("horny",
            () -> new MobEffect(MobEffectCategory.NEUTRAL, 0xFF4848) {});

    public static final DeferredHolder<Potion, Potion> HORNY_POTION = POTIONS.register("horny",
            () -> new Potion("horny", new MobEffectInstance(HORNY, 3600), new MobEffectInstance(MobEffects.NAUSEA, 200, 1)));

    private ModEffects() {}

    @EventBusSubscriber(modid = Main.MODID)
    public static final class Brewing {
        /** Mundane potion + a red flower (poppy), as in the original. */
        @SubscribeEvent
        public static void register(RegisterBrewingRecipesEvent event) {
            event.getBuilder().addMix(Potions.MUNDANE, Items.POPPY, HORNY_POTION);
        }
    }
}
