package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.item.DragonStaffItem;
import com.trolmastercard.sexmod.kobold.StaffPayloads;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.cache.GeckoLibResources;
import software.bernie.geckolib.cache.model.BakedGeoModel;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.GeoRenderer;
import software.bernie.geckolib.renderer.base.PerBoneRender;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * The dragon staff's end crystal and the sparks that circle it. The crystal sits where the model's {@code energy} bone is, turns
 * and bobs like the vanilla end crystal; one spark orbits it for each member of the holder's tribe, in that member's colour (the
 * original's wool-coloured cubes). The server tells the client the colours while the staff is in hand.
 */
public class StaffLayer extends GeoRenderLayer<DragonStaffItem, GeoItemRenderer.RenderData, GeoRenderState> {
    private static final Identifier CRYSTAL = Main.id("kobold/staff_crystal");
    private static final Identifier SPARK = Main.id("kobold/staff_spark");
    private static final Identifier CRYSTAL_TEXTURE = Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");
    private static final Identifier SPARK_TEXTURE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");

    public StaffLayer(GeoRenderer<DragonStaffItem, GeoItemRenderer.RenderData, GeoRenderState> renderer) {
        super(renderer);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<GeoRenderState> renderPassInfo, BiConsumer<GeoBone, PerBoneRender<GeoRenderState>> consumer) {
        if (!renderPassInfo.willRender()) return;
        renderPassInfo.model().getBone("energy").ifPresent(bone -> consumer.accept(bone, (passInfo, posed, tasks) -> this.render(passInfo, tasks)));
    }

    private void render(RenderPassInfo<GeoRenderState> info, SubmitNodeCollector tasks) {
        Minecraft client = Minecraft.getInstance();
        float age = client.level == null ? 0.0F : client.level.getGameTime() + client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int light = info.packedLight();
        int overlay = info.packedOverlay();
        float bob = (float)Math.sin(age * 0.2F) * 0.5F;
        BakedGeoModel crystal = GeckoLibResources.getBakedModels().getModel(CRYSTAL);
        RenderType crystalType = this.renderer.getRenderType(info.renderState(), CRYSTAL_TEXTURE);
        if (crystal != null && crystalType != null) {
            tasks.submitCustomGeometry(info.poseStack(), crystalType, (pose, buffer) -> {
                PoseStack stack = info.poseStack();
                stack.pushPose();
                stack.last().set(pose);
                stack.translate(0.0F, (5.0F + bob) / 16.0F, 0.0F);
                stack.mulPose(Axis.YP.rotationDegrees(age * 3.0F));
                stack.mulPose(Axis.XP.rotationDegrees(35.0F));
                for (GeoBone top : crystal.topLevelBones()) draw(stack, buffer, top, 0xF000F0, overlay, 0xFFFFFFFF);
                stack.popPose();
            });
        }
        int[] colors = StaffPayloads.ringColors;
        BakedGeoModel spark = GeckoLibResources.getBakedModels().getModel(SPARK);
        RenderType sparkType = this.renderer.getRenderType(info.renderState(), SPARK_TEXTURE);
        if (colors.length == 0 || spark == null || sparkType == null) return;
        tasks.submitCustomGeometry(info.poseStack(), sparkType, (pose, buffer) -> {
            PoseStack stack = info.poseStack();
            for (int i = 0; i < colors.length; i++) {
                // Each spark has its own plane and pace, spread evenly along the ring.
                float speed = 0.8F + 0.4F * i / colors.length;
                stack.pushPose();
                stack.last().set(pose);
                stack.translate(0.0F, (5.0F + bob) / 16.0F, 0.0F);
                stack.mulPose(Axis.YP.rotationDegrees(i * 360.0F / colors.length));
                stack.mulPose(Axis.XP.rotationDegrees(i * 47.0F));
                stack.mulPose(Axis.YP.rotationDegrees(age * 8.0F * speed));
                stack.translate(6.0F / 16.0F, 0.0F, 0.0F);
                for (GeoBone top : spark.topLevelBones()) draw(stack, buffer, top, 0xF000F0, overlay, 0xFF000000 | colors[i]);
                stack.popPose();
            }
        });
    }

    private static void draw(PoseStack stack, VertexConsumer buffer, GeoBone bone, int light, int overlay, int color) {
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
        for (GeoBone child : bone.children()) draw(stack, buffer, child, light, overlay, color);
        stack.popPose();
    }
}
