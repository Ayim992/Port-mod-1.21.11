package com.trolmastercard.sexmod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.trolmastercard.sexmod.ActionPayload;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The goblin pad (the original's GalathScreen): hold the key while a goblin rides your shoulder and move the mouse. Left throws her,
 * right offers "use her", which splits into paizuri (up) and anal (down). Letting go of the key commits the choice.
 */
public class GoblinPadScreen extends Screen {
    private static final Identifier TEXTURE = Main.id("textures/gui/command.png");
    private final GirlEntity goblin;
    private final KeyMapping key;
    private float intro;
    private float left;
    private float right;
    private float top;
    private float bottom;
    private int mouseX;
    private int mouseY;
    private boolean committed;

    public GoblinPadScreen(GirlEntity goblin, KeyMapping key) {
        super(Component.empty());
        this.goblin = goblin;
        this.key = key;
    }

    /** The action the pad is on right now: "throw", "paizuri", "nelson" or null for none. */
    public String choice() {
        if (this.left > 0.0F) return "throw";
        if (this.top == 0.0F && this.bottom == 0.0F) return null;
        return this.top > this.bottom ? "paizuri" : "nelson";
    }

    @Override
    public void tick() {
        super.tick();
        this.intro = Math.min(1.0F, this.intro + 0.25F);
        this.left = clamp(this.left + (this.mouseX < this.width / 2 ? 0.25F : -0.25F));
        this.right = clamp(this.right + (this.mouseX > this.width / 2 ? 0.25F : -0.25F));
        this.top = clamp(this.top + (this.mouseY < this.height / 2 - 1 ? 0.25F : -0.25F));
        this.bottom = clamp(this.bottom + (this.mouseY > this.height / 2 ? 0.25F : -0.25F));
        if (this.minecraft != null && this.intro >= 0.5F && !InputConstants.isKeyDown(this.minecraft.getWindow(), this.key.getKey().getValue())) this.onClose();
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    @Override
    public void removed() {
        super.removed();
        if (this.committed) return;
        this.committed = true;
        String choice = this.choice();
        if (choice != null && !this.goblin.isRemoved()) ClientPacketDistributor.sendToServer(new ActionPayload(this.goblin.getId(), choice));
    }

    private static double easeOutBack(double t) {
        double c1 = 1.70158;
        double c3 = 2.70158;
        return 1.0 + c3 * Math.pow(t - 1.0, 3.0) + c1 * Math.pow(t - 1.0, 2.0);
    }

    private void cell(GuiGraphics graphics, int x, int y, float scale, int labelU, int labelV) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, -32, -32, 0.0F, 0.0F, 64, 64, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, -32, -32, (float)labelU, (float)labelV, 64, 64, 256, 256);
        graphics.pose().popMatrix();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        float scale = (float)easeOutBack(Math.min(1.0F, this.intro));
        float spread = (1.0F - scale) * 100.0F;
        int cx = this.width / 2;
        int cy = this.height / 2;
        this.cell(graphics, Math.round(cx - 40 + spread - this.left * 15.0F), Math.round(cy + spread), scale * (1.0F + this.left * 0.5F), 64, 128);
        this.cell(graphics, Math.round(cx + 40 - spread + this.right * 6.0F), Math.round(cy - spread), scale * (1.0F - this.right * 0.5F) + 0.0F, 0, 128);
        if (this.right > 0.0F) {
            this.cell(graphics, Math.round(cx + 40 - spread + this.top * 5.0F + 20), Math.round(cy - 56 - spread - this.top * 2.5F), scale * (0.5F + this.top * 0.5F) * this.right, 128, 128);
            this.cell(graphics, Math.round(cx + 40 - spread + this.bottom * 5.0F + 20), Math.round(cy + 56 - spread + this.bottom * 2.5F), scale * (0.5F + this.bottom * 0.5F) * this.right, 192, 128);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
