package com.trolmastercard.sexmod.registry;

import com.mojang.serialization.Codec;
import com.trolmastercard.sexmod.Main;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item data components that replace the original's NBT tags. */
public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Main.MODID);

    /** Number of times an Allies lamp has been rubbed (original NBT "sexmodUses"). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LAMP_USES = COMPONENTS.registerComponentType("lamp_uses",
            builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    private ModComponents() {}
}
