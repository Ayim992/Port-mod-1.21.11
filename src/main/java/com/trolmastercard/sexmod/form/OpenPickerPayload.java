package com.trolmastercard.sexmod.form;

import com.trolmastercard.sexmod.Main;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: the horny potion took effect, open the girl picker. */
public record OpenPickerPayload(String currentForm) implements CustomPacketPayload {
    public static final Type<OpenPickerPayload> TYPE = new Type<>(Main.id("open_picker"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenPickerPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), OpenPickerPayload::currentForm,
            OpenPickerPayload::new);

    @Override
    public Type<OpenPickerPayload> type() {
        return TYPE;
    }
}
