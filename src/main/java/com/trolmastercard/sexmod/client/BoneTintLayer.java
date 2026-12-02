package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.trolmastercard.sexmod.GirlEntity;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.GeoRenderer;
import software.bernie.geckolib.renderer.base.PerBoneRender;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Draws named bones in their own colour (the original coloured kobold and goblin bones one by one): the bones are left out
 * of the main pass and drawn again here with the tint.
 */
public class BoneTintLayer<R extends GeoRenderState> extends GeoRenderLayer<GirlEntity, Void, R> {
    @SuppressWarnings("unchecked")
    public static final DataTicket<Map<String, Integer>> TINTS = DataTicket.create("sexmod_tints", (Class<Map<String, Integer>>)(Class<?>)Map.class);

    public BoneTintLayer(GeoRenderer<GirlEntity, Void, R> renderer) {
        super(renderer);
    }

    @Override
    public void preRender(RenderPassInfo<R> renderPassInfo, SubmitNodeCollector renderTasks) {
        Map<String, Integer> tints = renderPassInfo.renderState().getGeckolibData(TINTS);
        if (tints == null || !renderPassInfo.willRender()) return;
        renderPassInfo.addBoneUpdater((passInfo, snapshots) -> {
            for (String name : tints.keySet()) snapshots.ifPresent(name, snapshot -> snapshot.skipRender(true));
        });
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<R> renderPassInfo, BiConsumer<GeoBone, PerBoneRender<R>> consumer) {
        Map<String, Integer> tints = renderPassInfo.renderState().getGeckolibData(TINTS);
        if (tints == null || !renderPassInfo.willRender()) return;
        for (Map.Entry<String, Integer> tint : tints.entrySet()) {
            renderPassInfo.model().getBone(tint.getKey()).ifPresent(bone -> {
                if (!(bone instanceof CuboidGeoBone)) return;
                consumer.accept(bone, (passInfo, posed, tasks) -> this.renderBone(passInfo, bone, tasks, tint.getValue()));
            });
        }
    }

    private void renderBone(RenderPassInfo<R> renderPassInfo, GeoBone bone, SubmitNodeCollector renderTasks, int color) {
        RenderType renderType = this.renderer.getRenderType(renderPassInfo.renderState(), this.getTextureResource(renderPassInfo.renderState()));
        if (renderType == null) return;
        int packedLight = renderPassInfo.packedLight();
        int packedOverlay = renderPassInfo.packedOverlay();
        renderTasks.submitCustomGeometry(renderPassInfo.poseStack(), renderType, (pose, buffer) -> {
            PoseStack poseStack = renderPassInfo.poseStack();
            poseStack.pushPose();
            poseStack.last().set(pose);
            bone.translateAwayFromPivotPoint(poseStack);
            for (GeoCube cube : ((CuboidGeoBone)bone).cubes) {
                poseStack.pushPose();
                cube.render(poseStack, buffer, packedLight, packedOverlay, color);
                poseStack.popPose();
            }
            poseStack.popPose();
        });
    }
}
