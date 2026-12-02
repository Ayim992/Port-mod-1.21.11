package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.item.AlliesLampItem;
import com.trolmastercard.sexmod.item.DragonStaffItem;
import com.trolmastercard.sexmod.item.GalathCoinItem;
import com.trolmastercard.sexmod.item.KoboldEggItem;
import com.trolmastercard.sexmod.kobold.KoboldColor;
import com.trolmastercard.sexmod.registry.ModComponents;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/**
 * The animated 3D models of the items the original drew with GeckoLib: the Allie's lamp (with the player's own skin painted on
 * it), Galath's coin, the kobold egg (dyed in its colour) and the dragon staff. Each is a model, a texture and an animation
 * file the original shipped.
 */
public final class GeoItemRenderers {
    private GeoItemRenderers() {}

    /** A model, its texture (possibly picked per frame) and its animation file. */
    private static final class ItemModel<T extends Item & GeoAnimatable> extends GeoModel<T> {
        private final Identifier model;
        private final Supplier<Identifier> texture;
        private final Identifier animations;

        ItemModel(String model, Supplier<Identifier> texture, String animations) {
            this.model = Main.id(model);
            this.texture = texture;
            this.animations = Main.id(animations);
        }

        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return this.model;
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return this.texture.get();
        }

        @Override
        public Identifier getAnimationResource(T animatable) {
            return this.animations;
        }
    }

    public static GeoItemRenderer<AlliesLampItem> lamp() {
        return new GeoItemRenderer<>(new ItemModel<AlliesLampItem>("allie/lamp", LampSkin::texture, "allie/lamp"));
    }

    public static GeoItemRenderer<GalathCoinItem> coin() {
        Identifier texture = Main.id("textures/items/galath_coin/galath_coin.png");
        return new GeoItemRenderer<>(new ItemModel<GalathCoinItem>("galath/galath_coin", () -> texture, "galath/galath_coin"));
    }

    public static GeoItemRenderer<DragonStaffItem> staff() {
        Identifier texture = Main.id("textures/entity/kobold/staff.png");
        return new GeoItemRenderer<>(new ItemModel<DragonStaffItem>("kobold/staff", () -> texture, "kobold/staff")).withRenderLayer(StaffLayer::new);
    }

    public static GeoItemRenderer<KoboldEggItem> egg() {
        Identifier texture = Main.id("textures/entity/kobold/koboldegg.png");
        return new GeoItemRenderer<>(new ItemModel<KoboldEggItem>("kobold/koboldegg", () -> texture, "kobold/egg")) {
            @Override
            public int getRenderColor(KoboldEggItem item, RenderData data, float partialTick) {
                var egg = data.itemStack().get(ModComponents.EGG.get());
                return egg == null ? KoboldColor.DEFAULT.main : KoboldColor.byName(egg.color()).main;
            }
        };
    }
}
