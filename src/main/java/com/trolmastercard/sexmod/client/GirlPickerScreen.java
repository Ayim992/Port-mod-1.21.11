package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.form.PickFormPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The girl picker that opens after the horny potion: pick a body, or turn back into yourself. */
public class GirlPickerScreen extends Screen {
    private final String current;

    public GirlPickerScreen(String current) {
        super(Component.translatable("gui.sexmod.picker.title"));
        this.current = current;
    }

    @Override
    protected void init() {
        int y = this.height / 2 - 100;
        for (GirlType type : GirlType.values()) {
            Component label = Component.translatable("entity.sexmod." + type.id);
            Button button = Button.builder(type.id.equals(this.current) ? label.copy().append(" ✔") : label, b -> this.pick(type.id))
                    .bounds(this.width / 2 - 75, y, 150, 20).build();
            this.addRenderableWidget(button);
            y += 22;
        }
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.picker.revert"), b -> this.pick(""))
                .bounds(this.width / 2 - 75, y + 6, 150, 20).build());
    }

    private void pick(String form) {
        ClientPacketDistributor.sendToServer(new PickFormPayload(form));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 118, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
