package com.trolmastercard.sexmod.wear;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Reads a part's {@code .cfg} (a Java properties file; the names are the original's, so existing parts keep working):
 * {@code wear_type}, {@code custom_bone}, {@code which_girls}, {@code which_lighting}, {@code author}, {@code bones_to_hide},
 * {@code enable_when_nude}, {@code gui_size_factor}, {@code gui_vertical_positioning} and {@code version}. A bad value gives an
 * error text instead of a part. Nothing here touches Minecraft.
 */
public final class WearCfg {
    /** The characters a cfg can name (the original's NpcType names) and their ids here. */
    private static final Set<String> GIRLS = Set.of("jenny", "ellie", "bia", "bee", "allie", "luna", "slime", "galath", "kobold", "goblin", "manglelie");
    /** Part names are plain: lower case letters, digits and {@code _ . -}. */
    private static final String NAME = "[a-z0-9_.-]{1,48}";
    private static final int MAX_BONES = 64;

    /** A part, or the reason there is none. */
    public record Result(@Nullable WearPart part, @Nullable String error) {}

    private WearCfg() {}

    public static boolean validName(String name) {
        return name.matches(NAME) && !name.equals("cross");
    }

    public static Result parse(String name, String text) {
        if (!validName(name)) return error("'" + name + "' is not a usable part name (lower case letters, digits and _ . - only, and not 'cross')");
        Properties properties = new Properties();
        try {
            properties.load(new StringReader(text));
        } catch (IOException | IllegalArgumentException exception) {
            return error("the cfg of '" + name + "' cannot be read: " + exception.getMessage());
        }
        String wear = properties.getProperty("wear_type");
        if (wear == null) return error("the cfg of '" + name + "' is missing 'wear_type' (for example wear_type=HEAD)");
        WearType type;
        try {
            type = WearType.valueOf(wear.replace(" ", "").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return error("'" + wear + "' is not a 'wear_type' in the cfg of '" + name + "' (HEAD, FOOT_L, FOOT_R, HAND_L, HAND_R or CUSTOM_BONE)");
        }
        String customBone = null;
        if (type == WearType.CUSTOM_BONE) {
            customBone = properties.getProperty("custom_bone", "").replace(" ", "");
            if (customBone.isEmpty() || !customBone.matches("[A-Za-z0-9_]+")) return error("the cfg of '" + name + "' says CUSTOM_BONE but 'custom_bone' is empty or not a bone name");
        }
        Set<String> girls = new LinkedHashSet<>();
        for (String piece : properties.getProperty("which_girls", "").replace(" ", "").split(",")) {
            if (piece.isEmpty()) continue;
            String id = piece.toLowerCase(Locale.ROOT);
            if (!GIRLS.contains(id)) return error("'" + piece + "' is not a character in 'which_girls' of the cfg of '" + name + "'");
            girls.add(id);
        }
        Lighting lighting = Lighting.DEFAULT;
        String lightingText = properties.getProperty("which_lighting");
        if (lightingText != null) {
            try {
                lighting = Lighting.valueOf(lightingText.replace(" ", "").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                return error("'" + lightingText + "' is not a 'which_lighting' in the cfg of '" + name + "' (DEFAULT, SEXMOD or NONE)");
            }
        }
        List<String> bones = new ArrayList<>();
        for (String piece : properties.getProperty("bones_to_hide", "").replace(" ", "").split(",")) {
            if (piece.isEmpty()) continue;
            if (!piece.matches("[A-Za-z0-9_]+")) return error("'" + piece + "' is not a bone name in 'bones_to_hide' of the cfg of '" + name + "'");
            if (bones.size() < MAX_BONES) bones.add(piece);
        }
        boolean nude = properties.getProperty("enable_when_nude", "no").replace(" ", "").equalsIgnoreCase("yes");
        String author = properties.getProperty("author", "").strip();
        Float scale = number(properties.getProperty("gui_size_factor"), 1.0F);
        Float offset = number(properties.getProperty("gui_vertical_positioning"), 0.0F);
        if (scale == null || offset == null) return error("a number in the cfg of '" + name + "' (gui_size_factor or gui_vertical_positioning) is not valid");
        String version = properties.getProperty("version", "1.0").strip();
        return new Result(new WearPart(name, type, customBone, Set.copyOf(girls), lighting, List.copyOf(bones), nude, author.isEmpty() ? "anon" : author, scale, offset, version), null);
    }

    private static Result error(String message) {
        return new Result(null, message);
    }

    private static @Nullable Float number(@Nullable String text, float fallback) {
        if (text == null || text.isBlank()) return fallback;
        try {
            return Float.parseFloat(text.replace(" ", "").replace(',', '.'));
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
