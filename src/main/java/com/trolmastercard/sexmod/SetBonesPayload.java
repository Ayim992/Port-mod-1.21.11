package com.trolmastercard.sexmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: the bones the wardrobe hides on a character, comma separated. */
public record SetBonesPayload(int entityId, String hidden) implements CustomPacketPayload {
    public static final Type<SetBonesPayload> TYPE = new Type<>(Main.id("set_bones"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetBonesPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetBonesPayload::entityId,
            ByteBufCodecs.stringUtf8(8000), SetBonesPayload::hidden,
            SetBonesPayload::new);

    @Override
    public Type<SetBonesPayload> type() {
        return TYPE;
    }
}
