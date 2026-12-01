package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.FinishScenePayload;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The scene "cum meter": slides in when a scene's intro is over, fills with the animation cues
 * (0.02 slow / 0.04 fast in the original) and, once full, Jump finishes the scene.
 */
public final class HornyMeter {
    private static final Identifier METER = Main.id("textures/gui/hornymeter.png");
    private static final Identifier BUTTONS = Main.id("textures/gui/buttons.png");

    private static boolean visible;
    private static double value;
    private static double smoothed;
    private static float slideIn;
    private static boolean sentFinish;

    private HornyMeter() {}

    public static void show() {
        if (!visible) {
            reset();
            visible = true;
        }
    }

    public static void hide() {
        reset();
        visible = false;
    }

    public static void reset() {
        value = 0.0;
        smoothed = 0.0;
        slideIn = 0.0F;
        sentFinish = false;
    }

    public static void add(double amount) {
        value = Math.min(1.0, value + amount);
    }

    public static boolean visible() {
        return visible;
    }

    public static double value() {
        return value;
    }

    /** Called every client tick: hides the meter outside scenes and turns Jump into "finish" when full. */
    public static void tick(Minecraft client) {
        boolean inScene = client.player != null && client.player.getVehicle() instanceof GirlEntity;
        if (!inScene) {
            if (visible) hide();
            return;
        }
        if (!visible) return;
        slideIn = Math.min(1.0F, slideIn + 1.0F / 25.0F);
        smoothed += (value - smoothed) * 0.2;
        if (value >= 1.0 && !sentFinish && client.screen == null && client.options.keyJump.isDown()) {
            sentFinish = true;
            ClientPacketDistributor.sendToServer(FinishScenePayload.INSTANCE);
        }
    }

    public static void render(GuiGraphics graphics, DeltaTracker tracker) {
        if (!visible || Minecraft.getInstance().options.hideGui) return;
        float slide = Mth.clamp(slideIn, 0.0F, 1.0F);
        graphics.pose().pushMatrix();
        graphics.pose().translate(6.0F, 6.0F);
        graphics.pose().scale(0.5F, 0.5F);
        // frame
        int frameY = (int)Mth.lerp(slide, -200.0F, 10.0F);
        graphics.blit(RenderPipelines.GUI_TEXTURED, METER, 10, frameY, 0.0F, 0.0F, 146, 175, 256, 256);
        // fill and the two indicator "balls"
        int fillHeight = (int)Mth.lerp((float)smoothed, 0.0F, 160.0F);
        int fillV = (int)Mth.lerp((float)smoothed, 167.0F, 8.0F);
        int fillY = (int)Mth.lerp(slide, -45.0F, Mth.lerp((float)smoothed, 178.0F, 18.0F));
        if (fillHeight > 0) graphics.blit(RenderPipelines.GUI_TEXTURED, METER, 67, fillY, 159.0F, fillV, 32, fillHeight, 256, 256);
        float inverse = 1.0F - (float)smoothed;
        int ballHeight = (int)Mth.lerp(inverse, 1.0F, 29.0F);
        int ballV = (int)Mth.lerp(inverse, 169.0F, 141.0F);
        int ballY = (int)Mth.lerp(slide, -58.0F, Mth.lerp(inverse, 178.0F, 149.0F));
        graphics.blit(RenderPipelines.GUI_TEXTURED, METER, 120, ballY, 212.0F, ballV, 28, ballHeight, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, METER, 18, ballY, 212.0F, ballV, 28, ballHeight, 256, 256);
        graphics.pose().popMatrix();
        // hint: Jump finishes once the meter is full
        if (value >= 1.0) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(graphics.guiWidth() / 2.0F - 64.0F, graphics.guiHeight() - 72.0F);
            graphics.pose().scale(0.5F, 0.5F);
            graphics.blit(RenderPipelines.GUI_TEXTURED, BUTTONS, 0, 0, 0.0F, 108.0F, 256, 52, 256, 256);
            graphics.pose().popMatrix();
        }
    }
}
