package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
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
 * Galath's combined model (hug and threesome) carries a second body, "body2", for her Manglelie: the bones under it are left out
 * of the main pass and drawn here with the Manglelie's own texture.
 */
public class SecondBodyLayer<R extends GeoRenderState> extends GeoRenderLayer<GirlEntity, Void, R> {
    public static final DataTicket<Boolean> ACTIVE = DataTicket.create("sexmod_second_body", Boolean.class);
    private static final String ROOT = "body2";

    public SecondBodyLayer(GeoRenderer<GirlEntity, Void, R> renderer) {
        super(renderer);
    }

    private static boolean active(RenderPassInfo<?> info) {
        return Boolean.TRUE.equals(info.renderState().getGeckolibData(ACTIVE)) && info.willRender();
    }

    @Override
    public void preRender(RenderPassInfo<R> renderPassInfo, SubmitNodeCollector renderTasks) {
        renderPassInfo.addBoneUpdater((passInfo, snapshots) -> forEach(passInfo, bone -> snapshots.get(bone).skipRender(true)));
        if (!active(renderPassInfo)) return;
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<R> renderPassInfo, BiConsumer<GeoBone, PerBoneRender<R>> consumer) {
        if (!active(renderPassInfo)) return;
        forEach(renderPassInfo, bone -> {
            if (bone instanceof CuboidGeoBone) consumer.accept(bone, (passInfo, posed, tasks) -> this.renderBone(passInfo, posed, tasks));
        });
    }

    private static void forEach(RenderPassInfo<?> info, Consumer<GeoBone> action) {
        info.model().getBone(ROOT).ifPresent(root -> visit(root, action));
    }

    private static void visit(GeoBone bone, Consumer<GeoBone> action) {
        action.accept(bone);
        for (GeoBone child : bone.children()) visit(child, action);
    }

    private void renderBone(RenderPassInfo<R> renderPassInfo, GeoBone bone, SubmitNodeCollector renderTasks) {
        Identifier texture = GirlType.MANGLELIE.texture;
        RenderType renderType = this.renderer.getRenderType(renderPassInfo.renderState(), texture);
        if (renderType == null) return;
        int packedLight = renderPassInfo.packedLight();
        int packedOverlay = renderPassInfo.packedOverlay();
        int renderColor = renderPassInfo.renderColor();
        renderTasks.submitCustomGeometry(renderPassInfo.poseStack(), renderType, (pose, buffer) -> {
            PoseStack poseStack = renderPassInfo.poseStack();
            poseStack.pushPose();
            poseStack.last().set(pose);
            bone.translateAwayFromPivotPoint(poseStack);
            for (GeoCube cube : ((CuboidGeoBone)bone).cubes) {
                poseStack.pushPose();
                cube.render(poseStack, buffer, packedLight, packedOverlay, renderColor);
                poseStack.popPose();
            }
            poseStack.popPose();
        });
    }
}
