package com.trolmastercard.sexmod.client;

import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import com.trolmastercard.sexmod.Config;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.player.PlayerModelType;
import org.jspecify.annotations.Nullable;

public class GirlRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<GirlEntity, R> {
    /** Prop rigs that the original mod only showed during specific actions. */
    private GirlType catalogType;
    private final GirlType type;
    private static final software.bernie.geckolib.constant.dataticket.DataTicket<KoboldLook.Data> LOOK =
            software.bernie.geckolib.constant.dataticket.DataTicket.create("sexmod_look", KoboldLook.Data.class);
    private static final String[] HIDDEN_BONES = {"items", "coin", "bedSlimeLayer"};
    private static final String[] FUTA_BONES = {"futa", "futaBallLR", "futaBallLL", "futaCock", "cockParticles", "futaCockTip", "futaCockTipDirHelp"};

    public GirlRenderer(EntityRendererProvider.Context context, GirlType type) {
        super(context, new GirlGeoModel(type));
        this.type = type;
        if (type.renderScale != 1.0F) this.withScale(type.renderScale);
        this.withRenderLayer(BoneTintLayer::new);
        this.withRenderLayer(PartnerSkinLayer::new);
        this.withRenderLayer(ArmorLayer::new);
        this.withRenderLayer(HandItemsLayer::new);
    }

    @Override
    public void addRenderData(GirlEntity girl, @Nullable Void relatedObject, R renderState, float partialTick) {
        renderState.addGeckolibData(GirlGeoModel.TYPE, girl.girlType());
        renderState.addGeckolibData(GirlGeoModel.DRESSED, girl.isDressed());
        renderState.addGeckolibData(GirlGeoModel.HIDDEN, girl.hiddenBones());
        int[] tints = {-1, -1, -1, -1};
        if (girl.isDressed()) {
            for (int slot = 0; slot < 4; slot++) tints[slot] = ArmorBones.tint(girl.getItemBySlot(ArmorBones.SLOTS[slot]));
        }
        renderState.addGeckolibData(GirlGeoModel.ARMOR, tints);
        this.catalogType = girl.girlType();
        if (girl.girlType() == GirlType.KOBOLD) {
            KoboldLook.Data look = KoboldLook.read(girl, girl.hasCue("renderEgg"));
            renderState.addGeckolibData(LOOK, look);
            renderState.addGeckolibData(BoneTintLayer.TINTS, look.tints());
        }
        // A rider on Galath's back is a passenger in the ordinary sense (the vanilla player model draws him), not a scene partner.
        if (girl.getFirstPassenger() instanceof AbstractClientPlayer partner && !girl.isFlightRide()) {
            Minecraft client = Minecraft.getInstance();
            if (partner == client.player && PlayerSkinOverride.applies()) {
                renderState.addGeckolibData(PartnerSkinLayer.SKIN, PlayerSkinOverride.texture());
                renderState.addGeckolibData(PartnerSkinLayer.SLIM, PlayerSkinOverride.slim());
            } else {
                renderState.addGeckolibData(PartnerSkinLayer.SKIN, partner.getSkin().body().texturePath());
                renderState.addGeckolibData(PartnerSkinLayer.SLIM, partner.getSkin().model() == PlayerModelType.SLIM);
            }
            if (partner == client.player && client.options.getCameraType().isFirstPerson()) {
                renderState.addGeckolibData(PartnerSkinLayer.FIRST_PERSON, true);
            }
        }
    }

    @Override
    public void scaleModelForRender(RenderPassInfo<R> renderPassInfo, float widthScale, float heightScale) {
        KoboldLook.Data look = renderPassInfo.renderState().getGeckolibData(LOOK);
        float k = look == null ? 1.0F : look.scale() / this.type.renderScale;
        super.scaleModelForRender(renderPassInfo, widthScale * k, heightScale * k);
    }

    @Override
    public void preRenderPass(RenderPassInfo<R> renderPassInfo, SubmitNodeCollector renderTasks) {
        super.preRenderPass(renderPassInfo, renderTasks);
        // First-person scenes look out of the partner rig's eyes, like the original's "boyCam".
        if (renderPassInfo.renderState().getOrDefaultGeckolibData(PartnerSkinLayer.FIRST_PERSON, false)) {
            renderPassInfo.addBonePositionListener("boyCam", (worldPos, modelPos, localPos) -> {
                if (worldPos != null) SceneCamera.update(worldPos);
            });
            renderPassInfo.addBonePositionListener("girlCam", (worldPos, modelPos, localPos) -> {
                if (worldPos != null) SceneCamera.updateHead(worldPos);
            });
            renderPassInfo.addBonePositionListener("torso", (worldPos, modelPos, localPos) -> {
                if (worldPos != null) SceneCamera.updateBody(worldPos);
            });
        }
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<R> renderPassInfo, BoneSnapshots snapshots) {
        for (String bone : HIDDEN_BONES) {
            snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
        }
        BoneCatalog.record(this.catalogType, renderPassInfo.model().boneLookup().get().keySet());
        for (String bone : renderPassInfo.renderState().getOrDefaultGeckolibData(GirlGeoModel.HIDDEN, "").split(",")) {
            if (!bone.isEmpty()) snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
        }
        // Clothing that armor replaces is hidden under it (the original's Top/Bottom/Attachments groups).
        int[] tints = renderPassInfo.renderState().getOrDefaultGeckolibData(GirlGeoModel.ARMOR, new int[] {-1, -1, -1, -1});
        ArmorBones.Groups groups = ArmorBones.of(this.catalogType);
        for (int slot = 0; slot < 4; slot++) {
            if (tints[slot] < 0) continue;
            for (String bone : groups.hiddenUnder(slot)) snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
        }
        // Armor overlays: drawn by ArmorLayer for the pieces she wears; skipped in the main pass.
        for (String bone : renderPassInfo.model().boneLookup().get().keySet()) {
            if (bone.startsWith("armor")) snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
        }
        KoboldLook.Data look = renderPassInfo.renderState().getGeckolibData(LOOK);
        if (look != null) KoboldLook.adjust(look, renderPassInfo.model().boneLookup().get().keySet(), snapshots);
        // Galath's futa bones: drawn unless this client turned /futa off.
        if (this.catalogType == GirlType.GALATH && !Config.FUTA.get()) {
            for (String bone : FUTA_BONES) snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
        }
        // Without a partner the built-in player rig stays hidden; with one, PartnerSkinLayer draws it.
        if (!renderPassInfo.renderState().hasGeckolibData(PartnerSkinLayer.SKIN)) {
            snapshots.ifPresent("steve", snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
        }
    }
}
