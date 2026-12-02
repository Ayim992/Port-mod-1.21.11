package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.kobold.KoboldEggEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** The kobold egg: the original egg model and wiggle animations, dyed in the egg's colour. */
public class KoboldEggRenderer<R extends EntityRenderState & GeoRenderState> extends GeoEntityRenderer<KoboldEggEntity, R> {
    public KoboldEggRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
    }

    @Override
    public int getRenderColor(KoboldEggEntity egg, Void relatedObject, float partialTick) {
        return egg.color().main;
    }

    private static final class Model extends GeoModel<KoboldEggEntity> {
        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return Main.id("kobold/koboldegg");
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            return Main.id("textures/entity/kobold/koboldegg.png");
        }

        @Override
        public Identifier getAnimationResource(KoboldEggEntity animatable) {
            return Main.id("kobold/egg");
        }
    }
}
