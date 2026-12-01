package com.trolmastercard.sexmod.client;

import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import net.minecraft.resources.Identifier;

/** Picks the dressed or nude geometry from the render state; textures and animations come from the type. */
public class GirlGeoModel extends GeoModel<GirlEntity> {
    public static final DataTicket<GirlType> TYPE = DataTicket.create("sexmod_type", GirlType.class);
    /** Armor tints per slot (head, chest, legs, feet); -1 = no armor shown. */
    public static final DataTicket<int[]> ARMOR = DataTicket.create("sexmod_armor", int[].class);
    public static final DataTicket<String> HIDDEN = DataTicket.create("sexmod_hidden_bones", String.class);
    public static final DataTicket<Boolean> DRESSED = DataTicket.create("sexmod_dressed", Boolean.class);

    private final GirlType type;

    public GirlGeoModel(GirlType type) {
        this.type = type;
    }

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        boolean dressed = renderState.getOrDefaultGeckolibData(DRESSED, true);
        return dressed || this.type.nudeModel == null ? this.type.model : this.type.nudeModel;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return this.type.texture;
    }

    @Override
    public Identifier getAnimationResource(GirlEntity animatable) {
        return this.type.animations;
    }
}
