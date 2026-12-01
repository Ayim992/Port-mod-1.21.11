package com.trolmastercard.sexmod;

import org.jspecify.annotations.Nullable;

/** The original characters' chat lines for companion events (translation keys from the original lang file). */
public final class GirlDialogue {
    public enum Event { BUSY, FOLLOW, UNFOLLOW, GO_HOME }

    private GirlDialogue() {}

    public static @Nullable String key(GirlType type, Event event) {
        return switch (type) {
            case JENNY -> switch (event) {
                case BUSY -> "jenny.dialogue.busy";
                case FOLLOW -> "jenny.dialogue.followme";
                case UNFOLLOW -> "jenny.dialogue.bye";
                case GO_HOME -> "jenny.dialogue.bye2";
            };
            case ELLIE -> switch (event) {
                case BUSY -> "ellie.dialogue.busy";
                case FOLLOW -> "ellie.dialogue.followme";
                case UNFOLLOW -> "ellie.dialogue.stopfollowme";
                case GO_HOME -> "ellie.dialogue.gohome";
            };
            case BIA -> switch (event) {
                case BUSY -> "bia.dialogue.busy";
                case FOLLOW -> "bia.dialogue.letsgo";
                case UNFOLLOW -> "bia.dialogue.stopfollowme";
                case GO_HOME -> "bia.dialogue.gohome";
            };
            default -> null;
        };
    }
}
