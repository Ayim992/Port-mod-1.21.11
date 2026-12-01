package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.galath.GalathBrain;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The boost pips shown while flying on Galath (the original's GalathFlightHud): a full wing per charge, a dark one per spent charge. */
public final class FlightHud {
    private static final Identifier TEXTURE = Main.id("textures/gui/galath_flight_ui.png");
    private static float fade;
    private static int lastCharges;

    private FlightHud() {}

    public static void render(GuiGraphics graphics, DeltaTracker tracker) {
        Minecraft client = Minecraft.getInstance();
        GirlEntity ride = SceneState.flightRide();
        float step = tracker.getRealtimeDeltaTicks() * 0.15F;
        if (ride != null) {
            lastCharges = ride.boostCharges();
            fade = Math.min(1.0F, fade + step);
        } else {
            fade = Math.max(0.0F, fade - step);
        }
        if (fade <= 0.01F || client.options.hideGui) return;
        int alpha = (int)(fade * 255.0F) << 24;
        float scale = 0.5F;
        int spacing = 30;
        float totalWidth = (GalathBrain.MAX_BOOST_CHARGES * spacing - (spacing - 24)) * scale;
        graphics.pose().pushMatrix();
        graphics.pose().translate(graphics.guiWidth() / 2.0F - totalWidth / 2.0F, graphics.guiHeight() - 82.0F);
        graphics.pose().scale(scale, scale);
        for (int i = 0; i < GalathBrain.MAX_BOOST_CHARGES; i++) {
            int x = i * spacing;
            if (i < lastCharges) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, 0, 0.0F, 0.0F, 24, 37, 256, 256, 0xFFFFFF | alpha);
            } else {
                graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 2, 3, 24.0F, 2.0F, 20, 32, 256, 256, 0xFFFFFF | alpha);
            }
        }
        graphics.pose().popMatrix();
    }
}
