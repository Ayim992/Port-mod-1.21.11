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
    private static final software.bernie.geckolib.constant.dataticket.DataTicket<java.util.Set<String>> LOOK_HIDDEN =
            software.bernie.geckolib.constant.dataticket.DataTicket.create("sexmod_look_hidden", (Class<java.util.Set<String>>)(Class<?>)java.util.Set.class);
    private static final software.bernie.geckolib.constant.dataticket.DataTicket<Boolean> PREGNANT =
            software.bernie.geckolib.constant.dataticket.DataTicket.create("sexmod_pregnant", Boolean.class);
    private static final String[] HIDDEN_BONES = {"items", "coin", "bedSlimeLayer"};
    private static final String[] FUTA_BONES = {"futa", "futaBallLR", "futaBallLL", "futaCock", "cockParticles", "futaCockTip", "futaCockTipDirHelp"};

    public GirlRenderer(EntityRendererProvider.Context context, GirlType type) {
        super(context, new GirlGeoModel(type));
        this.type = type;
        if (type.renderScale != 1.0F) this.withScale(type.renderScale);
        this.withRenderLayer(BoneTintLayer::new);
        this.withRenderLayer(PartnerSkinLayer::new);
        if (type == GirlType.GALATH) this.withRenderLayer(SecondBodyLayer::new);
        this.withRenderLayer(ArmorLayer::new);
        this.withRenderLayer(HandItemsLayer::new);
        this.withRenderLayer(WearLayer::new);
    }

    @Override
    public void addRenderData(GirlEntity girl, @Nullable Void relatedObject, R renderState, float partialTick) {
        renderState.addGeckolibData(GirlGeoModel.TYPE, girl.girlType());
        if (girl.isGalath()) renderState.addGeckolibData(CumTrails.ENTITY, girl.getId());
        renderState.addGeckolibData(GirlGeoModel.DRESSED, girl.isDressed());
        renderState.addGeckolibData(GirlGeoModel.HIDDEN, girl.hiddenBones());
        int[] tints = {-1, -1, -1, -1};
        if (girl.isDressed()) {
            for (int slot = 0; slot < 4; slot++) tints[slot] = ArmorBones.tint(girl.getItemBySlot(ArmorBones.SLOTS[slot]));
        }
        renderState.addGeckolibData(GirlGeoModel.ARMOR, tints);
        // Wear parts she has on (the ones that exist, fit her and show in her state) and the light in front of her for SEXMOD lighting.
        java.util.List<com.trolmastercard.sexmod.wear.WearPart> worn = WearRegistry.resolve(girl.wornParts(), girl.girlType(), girl.isDressed());
        if (!worn.isEmpty()) {
            renderState.addGeckolibData(WearLayer.PARTS, worn);
            net.minecraft.world.phys.Vec3 front = girl.getEyePosition().add(net.minecraft.world.phys.Vec3.directionFromRotation(0.0F, girl.yBodyRot));
            renderState.addGeckolibData(WearLayer.LOOK_LIGHT, net.minecraft.client.renderer.LevelRenderer.getLightColor(girl.level(), net.minecraft.core.BlockPos.containing(front)));
        }
        this.catalogType = girl.girlType();
        if (girl.girlType() == GirlType.KOBOLD) {
            KoboldLook.Data look = KoboldLook.read(girl, girl.hasCue("renderEgg"));
            renderState.addGeckolibData(LOOK, look);
            renderState.addGeckolibData(BoneTintLayer.TINTS, look.tints());
        }
        if (girl.isGalath()) {
            String clip = girl.getAnimation().toLowerCase();
            boolean together = girl.hasMang() && (clip.startsWith("double_holding") || clip.equals("hug_mang"));
            renderState.addGeckolibData(GirlGeoModel.CON_MANG, together);
            renderState.addGeckolibData(SecondBodyLayer.ACTIVE, together);
        }
        if (girl.girlType() == GirlType.GOBLIN) {
            GoblinRender.Data look = GoblinRender.read(girl);
            renderState.addGeckolibData(BoneTintLayer.TINTS, look.tints());
            renderState.addGeckolibData(LOOK_HIDDEN, look.hidden());
            renderState.addGeckolibData(PREGNANT, girl.goblinPregnant());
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
        } else if (girl.girlType() == GirlType.GOBLIN && girl.carrierId() != null && !girl.actionClip().isEmpty() && !girl.actionClip().startsWith("throw")
                && girl.level().getPlayerByUUID(girl.carrierId()) instanceof AbstractClientPlayer carrier) {
            // someone holds her: the arms of the rig in her model are the carrier's
            Minecraft client = Minecraft.getInstance();
            if (carrier == client.player && PlayerSkinOverride.applies()) {
                renderState.addGeckolibData(PartnerSkinLayer.SKIN, PlayerSkinOverride.texture());
                renderState.addGeckolibData(PartnerSkinLayer.SLIM, PlayerSkinOverride.slim());
            } else {
                renderState.addGeckolibData(PartnerSkinLayer.SKIN, carrier.getSkin().body().texturePath());
                renderState.addGeckolibData(PartnerSkinLayer.SLIM, carrier.getSkin().model() == PlayerModelType.SLIM);
            }
            // the carrier's own head would block the view
            if (carrier == client.player && client.options.getCameraType().isFirstPerson()) renderState.addGeckolibData(PartnerSkinLayer.FIRST_PERSON, true);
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
        // Galath's cum trails start where these bones of hers were drawn.
        Integer cumEntity = renderPassInfo.renderState().getGeckolibData(CumTrails.ENTITY);
        if (cumEntity != null) {
            for (String name : CumTrails.BONES) {
                renderPassInfo.addBonePositionListener(name, (worldPos, modelPos, localPos) -> {
                    if (worldPos != null) CumTrails.bone(cumEntity, name, worldPos);
                });
            }
        }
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
        // The bones a worn part hides.
        java.util.List<com.trolmastercard.sexmod.wear.WearPart> worn = renderPassInfo.renderState().getGeckolibData(WearLayer.PARTS);
        if (worn != null) {
            for (com.trolmastercard.sexmod.wear.WearPart part : worn) {
                for (String bone : part.bonesToHide()) snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
            }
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
        java.util.Set<String> goblinHidden = renderPassInfo.renderState().getGeckolibData(LOOK_HIDDEN);
        if (goblinHidden != null) {
            for (String bone : goblinHidden) snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
            if (!Boolean.TRUE.equals(renderPassInfo.renderState().getGeckolibData(PREGNANT))) snapshots.ifPresent("preggy", snapshot -> snapshot.skipRender(true).skipChildrenRender(true));
        }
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
