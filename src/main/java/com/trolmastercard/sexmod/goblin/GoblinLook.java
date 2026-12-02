package com.trolmastercard.sexmod.goblin;

import net.minecraft.util.RandomSource;

/**
 * A goblin's genes (the original's model code): ear type, left and right ear variant, left and right ear extras, hair
 * style, hair colour, skin colour, eye colour and whether she wears a crown, as "a-b-c-d-e-f-g-h-i-j".
 */
public final class GoblinLook {
    /** How many values each gene has. */
    public static final int[] RANGES = {4, 3, 3, 16, 16, 6, 8, 5, 6, 2};
    public static final int EAR_TYPE = 0;
    public static final int EAR_L = 1;
    public static final int EAR_R = 2;
    public static final int EXTRA_L = 3;
    public static final int EXTRA_R = 4;
    public static final int HAIR = 5;
    public static final int HAIR_COLOR = 6;
    public static final int SKIN_COLOR = 7;
    public static final int EYE_COLOR = 8;
    public static final int CROWN = 9;

    /** The hair, skin and eye colours (the original's HairColor, SkinColor and EyeColor), as 0xRRGGBB. */
    public static final int[] HAIR_RGB = {0x67277B, 0xFB9938, 0x1E2126, 0x5853BA, 0x3F2322, 0xF7666D, 0xF14531, 0x4B8F6A};
    public static final int[] SKIN_RGB = {0xD5EF96, 0xBDA55B, 0xA0B787, 0xEAB066, 0xBBCBFC};
    public static final int[] EYE_RGB = {0xFF0000, 0x841E9C, 0xF3F700, 0x693C09, 0x00CED9, 0x0000FF};

    private GoblinLook() {}

    public static int[] genes(String dna) {
        int[] genes = new int[RANGES.length];
        String[] parts = dna.split("-");
        for (int i = 0; i < genes.length && i < parts.length; i++) {
            try {
                genes[i] = Math.max(0, Math.min(RANGES[i] - 1, Integer.parseInt(parts[i].trim())));
            } catch (NumberFormatException ignored) {
            }
        }
        return genes;
    }

    public static String join(int[] genes) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < genes.length; i++) {
            if (i > 0) text.append('-');
            text.append(genes[i]);
        }
        return text.toString();
    }

    /** A wild goblin's genes: every gene rolled within its range (no crown). */
    public static String randomDna(RandomSource random) {
        int[] genes = new int[RANGES.length];
        for (int i = 0; i < genes.length - 1; i++) genes[i] = random.nextInt(RANGES[i]);
        return join(genes);
    }

    /** Guards and thieves look like their queen: the same ears (seed 7 instead of 8), hair, skin and eyes. */
    public static String clanDna(String queenDna) {
        int[] queen = genes(queenDna.isEmpty() ? GoblinQueen.QUEEN_DNA : queenDna);
        return join(new int[] {3, 2, 2, 7, 7, 5, 7, queen[SKIN_COLOR], 5, 0});
    }
}
