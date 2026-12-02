package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.wear.WearPart;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.cache.GeckoLibResources;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.GeoRenderer;
import software.bernie.geckolib.renderer.base.PerBoneRender;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Draws the wear parts a character has on. A part's own geometry is fastened to the character's anchor bone (customHead,
 * customShoeL, customShoeR, customHandL, customHandR, or any bone the part names): the top bone of the part takes the place of
 * that bone, so the part follows her animation. Each part is lit by its own mode (the original's lighting types).
 */
public class WearLayer<R extends GeoRenderState> extends GeoRenderLayer<GirlEntity, Void, R> {
    @SuppressWarnings("unchecked")
    public static final DataTicket<List<WearPart>> PARTS = DataTicket.create("sexmod_wear", (Class<List<WearPart>>)(Class<?>)List.class);
    /** The light of the spot just in front of her, for parts lit the SEXMOD way. */
    public static final DataTicket<Integer> LOOK_LIGHT = DataTicket.create("sexmod_wear_look_light", Integer.class);

    public WearLayer(GeoRenderer<GirlEntity, Void, R> renderer) {
        super(renderer);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<R> renderPassInfo, BiConsumer<GeoBone, PerBoneRender<R>> consumer) {
        List<WearPart> parts = renderPassInfo.renderState().getGeckolibData(PARTS);
        if (parts == null || parts.isEmpty() || !renderPassInfo.willRender()) return;
        Map<String, List<WearPart>> byBone = new LinkedHashMap<>();
        for (WearPart part : parts) {
            String anchor = part.anchorBone();
            if (anchor != null) byBone.computeIfAbsent(anchor, key -> new ArrayList<>()).add(part);
        }
        for (Map.Entry<String, List<WearPart>> entry : byBone.entrySet()) {
            renderPassInfo.model().getBone(entry.getKey()).ifPresent(bone ->
                    consumer.accept(bone, (passInfo, posed, tasks) -> this.renderParts(passInfo, entry.getValue(), tasks)));
        }
    }

    private void renderParts(RenderPassInfo<R> renderPassInfo, List<WearPart> parts, SubmitNodeCollector renderTasks) {
        for (WearPart part : parts) {
            BakedGeoModel model = GeckoLibResources.getBakedModels().getModel(Main.id("wear/" + part.name()));
            if (model == null) continue;
            Identifier texture = Main.id("textures/wear/" + part.name() + ".png");
            RenderType renderType = this.renderer.getRenderType(renderPassInfo.renderState(), texture);
            if (renderType == null) continue;
            int light = switch (part.lighting()) {
                case NONE -> LightTexture.FULL_BRIGHT;
                case SEXMOD -> renderPassInfo.renderState().getOrDefaultGeckolibData(LOOK_LIGHT, renderPassInfo.packedLight());
                case DEFAULT -> renderPassInfo.packedLight();
            };
            int overlay = renderPassInfo.packedOverlay();
            int color = renderPassInfo.renderColor();
            renderTasks.submitCustomGeometry(renderPassInfo.poseStack(), renderType, (pose, buffer) -> {
                PoseStack stack = renderPassInfo.poseStack();
                stack.pushPose();
                stack.last().set(pose);
                for (GeoBone top : model.topLevelBones()) {
                    // The part's top bone sits where the character's anchor bone is.
                    stack.pushPose();
                    stack.translate(-top.pivotX() / 16.0F, -top.pivotY() / 16.0F, -top.pivotZ() / 16.0F);
                    drawBone(stack, buffer, top, light, overlay, color);
                    stack.popPose();
                }
                stack.popPose();
            });
        }
    }

    /** One bone of a part in its rest pose, then its children inside it. */
    private static void drawBone(PoseStack stack, VertexConsumer buffer, GeoBone bone, int light, int overlay, int color) {
        stack.pushPose();
        bone.frameSnapshot = null;
        RenderUtil.prepMatrixForBone(stack, bone);
        if (bone instanceof CuboidGeoBone cuboids) {
            for (GeoCube cube : cuboids.cubes) {
                stack.pushPose();
                cube.render(stack, buffer, light, overlay, color);
                stack.popPose();
            }
        }
        for (GeoBone child : bone.children()) drawBone(stack, buffer, child, light, overlay, color);
        stack.popPose();
    }
}
