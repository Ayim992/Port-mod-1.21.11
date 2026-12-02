package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.kobold.KoboldColor;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import software.bernie.geckolib.renderer.base.BoneSnapshots;

/**
 * How a kobold looks: the original's DNA genes pick which horn and freckle variants show and scale the breasts and eyes, the
 * body colour tints the skin bones (main colour) and the belly and inner parts (secondary), the eye colour tints the irises.
 * The bone lists are the original renderer's.
 */
public final class KoboldLook {
    /** Bones tinted with the main (skin) colour. */
    public static final Set<String> MAIN = Set.of("colorSpots", "neck", "head", "snout", "midSectionR", "midSectionL", "innerCheekLR", "innerCheekRR", "gayL", "gayR", "legR", "legL", "shinL", "toesL", "kneeL", "curvesL", "shinR", "toesR", "kneeR", "curvesR", "sideL", "sideR", "hip", "torsoL", "torsoR", "armR", "lowerArmR", "ellbowR", "armL", "lowerArmL", "ellbowL", "hornUL", "hornUR", "tail", "tail2", "tail3", "tail4", "tail5", "hornDL2", "hornDR2", "hornDR3M", "hornDL3M", "frecklesAL1", "frecklesAL2", "frecklesAR1", "frecklesAR2", "frecklesHL1", "frecklesHL2", "frecklesHR1", "frecklesHR2");
    /** Bones tinted with the secondary colour. */
    public static final Set<String> SECONDARY = Set.of("boobR", "boobL", "frontNeck", "Rside", "Lside", "frontAndInside", "innerCheekLL", "innerCheekRL", "layer", "layer2", "down", "down2", "down3", "down4", "down5", "fuckhole", "hornDR3S", "hornDL3S", "assholeCoverUp", "assholeCoverUp2");

    /** What the renderer needs for one frame. */
    public record Data(int[] genes, boolean leader, String clip, boolean egg, Map<String, Integer> tints, float scale) {}

    private static final Pattern HORN = Pattern.compile("^horn([UD])[LR](\\d+)[SM]?$");
    private static final Pattern FRECKLES = Pattern.compile("^freckles([AH])[LR](\\d)$");
    private static final Pattern TONGUE = Pattern.compile("^tounge\\d*$");

    private KoboldLook() {}

    public static Data read(GirlEntity girl, boolean showEgg) {
        int[] genes = new int[8];
        String[] parts = girl.dna().split("-");
        for (int i = 0; i < genes.length && i < parts.length; i++) {
            try {
                genes[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException ignored) {
            }
        }
        KoboldColor body = KoboldColor.byName(girl.bodyColor());
        KoboldColor eyes = KoboldColor.byName(girl.eyeColor());
        Map<String, Integer> tints = new HashMap<>();
        for (String bone : MAIN) tints.put(bone, body.main);
        for (String bone : SECONDARY) tints.put(bone, body.secondary);
        tints.put("irisR", eyes.main);
        tints.put("irisL", eyes.main);
        float scale = girl.girlType().renderScale * (0.7F + 0.3F * (girl.bodySize() / 0.25F));
        return new Data(genes, girl.isTribeLeader(), girl.getAnimation(), showEgg, tints, scale);
    }

    /** Hides the variants that are not this kobold's and shows the special bones when they belong to the scene. */
    public static void adjust(Data data, Collection<String> bones, BoneSnapshots snapshots) {
        boolean oral = data.clip().toLowerCase().startsWith("blowjob");
        boolean payment = data.clip().toLowerCase().startsWith("payment");
        for (String bone : bones) {
            Matcher horn = HORN.matcher(bone);
            if (horn.matches()) {
                int gene = horn.group(1).equals("U") ? data.genes()[0] : data.genes()[1];
                if (Integer.parseInt(horn.group(2)) != gene) snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                continue;
            }
            Matcher freckles = FRECKLES.matcher(bone);
            if (freckles.matches()) {
                int gene = freckles.group(1).equals("A") ? data.genes()[4] : data.genes()[5];
                if (Integer.parseInt(freckles.group(2)) != gene) snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                continue;
            }
            if (TONGUE.matcher(bone).matches()) {
                if (!oral) snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                continue;
            }
            switch (bone) {
                case "crown" -> {
                    if (!data.leader()) snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                }
                case "egg" -> {
                    if (!data.egg()) snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                }
                case "backpack" -> {
                    if (!payment && data.genes()[6] != 0 && data.genes()[6] != 1) snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                }
                case "tailpack" -> {
                    if (!payment && data.genes()[6] != 1 && data.genes()[6] != 2) snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                }
                case "boobL", "boobR" -> {
                    float k = 0.75F + data.genes()[2] * 0.1F;
                    snapshots.ifPresent(bone, s -> s.setScale(k, k, k));
                }
                case "eyeL", "eyeR" -> {
                    float k = 1.0F + data.genes()[3] * 0.05F;
                    snapshots.ifPresent(bone, s -> s.setScale(k, k, k));
                }
                case "hornDR11", "hornDL21" -> snapshots.ifPresent(bone, s -> s.skipRender(true).skipChildrenRender(true));
                default -> {}
            }
        }
    }
}
