package com.trolmastercard.sexmod.custom;

import com.trolmastercard.sexmod.Main;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The conversation by which a server offers custom models and a client that trusts it fetches them. */
public final class ModelPayloads {
    private ModelPayloads() {}

    /** Server → client: the packs the server has. */
    public record Offer(List<ModelFiles.PackInfo> packs) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = new Type<>(Main.id("models_offer"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ModelFiles.PackInfo> INFO = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), ModelFiles.PackInfo::name, ByteBufCodecs.VAR_INT, ModelFiles.PackInfo::files,
                ByteBufCodecs.VAR_LONG, ModelFiles.PackInfo::size, ByteBufCodecs.VAR_LONG, ModelFiles.PackInfo::hash, ModelFiles.PackInfo::new);
        public static final StreamCodec<RegistryFriendlyByteBuf, Offer> CODEC = INFO.apply(ByteBufCodecs.list(256)).map(Offer::new, Offer::packs);

        @Override
        public Type<Offer> type() {
            return TYPE;
        }
    }

    /** Client → server: send me these packs. */
    public record Request(List<String> names) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Main.id("models_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.<RegistryFriendlyByteBuf, List<String>>of(
                (buffer, names) -> {
                    buffer.writeVarInt(names.size());
                    for (String name : names) buffer.writeUtf(name, 64);
                },
                buffer -> {
                    int count = Math.min(64, buffer.readVarInt());
                    List<String> names = new java.util.ArrayList<>();
                    for (int i = 0; i < count; i++) names.add(buffer.readUtf(64));
                    return names;
                }).map(Request::new, Request::names);

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    /** Server → client: a piece of a file of a pack; {@code last} marks the very last piece of the pack. */
    public record Piece(String pack, String path, long offset, long total, byte[] data, boolean last, long packHash) implements CustomPacketPayload {
        public static final Type<Piece> TYPE = new Type<>(Main.id("models_piece"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Piece> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), Piece::pack, ByteBufCodecs.stringUtf8(400), Piece::path, ByteBufCodecs.VAR_LONG, Piece::offset,
                ByteBufCodecs.VAR_LONG, Piece::total, ByteBufCodecs.byteArray(ModelFiles.CHUNK + 16), Piece::data, ByteBufCodecs.BOOL, Piece::last,
                ByteBufCodecs.VAR_LONG, Piece::packHash, Piece::new);

        @Override
        public Type<Piece> type() {
            return TYPE;
        }
    }
}
