package com.trolmastercard.sexmod.kobold;

import java.util.Arrays;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * A kobold's genes, the "a-b-c-d-e-f-g-h" part of her look: how many values each gene has, what each one changes, and a check
 * that makes any text a valid set of genes or refuses it.
 */
public final class KoboldGenes {
    /** How many values each gene has. */
    public static final int[] RANGES = {8, 3, 7, 5, 3, 3, 4, 2};
    /** What each gene changes (the original's custom part names). */
    public static final String[] NAMES = {"Up Horns", "Down Horns", "Breasts", "Eyes", "Arm Freckles", "Head Freckles", "Backpack/Tailpack", "Mouth"};

    private KoboldGenes() {}

    public static String random(RandomSource random) {
        int[] genes = new int[RANGES.length];
        for (int i = 0; i < genes.length; i++) genes[i] = random.nextInt(RANGES[i]);
        return join(genes);
    }

    public static String join(int[] genes) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < genes.length; i++) text.append(i == 0 ? "" : "-").append(genes[i]);
        return text.toString();
    }

    /** The genes in the text, each clamped to its range; missing genes are 0. */
    public static int[] parse(String dna) {
        int[] genes = new int[RANGES.length];
        String[] parts = dna.split("-");
        for (int i = 0; i < genes.length && i < parts.length; i++) {
            try {
                genes[i] = Math.max(0, Math.min(RANGES[i] - 1, Integer.parseInt(parts[i].trim())));
            } catch (NumberFormatException ignored) {
                genes[i] = 0;
            }
        }
        return genes;
    }

    /** The text as a clean set of genes, or null when it is not one (wrong count, not numbers, out of range). */
    public static @Nullable String valid(String dna) {
        String[] parts = dna.split("-", -1);
        if (parts.length != RANGES.length) return null;
        int[] genes = new int[RANGES.length];
        for (int i = 0; i < genes.length; i++) {
            try {
                genes[i] = Integer.parseInt(parts[i].trim());
            } catch (NumberFormatException exception) {
                return null;
            }
            if (genes[i] < 0 || genes[i] >= RANGES[i]) return null;
        }
        return join(genes);
    }

    @Override
    public String toString() {
        return "KoboldGenes" + Arrays.toString(RANGES);
    }
}
