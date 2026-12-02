package com.trolmastercard.sexmod;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The girl wand's clipboard format, the original's "code$parts": the character, then the comma-separated bones that are
 * hidden, then (optionally) the comma-separated wear parts she has on: {@code jenny$armL,armR$hat,shoes}. A bare list of bones is
 * accepted too. Only plain names are allowed, so a code can be pasted blind.
 */
public final class WardrobeCode {
    public static final int MAX_LENGTH = 8000;

    /** The character the code was copied from (null when it only lists bones), the bones it hides and the wear parts it puts on. */
    public record Parsed(@Nullable GirlType type, List<String> bones, List<String> parts) {
        public Parsed(@Nullable GirlType type, List<String> bones) {
            this(type, bones, List.of());
        }
    }

    private WardrobeCode() {}

    public static String format(GirlType type, String hiddenBones) {
        return type.id + "$" + hiddenBones;
    }

    public static String format(GirlType type, String hiddenBones, String parts) {
        return parts.isEmpty() ? format(type, hiddenBones) : type.id + "$" + hiddenBones + "$" + parts;
    }

    public static @Nullable Parsed parse(@Nullable String raw) {
        if (raw == null) return null;
        String text = raw.strip();
        if (text.isEmpty() || text.length() > MAX_LENGTH) return null;
        String character = "";
        String bones = text;
        String partText = "";
        int cut = text.indexOf('$');
        if (cut >= 0) {
            character = text.substring(0, cut).strip();
            bones = text.substring(cut + 1).strip();
            int second = bones.indexOf('$');
            if (second >= 0) {
                partText = bones.substring(second + 1).strip();
                bones = bones.substring(0, second).strip();
            }
        }
        GirlType type = null;
        if (!character.isEmpty()) {
            for (GirlType candidate : GirlType.values()) {
                if (candidate.id.equalsIgnoreCase(character)) type = candidate;
            }
            if (type == null) return null;
        }
        List<String> names = new ArrayList<>();
        for (String piece : bones.split(",")) {
            String name = piece.strip();
            if (name.isEmpty()) continue;
            if (!name.matches("[A-Za-z0-9_]+")) return null;
            names.add(name);
        }
        List<String> parts = new ArrayList<>();
        for (String piece : partText.split(",")) {
            String name = piece.strip();
            if (name.isEmpty()) continue;
            if (!com.trolmastercard.sexmod.wear.WearCfg.validName(name) || parts.size() >= 16) return null;
            parts.add(name);
        }
        return new Parsed(type, names, parts);
    }
}
