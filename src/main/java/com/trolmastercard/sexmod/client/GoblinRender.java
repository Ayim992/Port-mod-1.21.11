package com.trolmastercard.sexmod.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.goblin.GoblinLook;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How a goblin looks (the original's GoblinRenderer): her genes pick the ear type and variants, the hair style and the crown; the
 * hair, skin and eye colours tint the matching bones. The bone tree comes from the model file, because the original picked variants
 * by the order of the child bones (by pivot height).
 */
public final class GoblinRender {
    /** What the renderer needs for one frame. */
    public record Data(Map<String, Integer> tints, Set<String> hidden) {}

    private static final Set<String> SKIN_BONES = Set.of("meatTorso", "meatCheekR", "meatCheekL", "meatFootR", "meatFootL", "meatShinR", "meatShinL", "meatLegL",
            "meatLegR", "nippleR", "nippleL", "preggy", "shoeL", "shoeR", "frontAndInside", "Lside", "Rside", "cheekR", "cheekL", "fuckhole", "head", "nose",
            "neck", "armL", "lowerArmL", "armR", "lowerArmR", "torso", "LegL", "LegR", "shinL", "shinR");
    private static final Set<String> LASH_BONES = Set.of("lashR", "lashL", "closedR", "closedL", "browL", "browR");

    private static Map<String, List<String>> children;
    private static List<String> names;
    private static final Map<String, Data> CACHE = new HashMap<>();

    private GoblinRender() {}

    private static synchronized void load() {
        if (children != null) return;
        Map<String, List<String>> tree = new HashMap<>();
        List<String> all = new ArrayList<>();
        Map<String, Double> pivotY = new HashMap<>();
        Map<String, String> parent = new HashMap<>();
        try (var stream = GoblinRender.class.getResourceAsStream("/assets/sexmod/geckolib/models/goblin/goblin.geo.json")) {
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray bones = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
            for (JsonElement element : bones) {
                JsonObject bone = element.getAsJsonObject();
                String name = bone.get("name").getAsString();
                all.add(name);
                pivotY.put(name, bone.getAsJsonArray("pivot").get(1).getAsDouble());
                if (bone.has("parent")) parent.put(name, bone.get("parent").getAsString());
            }
        } catch (Exception exception) {
            Main.LOGGER.error("Could not read the goblin model", exception);
        }
        for (String name : all) {
            String p = parent.get(name);
            if (p != null) tree.computeIfAbsent(p, key -> new ArrayList<>()).add(name);
        }
        for (List<String> list : tree.values()) list.sort(Comparator.comparingDouble(pivotY::get));
        names = all;
        children = tree;
    }

    private static List<String> kids(String bone) {
        return children.getOrDefault(bone, List.of());
    }

    private static void hideTree(String bone, Set<String> hidden) {
        if (!hidden.add(bone)) return;
        for (String child : kids(bone)) hideTree(child, hidden);
    }

    /** Shows the child at the given position among the sorted children and hides the others; returns the shown one. */
    private static String choose(String bone, int index, Set<String> hidden) {
        List<String> list = kids(bone);
        if (list.isEmpty()) return null;
        int pick = Math.max(0, Math.min(list.size() - 1, index));
        for (int i = 0; i < list.size(); i++) {
            if (i != pick) hideTree(list.get(i), hidden);
        }
        return list.get(pick);
    }

    public static Data read(GirlEntity girl) {
        load();
        String dna = girl.dna().isEmpty() ? GoblinLook.join(new int[GoblinLook.RANGES.length]) : girl.dna();
        return CACHE.computeIfAbsent(dna + "|" + girl.isTribeLeader(), key -> build(GoblinLook.genes(dna)));
    }

    private static Data build(int[] genes) {
        Set<String> hidden = new HashSet<>();
        String left = choose("earL", genes[GoblinLook.EAR_TYPE], hidden);
        if (left != null) {
            String leaf = choose(left, genes[GoblinLook.EAR_L], hidden);
            if (leaf != null) for (String extra : kids(leaf)) hideTree(extra, hidden);
        }
        String right = choose("earR", genes[GoblinLook.EAR_TYPE], hidden);
        if (right != null) {
            String leaf = choose(right, genes[GoblinLook.EAR_R], hidden);
            if (leaf != null) for (String extra : kids(leaf)) hideTree(extra, hidden);
        }
        choose("hair", genes[GoblinLook.HAIR], hidden);
        if (genes[GoblinLook.CROWN] == 0) {
            for (String name : names) {
                if (name.contains("crown")) hideTree(name, hidden);
            }
        }
        int hair = 0xFF000000 | GoblinLook.HAIR_RGB[genes[GoblinLook.HAIR_COLOR]];
        int skin = 0xFF000000 | GoblinLook.SKIN_RGB[genes[GoblinLook.SKIN_COLOR]];
        int eyes = 0xFF000000 | GoblinLook.EYE_RGB[genes[GoblinLook.EYE_COLOR]];
        Map<String, Integer> tints = new HashMap<>();
        for (String name : names) {
            if (hidden.contains(name) || name.contains("band")) continue;
            if (name.contains("eyeColor")) tints.put(name, eyes);
            else if (name.contains("variant") || name.contains("boob")) tints.put(name, skin);
            else if (name.contains("hair")) tints.put(name, hair);
            else if (SKIN_BONES.contains(name)) tints.put(name, skin);
            else if (LASH_BONES.contains(name)) tints.put(name, hair);
        }
        return new Data(tints, hidden);
    }
}
