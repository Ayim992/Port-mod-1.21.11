package com.trolmastercard.sexmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: a kobold's or goblin's look from the body sliders: the genes, the colours (kobolds) and the size (kobolds). */
public record SetBodyPayload(int entityId, String dna, String bodyColor, String eyeColor, float size) implements CustomPacketPayload {
    public static final Type<SetBodyPayload> TYPE = new Type<>(Main.id("set_body"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetBodyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetBodyPayload::entityId,
            ByteBufCodecs.stringUtf8(100), SetBodyPayload::dna,
            ByteBufCodecs.stringUtf8(32), SetBodyPayload::bodyColor,
            ByteBufCodecs.stringUtf8(32), SetBodyPayload::eyeColor,
            ByteBufCodecs.FLOAT, SetBodyPayload::size,
            SetBodyPayload::new);

    @Override
    public Type<SetBodyPayload> type() {
        return TYPE;
    }
}
