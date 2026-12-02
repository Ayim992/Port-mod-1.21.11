package com.trolmastercard.sexmod;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** The characters carried over from the 1.12.2 mod, with their original asset paths. */
public enum GirlType {
    JENNY("jenny", "jenny/jennydressed", "jenny/jennynude", "jenny/jenny", "jenny/jenny", 0.49F, 1.95F, true, true, false, false),
    ELLIE("ellie", "ellie/dressed", "ellie/nude", "ellie/ellie", "ellie/ellie", 0.49F, 1.95F, true, true, false, false),
    BIA("bia", "bia/biadressed", "bia/bianude", "bia/bia", "bia/bia", 0.49F, 1.65F, true, true, false, false),
    BEE("bee", "bee/bee", null, "bee/bee", "bee/bee", 0.49F, 1.5F, false, true, true, true),
    ALLIE("allie", "allie/allie", null, "allie/allie", "allie/allie", 0.49F, 1.9F, false, false, false, false),
    LUNA("luna", "cat/cat", null, "cat/cat", "cat/cat", 0.49F, 1.8F, true, true, false, false),
    SLIME("slime", "slime/dressed", "slime/nude", "slime/slime", "slime/slime", 0.49F, 1.8F, false, false, false, false),
    GALATH("galath", "galath/galath", null, "galath/galath", "galath/galath", 0.6F, 1.95F, false, true, false, true),
    /** Small reptilian tribes; the model is drawn at a fraction of its native size (the original's getScaleFactor). */
    KOBOLD("kobold", "kobold/kobold", null, "kobold/kobold", "kobold/kobold", 0.5F, 0.99F, false, false, false, false, 0.5F),
    GOBLIN("goblin", "goblin/goblin", null, "goblin/goblin", "goblin/goblin", 0.5F, 0.99F, false, false, false, false, 0.9F),
    MANGLELIE("manglelie", "manglelie/manglelie", null, "manglelie/manglelie", "manglelie/manglelie", 0.6F, 1.95F, false, false, false, false, 1.0F);

    public final String id;
    public final Identifier model;
    public final @Nullable Identifier nudeModel;
    public final Identifier animations;
    public final Identifier texture;
    public final float width;
    public final float height;
    /** Companions follow their owner, fight, carry equipment and have a home (Jenny, Ellie, Bia, Luna). */
    public final boolean companion;
    /** Follows an owner and has a home (the companions and the bee). */
    public final boolean follower;
    /** Carries a chest for its owner (the bee). */
    public final boolean storage;
    /** Hovers and flies (the bee and Galath). */
    public final boolean flier;

    /** Scale the renderer applies to the model (1 for the full-size characters). */
    public final float renderScale;

    GirlType(String id, String model, @Nullable String nudeModel, String animations, String texture, float width, float height, boolean companion, boolean follower, boolean storage, boolean flier) {
        this(id, model, nudeModel, animations, texture, width, height, companion, follower, storage, flier, 1.0F);
    }

    GirlType(String id, String model, @Nullable String nudeModel, String animations, String texture, float width, float height, boolean companion, boolean follower, boolean storage, boolean flier, float renderScale) {
        this.renderScale = renderScale;
        this.id = id;
        this.model = Main.id(model);
        this.nudeModel = nudeModel == null ? null : Main.id(nudeModel);
        this.animations = Main.id(animations);
        this.texture = Main.id("textures/entity/" + texture + ".png");
        this.width = width;
        this.height = height;
        this.companion = companion;
        this.follower = follower;
        this.storage = storage;
        this.flier = flier;
    }

    public boolean hasOutfit() {
        return this.nudeModel != null;
    }

    /** Classpath location of the animation JSON, readable on both client and dedicated server. */
    public String animationResource() {
        return "/assets/sexmod/geckolib/animations/" + this.animations.getPath() + ".animation.json";
    }
}
