package com.trolmastercard.sexmod.reskin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Decides where each file of a pack goes. A resource-pack layout pack ({@code assets/sexmod/geo|textures|animations/...}, at any
 * depth) replaces the same files the characters already use; that is how a reskin changes a character without touching the
 * player's folders. Anything else in the archive (language files, sounds, structures, GUI pictures, old {@code .cfg} files) is
 * not part of a reskin and is left out. Nothing here touches Minecraft.
 */
public final class ReskinApplier {
    public enum Kind { GEO, TEXTURE, ANIMATION, WEAR_CFG }

    /** One file to serve: read {@link #name} from the archive and serve it as {@link #path} under {@code assets/sexmod/}. */
    public record Op(String name, String path, Kind kind, @Nullable String girl) {}

    private static final String ANCHOR = "assets/sexmod/";

    private ReskinApplier() {}

    /** The files of a pack to serve, with each one's place in this port's asset layout. */
    public static List<Op> plan(ReskinEntry entry) {
        List<Op> ops = new ArrayList<>();
        for (ReskinEntry.FileInfo info : entry.files) {
            String name = info.name().replace('\\', '/');
            String low = name.toLowerCase(Locale.ROOT);
            int anchor = low.indexOf(ANCHOR);
            if (anchor < 0) continue;
            String rest = low.substring(anchor + ANCHOR.length());
            if (!validPath(rest)) continue;
            String girl = ReskinScanner.detectGirl(low);
            int slash = rest.indexOf('/');
            String first = slash < 0 ? rest : rest.substring(0, slash);
            if (first.equals("geo") && rest.endsWith(".json")) {
                ops.add(new Op(info.name(), "geckolib/models/" + rest.substring(slash + 1), Kind.GEO, girl));
            } else if (first.equals("textures") && (rest.endsWith(".png") || rest.endsWith(".jpg"))) {
                ops.add(new Op(info.name(), rest, Kind.TEXTURE, girl));
            } else if (first.equals("animations") && rest.endsWith(".json")) {
                ops.add(new Op(info.name(), "geckolib/animations/" + rest.substring(slash + 1), Kind.ANIMATION, girl));
            }
        }
        planWearParts(entry, ops);
        return ops;
    }

    /**
     * Wear parts in the original's layout: {@code <name>.cfg} with {@code <name>.geo.json} and {@code <name>.png} beside it, at any
     * depth. They are served as {@code wear/<name>.cfg}, the model {@code wear/<name>} and {@code textures/wear/<name>.png}.
     */
    private static void planWearParts(ReskinEntry entry, List<Op> ops) {
        java.util.Map<String, String> cfgs = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> geos = new java.util.HashMap<>();
        java.util.Map<String, String> pngs = new java.util.HashMap<>();
        for (ReskinEntry.FileInfo info : entry.files) {
            String low = info.name().replace('\\', '/').toLowerCase(Locale.ROOT);
            if (low.contains(ANCHOR)) continue;
            String file = low.substring(low.lastIndexOf('/') + 1);
            if (file.endsWith(".cfg")) cfgs.putIfAbsent(file.substring(0, file.length() - 4), info.name());
            else if (file.endsWith(".geo.json")) geos.putIfAbsent(file.substring(0, file.length() - 9), info.name());
            else if (file.endsWith(".png")) pngs.putIfAbsent(file.substring(0, file.length() - 4), info.name());
        }
        for (java.util.Map.Entry<String, String> cfg : cfgs.entrySet()) {
            String stem = cfg.getKey();
            if (!com.trolmastercard.sexmod.wear.WearCfg.validName(stem) || !geos.containsKey(stem) || !pngs.containsKey(stem)) continue;
            ops.add(new Op(cfg.getValue(), "wear/" + stem + ".cfg", Kind.WEAR_CFG, null));
            ops.add(new Op(geos.get(stem), "geckolib/models/wear/" + stem + ".geo.json", Kind.GEO, null));
            ops.add(new Op(pngs.get(stem), "textures/wear/" + stem + ".png", Kind.TEXTURE, null));
        }
    }

    /** A path a resource can have: lower case letters, digits and {@code / . _ -}, nothing that climbs out of its folder. */
    public static boolean validPath(String path) {
        if (path.isEmpty() || path.startsWith("/") || path.endsWith("/")) return false;
        for (String segment : path.split("/", -1)) if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) return false;
        return path.chars().allMatch(c -> (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '/' || c == '.' || c == '_' || c == '-');
    }

    /**
     * Some packs ship fake 2 KB JSON files (a {@code geometry.fake_NN} identifier and a base64 {@code _pad} tail) to pollute the
     * folder. They are skipped, not served and not reported as errors; real model files never carry these markers.
     */
    public static boolean isDecoy(String json) {
        String low = json.toLowerCase(Locale.ROOT);
        return low.contains("geometry.fake") || low.contains("\"fake") || low.contains("_pad");
    }

    /** A geometry file ready for the model loader: null for a decoy or for JSON that is not geometry, and with its format version pinned to 1.12.0. */
    public static @Nullable String prepareGeoJson(String json) {
        if (json == null || isDecoy(json)) return null;
        if (!json.toLowerCase(Locale.ROOT).contains("\"minecraft:geometry\"")) return null;
        return json.replaceAll("(?i)\"format_version\"\\s*:\\s*\"[^\"]*\"", "\"format_version\": \"1.12.0\"");
    }

    /** An animation file with the typos the original jar shipped (and most packs copied) repaired; null for a decoy or non-animation JSON. */
    public static @Nullable String prepareAnimationJson(String json) {
        if (json == null || isDecoy(json) || !json.toLowerCase(Locale.ROOT).contains("\"animations\"")) return null;
        return json.replace("`", "").replace("\"-36.4659 + size * \"", "\"-36.4659 + size * 180\"").replace("\"NaN-1*\"", "\"NaN-1\"");
    }
}
