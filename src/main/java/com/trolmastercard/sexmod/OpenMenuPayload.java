package com.trolmastercard.sexmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: open a character's action menu (Allie, once her summon intro has finished). */
public record OpenMenuPayload(int entityId) implements CustomPacketPayload {
    public static final Type<OpenMenuPayload> TYPE = new Type<>(Main.id("open_menu"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenMenuPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenMenuPayload::entityId,
            OpenMenuPayload::new);

    @Override
    public Type<OpenMenuPayload> type() {
        return TYPE;
    }
}
