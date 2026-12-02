package com.trolmastercard.sexmod.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trolmastercard.sexmod.Main;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item data components that replace the original's NBT tags. */
public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Main.MODID);

    /** Number of times an Allies lamp has been rubbed (original NBT "sexmodUses"). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LAMP_USES = COMPONENTS.registerComponentType("lamp_uses",
            builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** The soul a Galath coin is bound to: her master and the health she had when she last went back into the coin. */
    public record GalathSoul(UUID owner, float health, boolean mang) {
        public GalathSoul(UUID owner, float health) {
            this(owner, health, false);
        }

        public static final Codec<GalathSoul> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(GalathSoul::owner),
                Codec.FLOAT.fieldOf("health").forGetter(GalathSoul::health),
                Codec.BOOL.optionalFieldOf("mang", false).forGetter(GalathSoul::mang)).apply(instance, GalathSoul::new));
        public static final StreamCodec<ByteBuf, GalathSoul> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, GalathSoul::owner, ByteBufCodecs.FLOAT, GalathSoul::health, ByteBufCodecs.BOOL, GalathSoul::mang, GalathSoul::new);
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GalathSoul>> GALATH_SOUL = COMPONENTS.registerComponentType("galath_soul",
            builder -> builder.persistent(GalathSoul.CODEC).networkSynchronized(GalathSoul.STREAM_CODEC));

    /** A kobold egg's colour and the tribe it was laid for. */
    public record EggData(String color, java.util.Optional<UUID> tribe) {
        public static final Codec<EggData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("color").forGetter(EggData::color),
                UUIDUtil.CODEC.optionalFieldOf("tribe").forGetter(EggData::tribe)).apply(instance, EggData::new));
        public static final StreamCodec<ByteBuf, EggData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, EggData::color, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), EggData::tribe, EggData::new);
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EggData>> EGG = COMPONENTS.registerComponentType("kobold_egg",
            builder -> builder.persistent(EggData.CODEC).networkSynchronized(EggData.STREAM_CODEC));

    private ModComponents() {}
}
