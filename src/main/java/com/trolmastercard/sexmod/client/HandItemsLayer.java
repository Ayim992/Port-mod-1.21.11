package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import java.util.List;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.GeoRenderer;
import software.bernie.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import software.bernie.geckolib.renderer.layer.builtin.ItemInHandGeoLayer;

/**
 * Held items on the model's "weapon" and "offhand" bones. Several of the original models (the nude variants, the bee,
 * Allie) have no "offhand" bone, and GeckoLib logs an error for every frame in which a layer bone is missing, so only the
 * bones the current model really has are asked for.
 */
public class HandItemsLayer<R extends GeoRenderState> extends ItemInHandGeoLayer<GirlEntity, Void, R> {
    public HandItemsLayer(GeoRenderer<GirlEntity, Void, R> renderer) {
        super(renderer, "weapon", "offhand");
    }

    @Override
    protected List<BlockAndItemGeoLayer.RenderData<R>> getRelevantBones(R renderState, BakedGeoModel model) {
        return super.getRelevantBones(renderState, model).stream().filter(data -> model.getBone(data.boneName()).isPresent()).toList();
    }
}
