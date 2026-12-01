package com.trolmastercard.sexmod;

import org.jspecify.annotations.Nullable;

/** The original characters' chat lines for companion and bed events (translation keys from the original lang file). */
public final class GirlDialogue {
    public enum Event { BUSY, FOLLOW, UNFOLLOW, GO_HOME, NO_BED, BED_BLOCKED }

    private GirlDialogue() {}

    public static @Nullable String key(GirlType type, Event event) {
        return switch (type) {
            case JENNY -> switch (event) {
                case BUSY -> "jenny.dialogue.busy";
                case FOLLOW -> "jenny.dialogue.followme";
                case UNFOLLOW -> "jenny.dialogue.bye";
                case GO_HOME -> "jenny.dialogue.bye2";
                case NO_BED -> "jenny.dialogue.nobedinsight";
                case BED_BLOCKED -> "jenny.dialogue.bedobscured";
            };
            case ELLIE -> switch (event) {
                case BUSY -> "ellie.dialogue.busy";
                case FOLLOW -> "ellie.dialogue.followme";
                case UNFOLLOW -> "ellie.dialogue.stopfollowme";
                case GO_HOME -> "ellie.dialogue.gohome";
                case NO_BED, BED_BLOCKED -> null;
            };
            case BIA -> switch (event) {
                case BUSY -> "bia.dialogue.busy";
                case FOLLOW -> "bia.dialogue.letsgo";
                case UNFOLLOW -> "bia.dialogue.stopfollowme";
                case GO_HOME -> "bia.dialogue.gohome";
                case NO_BED -> "jenny.dialogue.nobedinsight";
                case BED_BLOCKED -> "jenny.dialogue.bedobscured";
            };
            case LUNA -> switch (event) {
                case NO_BED -> "luna.dialogue.nobed";
                case BED_BLOCKED -> "luna.dialogue.bedobscured";
                default -> null;
            };
            default -> null;
        };
    }
}
