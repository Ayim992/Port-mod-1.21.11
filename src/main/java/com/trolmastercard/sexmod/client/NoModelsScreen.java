package com.trolmastercard.sexmod.client;

import java.nio.file.Files;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Shown instead of an empty browser when no custom model packs are installed. It offers three ways forward: browse the archive
 * and download single packs, open the folder to drop your own {@code .zip} or {@code .rar} packs in, or read the archive on GitHub.
 */
public class NoModelsScreen extends Screen {
    public static final String ARCHIVE_PAGE = "https://github.com/ReverseEngineeringEnthusiasts/Jenny-Mod-Custom-Models-Archive";
    private final @Nullable String girl;

    public NoModelsScreen(@Nullable String girl) {
        super(Component.translatable("gui.sexmod.nomodels.title"));
        this.girl = girl;
    }

    @Override
    protected void init() {
        int width = 120;
        int gap = 8;
        int x = (this.width - (4 * width + 3 * gap)) / 2;
        int y = this.height / 2 + 24;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.nomodels.browse"), button -> this.minecraft.setScreen(new ModelDownloadScreen(null))).bounds(x, y, width, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.models.open"), button -> {
            try {
                Files.createDirectories(ModelPacks.root());
            } catch (java.io.IOException ignored) {
            }
            net.minecraft.util.Util.getPlatform().openPath(ModelPacks.root());
        }).bounds(x + width + gap, y, width, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.nomodels.github"), button -> net.minecraft.util.Util.getPlatform().openUri(ARCHIVE_PAGE)).bounds(x + 2 * (width + gap), y, width, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), button -> this.onClose()).bounds(x + 3 * (width + gap), y, width, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 40, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.nomodels.body"), this.width / 2, this.height / 2 - 22, 0xFFD0D0D0);
        graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.models.folder", ModelPacks.root().toString()), this.width / 2, this.height / 2 - 8, 0xFFA0A0A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
