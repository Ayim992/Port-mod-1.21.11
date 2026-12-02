package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.galath.EscapePayload;
import java.util.Random;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The escape minigame of a wild Galath's pounce (the original's EscapeMinigameHud): press the key the card shows to fill the bar;
 * the prompt changes every 35 ticks, a right key adds 0.08, a wrong one takes 0.04 and the bar drains by 0.006 a tick. A full bar
 * frees you.
 */
public final class EscapeHud {
    private static final Identifier TEXTURE = Main.id("textures/gui/escape_minigame_ui.png");
    private static final float PRESS = 0.08F;
    private static final float WRONG = 0.04F;
    private static final float DECAY = 0.006F;
    private static final int PROMPT_EVERY = 35;
    private static final int SLIDE_IN = 20;
    private static final Random RANDOM = new Random();

    private static boolean active;
    private static float progress;
    private static int timer;
    private static int key = -1;
    private static boolean sent;
    private static int outro;

    private EscapeHud() {}

    public static boolean active() {
        return active;
    }

    public static float progress() {
        return progress;
    }

    /** True while the local player is pinned by a wild Galath and can still try to get away. */
    private static boolean pinned() {
        GirlEntity girl = SceneState.sceneGirl();
        if (girl == null || !girl.isGalath() || girl.hasOwner()) return false;
        String clip = girl.getAnimation().toLowerCase();
        return clip.startsWith("rape") && !clip.startsWith("rape_cum");
    }

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || !pinned()) {
            if (active) {
                active = false;
                outro = SLIDE_IN;
            } else if (outro > 0) {
                outro--;
            }
            progress = 0.0F;
            timer = 0;
            key = -1;
            sent = false;
            return;
        }
        if (!active) {
            active = true;
            outro = 0;
        }
        timer++;
        progress = Math.max(0.0F, progress - DECAY);
        if (timer >= SLIDE_IN && (timer % PROMPT_EVERY == 0 || key < 0)) {
            int previous = key;
            do {
                key = RANDOM.nextInt(4);
            } while (key == previous);
        }
        KeyMapping[] keys = {client.options.keyUp, client.options.keyLeft, client.options.keyDown, client.options.keyRight};
        for (int i = 0; i < keys.length; i++) {
            while (keys[i].consumeClick()) {
                if (timer < SLIDE_IN || key < 0 || sent) continue;
                progress = i == key ? Math.min(1.0F, progress + PRESS) : Math.max(0.0F, progress - WRONG);
            }
        }
        if (progress >= 1.0F && !sent) {
            sent = true;
            ClientPacketDistributor.sendToServer(EscapePayload.INSTANCE);
        }
    }

    public static void render(GuiGraphics graphics, DeltaTracker tracker) {
        if (!active && outro <= 0) return;
        float t = active ? Mth.clamp((timer + tracker.getGameTimeDeltaPartialTick(false)) / SLIDE_IN, 0.0F, 1.0F) : Mth.clamp(outro / (float)SLIDE_IN, 0.0F, 1.0F);
        float slide = t * t * (3.0F - 2.0F * t);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float scale = 0.5F;
        int keySize = 52;
        int total = Math.round(keySize * 4 * scale);
        int x = (width - total) / 2;
        int y = height - Math.round((110.0F) * slide);
        boolean blink = (timer / 2) % 2 == 0;
        for (int i = 0; i < 4; i++) {
            boolean prompt = i == key && blink;
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + i * keySize * scale, y);
            graphics.pose().scale(scale, scale);
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, (float)(i * keySize), prompt ? 52.0F : 0.0F, keySize, keySize, 256, 256);
            graphics.pose().popMatrix();
        }
        int barY = y + Math.round(keySize * scale) + 4;
        graphics.pose().pushMatrix();
        graphics.pose().translate(width / 2.0F - 87.0F * 0.75F, barY);
        graphics.pose().scale(0.75F, 0.75F);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0.0F, 104.0F, 174, 48, 256, 256);
        int fill = Math.round(158.0F * Mth.clamp(progress, 0.0F, 1.0F));
        if (fill > 0) graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 8, 8, 8.0F, 152.0F, fill, 32, 256, 256);
        graphics.pose().popMatrix();
    }
}
