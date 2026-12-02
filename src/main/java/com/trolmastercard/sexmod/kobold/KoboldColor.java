package com.trolmastercard.sexmod.kobold;

import net.minecraft.ChatFormatting;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/**
 * The kobold/goblin palette (the original's EyeAndKoboldColor): a main (skin) and a secondary (belly, inner parts) colour,
 * the wool colour it matches (egg dyes, tribe markers) and a chat colour. The order is the persisted part-index order.
 */
public enum KoboldColor {
    GREEN(69, 141, 113, 91, 167, 128, DyeColor.CYAN, ChatFormatting.DARK_GREEN),
    YELLOW(241, 177, 77, 255, 226, 170, DyeColor.YELLOW, ChatFormatting.YELLOW),
    RED(230, 27, 57, 253, 232, 239, DyeColor.RED, ChatFormatting.RED),
    PURPLE(196, 148, 207, 246, 188, 96, DyeColor.PURPLE, ChatFormatting.DARK_PURPLE),
    LIGHT_GREEN(170, 208, 47, 230, 214, 104, DyeColor.LIME, ChatFormatting.GREEN),
    OLD_BLUE(173, 138, 128, 118, 151, 180, DyeColor.MAGENTA, ChatFormatting.LIGHT_PURPLE),
    DARK_GREY(92, 92, 110, 198, 193, 165, DyeColor.GRAY, ChatFormatting.DARK_GRAY),
    BROWN(200, 145, 112, 253, 228, 198, DyeColor.BROWN, ChatFormatting.GOLD),
    DARK_BLUE(65, 84, 116, 104, 137, 146, DyeColor.BLUE, ChatFormatting.DARK_BLUE),
    LIGHT_BLUE(100, 163, 206, 138, 235, 242, DyeColor.LIGHT_BLUE, ChatFormatting.DARK_AQUA),
    SILVER(136, 136, 134, 255, 255, 255, DyeColor.WHITE, ChatFormatting.GRAY);

    public static final KoboldColor DEFAULT = PURPLE;

    public final int main;
    public final int secondary;
    public final DyeColor dye;
    public final ChatFormatting chat;

    KoboldColor(int mr, int mg, int mb, int sr, int sg, int sb, DyeColor dye, ChatFormatting chat) {
        this.main = 0xFF000000 | (mr << 16) | (mg << 8) | mb;
        this.secondary = 0xFF000000 | (sr << 16) | (sg << 8) | sb;
        this.dye = dye;
        this.chat = chat;
    }

    public static KoboldColor byName(@Nullable String name) {
        if (name != null) {
            for (KoboldColor color : values()) {
                if (color.name().equals(name)) return color;
            }
        }
        return DEFAULT;
    }

    public static KoboldColor byDye(DyeColor dye) {
        for (KoboldColor color : values()) {
            if (color.dye == dye) return color;
        }
        return DEFAULT;
    }

    public static KoboldColor random(RandomSource random) {
        return values()[random.nextInt(values().length)];
    }
}
