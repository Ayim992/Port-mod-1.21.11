package com.trolmastercard.sexmod;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Server-side view of each character's animation file: clip names, lengths and loop modes.
 * GeckoLib only loads animations on the client, but scene timing is decided by the server.
 */
public final class AnimationIndex {
    /** An animation keyframe effect: the tick it fires at within the clip, and its name. */
    public record Cue(int tick, String name) {}

    public record Clip(String fullName, float seconds, boolean loops, java.util.List<Cue> cues) {}

    private static final Map<GirlType, AnimationIndex> CACHE = new EnumMap<>(GirlType.class);

    /**
     * Clips the exporter flagged as looping but that the original code plays once
     * (createAnimation(name, false, ...)): their scene stage ends when the clip does. Extracted from the
     * original entity classes; "character|clip".
     */
    private static final java.util.Set<String> ONE_SHOT = java.util.Set.of(
            "allie|bowcharge", "allie|deepthroat_cum", "allie|rich", "allie|rich_normal", "allie|summon_normal",
            "bee|bowcharge", "bee|sex_cum",
            "bia|anal_cum", "bia|anal_prepare", "bia|anal_wait", "bia|bowcharge", "bia|sitdown", "bia|talk_horny", "bia|throwpearl",
            "ellie|bowcharge", "ellie|carry_intro", "ellie|cowgirlstart", "ellie|dash", "ellie|missionary_start", "ellie|sitdown", "ellie|throwpearl",
            "galath|bed_cum", "galath|corrupt_cum", "galath|cowgirl_cum",
            "kobold|blowjobstart", "kobold|blowjobcum", "kobold|analcum", "kobold|mating_press_start", "kobold|mating_press_cum",
            "goblin|paizuri_cum", "galath|rape_cum", "galath|rape_intro", "galath|hug_mang", "galath|double_holding_cum", "goblin|nelson_intro", "goblin|breeding_cum_1", "goblin|breeding_cum_2", "goblin|breeding_cum_3",
            "jenny|blowjobcum", "jenny|bowcharge", "jenny|doggycum", "jenny|doggystart", "jenny|paizuri_cum", "jenny|paizuri_start", "jenny|throwpearl",
            "luna|bowcharge", "luna|sitting_cum", "luna|touch_boobs_cum");
    /** Clips whose scene stage ends sooner than the clip does (the original ended them from a cue or a timer): ticks. */
    private static final Map<String, Integer> CAPS = Map.of("goblin|jump_1", 26, "goblin|breeding_cum_1", 100, "goblin|paizuri_cum", 39, "goblin|nelson_cum", 33,
            "galath|rape_cum", 28, "galath|rape_intro", 43, "galath|give_coin", 140, "galath|corrupt_cum", 30, "galath|hug_mang", 239);
    /** Clips the exporter marked "hold on last frame" that the original played in a loop until the player moved on. */
    private static final java.util.Set<String> FORCE_LOOP = java.util.Set.of("galath|corrupt_slow");
    private final Map<String, Clip> clips = new HashMap<>();

    private AnimationIndex(GirlType type) {
        try (InputStream stream = AnimationIndex.class.getResourceAsStream(type.animationResource())) {
            if (stream == null) {
                Main.LOGGER.error("Missing animation file {}", type.animationResource());
                return;
            }
            JsonObject animations = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("animations");
            for (Map.Entry<String, JsonElement> entry : animations.entrySet()) {
                JsonObject clip = entry.getValue().getAsJsonObject();
                float length = clip.has("animation_length") ? clip.get("animation_length").getAsFloat() : 0.0F;
                JsonElement loop = clip.get("loop");
                boolean loops = loop != null && loop.isJsonPrimitive() && loop.getAsJsonPrimitive().isBoolean() && loop.getAsBoolean();
                String shortName = entry.getKey().substring(entry.getKey().lastIndexOf('.') + 1).toLowerCase();
                java.util.List<Cue> cues = new java.util.ArrayList<>();
                JsonElement effects = clip.get("sound_effects");
                if (effects != null && effects.isJsonObject()) {
                    for (Map.Entry<String, JsonElement> effect : effects.getAsJsonObject().entrySet()) {
                        try {
                            int tick = Math.round(Float.parseFloat(effect.getKey()) * 20.0F);
                            JsonElement value = effect.getValue();
                            if (value.isJsonObject() && value.getAsJsonObject().has("effect")) cues.add(new Cue(tick, value.getAsJsonObject().get("effect").getAsString()));
                            else if (value.isJsonArray()) {
                                for (JsonElement item : value.getAsJsonArray()) {
                                    if (item.isJsonObject() && item.getAsJsonObject().has("effect")) cues.add(new Cue(tick, item.getAsJsonObject().get("effect").getAsString()));
                                }
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    cues.sort(java.util.Comparator.comparingInt(Cue::tick));
                }
                this.clips.putIfAbsent(shortName, new Clip(entry.getKey(), length, (loops || FORCE_LOOP.contains(type.id + "|" + shortName)) && !ONE_SHOT.contains(type.id + "|" + shortName), java.util.List.copyOf(cues)));
            }
        } catch (Exception exception) {
            Main.LOGGER.error("Could not read animation file {}", type.animationResource(), exception);
        }
    }

    public static synchronized AnimationIndex get(GirlType type) {
        return CACHE.computeIfAbsent(type, AnimationIndex::new);
    }

    public static @Nullable Integer cap(GirlType type, String shortName) {
        return CAPS.get(type.id + "|" + shortName.toLowerCase());
    }

    public @Nullable Clip clip(String shortName) {
        return this.clips.get(shortName.toLowerCase());
    }

    public boolean has(String shortName) {
        return this.clips.containsKey(shortName.toLowerCase());
    }
}
