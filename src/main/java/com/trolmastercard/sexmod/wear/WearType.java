package com.trolmastercard.sexmod.wear;

import org.jspecify.annotations.Nullable;

/** Where a worn part sits on a character: one of the five anchor bones every model has, or any bone the part names. */
public enum WearType {
    HEAD("customHead"),
    FOOT_L("customShoeL"),
    FOOT_R("customShoeR"),
    HAND_L("customHandL"),
    HAND_R("customHandR"),
    CUSTOM_BONE(null);

    /** The anchor bone in the character's model; null for {@link #CUSTOM_BONE}, which names its own. */
    public final @Nullable String bone;

    WearType(@Nullable String bone) {
        this.bone = bone;
    }
}
