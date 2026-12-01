package com.trolmastercard.sexmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: the partner's meter is full and they pressed Jump: go to the scene's final stage. */
public record FinishScenePayload() implements CustomPacketPayload {
    public static final FinishScenePayload INSTANCE = new FinishScenePayload();
    public static final Type<FinishScenePayload> TYPE = new Type<>(Main.id("finish_scene"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FinishScenePayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<FinishScenePayload> type() {
        return TYPE;
    }
}
