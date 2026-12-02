package com.trolmastercard.sexmod.client;

import java.nio.file.Files;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** /models: the custom model packs that are installed, where they go, and a button to look for changes. */
public class ModelsScreen extends Screen {
    private final List<ModelPacks.Found> packs = ModelPacks.discover();

    public ModelsScreen() {
        super(Component.translatable("gui.sexmod.models.title"));
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 100;
        int y = this.height - 28;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.models.open"), button -> {
            try {
                Files.createDirectories(ModelPacks.root());
            } catch (java.io.IOException ignored) {
            }
            net.minecraft.util.Util.getPlatform().openPath(ModelPacks.root());
        }).bounds(x, y, 98, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.models.reload"), button -> {
            this.onClose();
            ModelPacks.reload();
        }).bounds(x + 102, y, 98, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.models.folder", ModelPacks.root().toString()), this.width / 2, 30, 0xFFA0A0A0);
        int y = 52;
        if (this.packs.isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.models.empty"), this.width / 2, y, 0xFFD0D0D0);
        }
        for (int i = 0; i < Math.min(this.packs.size(), (this.height - 100) / 12); i++) {
            ModelPacks.Found pack = this.packs.get(i);
            graphics.drawString(this.font, Component.literal((pack.zip() ? "[zip] " : "") + pack.title()), this.width / 2 - 100, y, 0xFFFFFFFF);
            y += 12;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
