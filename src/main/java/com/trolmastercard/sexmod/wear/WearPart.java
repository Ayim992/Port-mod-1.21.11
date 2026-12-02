package com.trolmastercard.sexmod.wear;

import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * One wearable part, read from its {@code .cfg}: a name, where it sits, which characters can wear it, how it is lit, the bones of
 * the character it hides, and whether it also shows while she is nude. The part's geometry is {@code wear/<name>} in the models
 * and its picture {@code textures/wear/<name>.png}.
 */
public record WearPart(String name, WearType type, @Nullable String customBone, Set<String> girls, Lighting lighting, List<String> bonesToHide,
        boolean enableWhenNude, String author, float guiScale, float guiOffset, String version) {
    /** The bone of the character this part is fastened to. */
    public @Nullable String anchorBone() {
        return this.type == WearType.CUSTOM_BONE ? this.customBone : this.type.bone;
    }

    /** Whether the part fits the character (an empty list means every character). */
    public boolean fits(String girlId) {
        return this.girls.isEmpty() || this.girls.contains(girlId);
    }

    /** Whether the part is worn at all: always while she is dressed, while she is nude only if the part says so. */
    public boolean shownWhen(boolean dressed) {
        return dressed || this.enableWhenNude;
    }
}
