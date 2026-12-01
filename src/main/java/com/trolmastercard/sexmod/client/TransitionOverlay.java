package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.Main;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The original's black-screen wipe between scene phases (BeeScreen): curtains close, hold, open, ~69 ticks. */
public final class TransitionOverlay {
    private static final Identifier STRIP = Main.id("textures/gui/transitionscreen.png");
    private static final Identifier MIRROR = Main.id("textures/gui/mirroredtransitionscreen.png");
    private static final float TOTAL = 69.0F;
    private static float time = -1.0F;

    private TransitionOverlay() {}

    public static void start() {
        if (time < 0.0F) time = 0.0F;
    }

    public static boolean active() {
        return time >= 0.0F;
    }

    public static void tick() {
        if (time < 0.0F) return;
        time += 1.0F;
        if (time > 30.0F) HornyMeter.hide();
        if (time > TOTAL) time = -1.0F;
    }

    public static void render(GuiGraphics graphics, DeltaTracker tracker) {
        if (time < 0.0F) return;
        float t = Mth.clamp((time + tracker.getGameTimeDeltaPartialTick(false)) / TOTAL, 0.0F, 1.0F);
        // 0 -> 1 closes, hold, 1 -> 0 opens
        float cover = t < 0.25F ? t / 0.25F : t > 0.75F ? (1.0F - t) / 0.25F : 1.0F;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int half = (int)(width / 2 * cover);
        // black curtains from both sides
        graphics.fill(0, 0, half, height, 0xFF000000);
        graphics.fill(width - half, 0, width, height, 0xFF000000);
        // decorative scrolling strips on the curtain edges
        int scroll = (int)(time * 1.5F) % 256;
        for (int y = 0; y < height; y += 256) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, STRIP, Math.max(0, half - 64), y, 0.0F, scroll, 64, Math.min(256, height - y), 256, 256);
            graphics.blit(RenderPipelines.GUI_TEXTURED, MIRROR, Math.min(width - 64, width - half), y, 0.0F, scroll, 64, Math.min(256, height - y), 256, 256);
        }
    }
}
