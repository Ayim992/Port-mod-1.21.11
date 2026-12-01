package com.trolmastercard.sexmod.form;

import com.trolmastercard.sexmod.Main;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: the chosen girl type id, or "" to turn back into a player. */
public record PickFormPayload(String form) implements CustomPacketPayload {
    public static final Type<PickFormPayload> TYPE = new Type<>(Main.id("pick_form"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PickFormPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), PickFormPayload::form,
            PickFormPayload::new);

    @Override
    public Type<PickFormPayload> type() {
        return TYPE;
    }
}
