package com.trolmastercard.sexmod.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.fml.loading.FMLPaths;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The original mod's adult-content warning, shown on the title screen until confirmed once. */
public class AgeGateScreen extends Screen {
    private static final Path CONFIRMED = FMLPaths.CONFIGDIR.get().resolve("sexmod-age-confirmed");
    private final Screen parent;
    private java.util.List<net.minecraft.util.FormattedCharSequence> text = java.util.List.of();

    public AgeGateScreen(Screen parent) {
        super(Component.translatable("gui.sexmod.age.title"));
        this.parent = parent;
    }

    public static boolean isConfirmed() {
        return Files.exists(CONFIRMED);
    }

    @Override
    protected void init() {
        this.text = this.font.split(Component.translatable("gui.sexmod.age.text"), this.width - 80);
        int y = this.height / 2 + 30;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.age.yes"), button -> {
            try {
                Files.writeString(CONFIRMED, "confirmed\n");
            } catch (IOException ignored) {
                // Without the marker file the warning simply shows again next launch.
            }
            this.minecraft.setScreen(this.parent);
        }).bounds(this.width / 2 - 155, y, 150, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.age.no"), button -> this.minecraft.stop())
                .bounds(this.width / 2 + 5, y, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 50, 0xFFFF5555);
        int lineY = this.height / 2 - 30;
        for (var line : this.text) {
            graphics.drawCenteredString(this.font, line, this.width / 2, lineY, 0xFFFFFFFF);
            lineY += 10;
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
