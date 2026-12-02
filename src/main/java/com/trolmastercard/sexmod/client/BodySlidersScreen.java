package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.SetBodyPayload;
import com.trolmastercard.sexmod.goblin.GoblinLook;
import com.trolmastercard.sexmod.kobold.KoboldColor;
import com.trolmastercard.sexmod.kobold.KoboldGenes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The body sliders (the original's character parts screen) for kobolds and goblins: one slider per part with its name, the
 * option it is on and how many there are. A kobold has a size, a body and an eye colour and eight genes; a goblin has her ears,
 * hair, skin, eyes and crown. A change is sent when the slider is let go, and the server checks it like any wardrobe change.
 */
public class BodySlidersScreen extends Screen {
    private static final int ROW_H = 24;

    /** One part: its name, how many options it has and the option it is on. */
    private static final class Row {
        final String name;
        final int options;
        int value;

        Row(String name, int options, int value) {
            this.name = name;
            this.options = options;
            this.value = Math.max(0, Math.min(options - 1, value));
        }
    }

    private final GirlEntity girl;
    private final List<Row> rows = new ArrayList<>();
    private int page;
    private int pageSize = 8;
    private Component status = Component.empty();

    public BodySlidersScreen(GirlEntity girl) {
        super(Component.translatable("gui.sexmod.sliders.title", girl.getDisplayName()));
        this.girl = girl;
        if (girl.girlType() == GirlType.KOBOLD) {
            this.rows.add(new Row("Size", 101, Math.round(girl.bodySize() * 100.0F / 0.25F)));
            this.rows.add(new Row("Body Color", KoboldColor.values().length, KoboldColor.byName(girl.bodyColor()).ordinal()));
            this.rows.add(new Row("Eye Color", KoboldColor.values().length, KoboldColor.byName(girl.eyeColor()).ordinal()));
            int[] genes = KoboldGenes.parse(girl.dna());
            for (int i = 0; i < KoboldGenes.RANGES.length; i++) this.rows.add(new Row(KoboldGenes.NAMES[i], KoboldGenes.RANGES[i], genes[i]));
        } else if (girl.girlType() == GirlType.GOBLIN) {
            int[] genes = GoblinLook.genes(girl.dna());
            for (int i = 0; i < GoblinLook.RANGES.length; i++) this.rows.add(new Row(GOBLIN_NAMES[i], GoblinLook.RANGES[i], genes[i]));
        }
    }

    /** Which characters have body sliders. */
    public static boolean applies(GirlType type) {
        return type == GirlType.KOBOLD || type == GirlType.GOBLIN;
    }

    private static final String[] GOBLIN_NAMES = {"Ear Type", "Left Ear", "Right Ear", "Ear Pattern L", "Ear Pattern R", "Hairstyle", "Hair Color", "Skin Color", "Eye Color", "Crown"};

    /** The option a row is on. */
    public int option(int row) {
        return this.rows.get(row).value;
    }

    /** Moves a row to an option (and sends the change). */
    public void setOption(int row, int option) {
        Row r = this.rows.get(row);
        r.value = Math.max(0, Math.min(r.options - 1, option));
        this.send();
    }

    public int rowCount() {
        return this.rows.size();
    }

    @Override
    protected void init() {
        this.pageSize = Math.max(3, (this.height - 80) / ROW_H);
        int x = this.width / 2 - 110;
        int y = 34;
        int start = this.page * this.pageSize;
        for (int i = start; i < Math.min(start + this.pageSize, this.rows.size()); i++) {
            this.addRenderableWidget(new Slider(x, y, 220, 20, i));
            y += ROW_H;
        }
        int footer = this.height - 28;
        if (this.page > 0) this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.prev"), b -> { this.page--; this.rebuildWidgets(); }).bounds(x, footer, 52, 20).build());
        if (start + this.pageSize < this.rows.size()) this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.next"), b -> { this.page++; this.rebuildWidgets(); }).bounds(x + 56, footer, 52, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(x + 140, footer, 80, 20).build());
    }

    /** Sends the look to the server. */
    private void send() {
        String dna;
        String bodyColor = "";
        String eyeColor = "";
        float size = Float.NaN;
        if (this.girl.girlType() == GirlType.KOBOLD) {
            size = this.rows.get(0).value * 0.25F / 100.0F;
            bodyColor = KoboldColor.values()[this.rows.get(1).value].name();
            eyeColor = KoboldColor.values()[this.rows.get(2).value].name();
            int[] genes = new int[KoboldGenes.RANGES.length];
            for (int i = 0; i < genes.length; i++) genes[i] = this.rows.get(3 + i).value;
            dna = KoboldGenes.join(genes);
        } else {
            int[] genes = new int[GoblinLook.RANGES.length];
            for (int i = 0; i < genes.length; i++) genes[i] = this.rows.get(i).value;
            dna = GoblinLook.join(genes);
        }
        ClientPacketDistributor.sendToServer(new SetBodyPayload(this.girl.getId(), dna, bodyColor, eyeColor, size));
        this.status = Component.translatable("gui.sexmod.sliders.sent");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, this.status, this.width / 2, 22, 0xFFA0FFA0);
        if (this.rows.isEmpty()) graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.sliders.none"), this.width / 2, 60, 0xFF909090);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** A slider that steps through a row's options. */
    private final class Slider extends AbstractSliderButton {
        private final int row;

        Slider(int x, int y, int width, int height, int row) {
            super(x, y, width, height, Component.empty(), position(BodySlidersScreen.this.rows.get(row)));
            this.row = row;
            this.updateMessage();
        }

        private static double position(Row row) {
            return row.options <= 1 ? 0.0 : row.value / (double)(row.options - 1);
        }

        @Override
        protected void updateMessage() {
            Row r = BodySlidersScreen.this.rows.get(this.row);
            this.setMessage(Component.literal(r.name + ": " + (r.value + 1) + "/" + r.options));
        }

        @Override
        protected void applyValue() {
            Row r = BodySlidersScreen.this.rows.get(this.row);
            r.value = r.options <= 1 ? 0 : (int)Math.round(this.value * (r.options - 1));
        }

        @Override
        public void onRelease(MouseButtonEvent event) {
            super.onRelease(event);
            BodySlidersScreen.this.send();
        }
    }
}
