package com.trolmastercard.sexmod.custom;

import java.util.function.Consumer;

/** Set by the client entrypoint so the common payload registration does not touch client classes. */
public final class ClientHooks {
    public static Consumer<ModelPayloads.Offer> offer = offer -> {};
    public static Consumer<ModelPayloads.Piece> piece = piece -> {};

    private ClientHooks() {}
}
