package com.trolmastercard.sexmod.wear;

/** How a worn part is lit (the original's LightingType): the world light where she stands, light from in front of her, or none. */
public enum Lighting {
    /** The world light at the character, like everything else. */
    DEFAULT,
    /** The light of the spot just in front of her (the original's look-vector lighting), so a part is not dark because she faces a wall. */
    SEXMOD,
    /** Fully bright. */
    NONE
}
