package com.trolmastercard.sexmod.galath;

import com.trolmastercard.sexmod.Main;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: the escape minigame is won, Galath lets go (the original's GalathBackOffRapePacket). */
public record EscapePayload() implements CustomPacketPayload {
    public static final EscapePayload INSTANCE = new EscapePayload();
    public static final Type<EscapePayload> TYPE = new Type<>(Main.id("galath_escape"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EscapePayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<EscapePayload> type() {
        return TYPE;
    }
}
