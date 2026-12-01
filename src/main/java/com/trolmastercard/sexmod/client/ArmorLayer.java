package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.trolmastercard.sexmod.GirlEntity;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.GeoRenderer;
import software.bernie.geckolib.renderer.base.PerBoneRender;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Draws the model's own armor bones, tinted by material, for the armor pieces a character wears (the main pass
 * skips every armor bone). Like the original, only characters with their outfit on show armor.
 */
public class ArmorLayer<R extends GeoRenderState> extends GeoRenderLayer<GirlEntity, Void, R> {
    public ArmorLayer(GeoRenderer<GirlEntity, Void, R> renderer) {
        super(renderer);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<R> renderPassInfo, BiConsumer<GeoBone, PerBoneRender<R>> consumer) {
        if (!renderPassInfo.willRender()) return;
        int[] tints = renderPassInfo.renderState().getOrDefaultGeckolibData(GirlGeoModel.ARMOR, new int[] {-1, -1, -1, -1});
        if (!renderPassInfo.renderState().hasGeckolibData(GirlGeoModel.TYPE)) return;
        var type = renderPassInfo.renderState().getGeckolibData(GirlGeoModel.TYPE);
        ArmorBones.Groups groups = ArmorBones.of(type);
        for (int slot = 0; slot < 4; slot++) {
            if (tints[slot] < 0) continue;
            int color = 0xFF000000 | tints[slot];
            for (String name : groups.armor(slot)) {
                renderPassInfo.model().getBone(name).ifPresent(bone -> {
                    if (bone instanceof CuboidGeoBone) consumer.accept(bone, (passInfo, posed, tasks) -> this.renderBone(passInfo, posed, tasks, color));
                });
            }
        }
    }

    private void renderBone(RenderPassInfo<R> renderPassInfo, GeoBone bone, SubmitNodeCollector renderTasks, int color) {
        // Solid material colour: the model texture's armor area has its own painted colour, which a tint cannot change.
        Identifier texture = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
        RenderType renderType = this.renderer.getRenderType(renderPassInfo.renderState(), texture);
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
