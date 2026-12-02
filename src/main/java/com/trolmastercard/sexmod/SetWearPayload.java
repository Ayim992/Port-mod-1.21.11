package com.trolmastercard.sexmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: the wear parts a character has on, comma separated names. */
public record SetWearPayload(int entityId, String parts) implements CustomPacketPayload {
    public static final Type<SetWearPayload> TYPE = new Type<>(Main.id("set_wear"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetWearPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetWearPayload::entityId,
            ByteBufCodecs.stringUtf8(1000), SetWearPayload::parts,
            SetWearPayload::new);

    @Override
    public Type<SetWearPayload> type() {
        return TYPE;
    }
}
