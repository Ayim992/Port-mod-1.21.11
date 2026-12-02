package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.reskin.ReskinEntry;
import com.trolmastercard.sexmod.reskin.ReskinScanner;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The reskin pack browser, laid out like the vanilla resource pack screen. Left are the packs that are available (filtered by
 * character and search), right is the applied stack: the top pack wins wherever two replace the same file. Click an available
 * pack to apply it on top. On the applied stack, the left part of a row removes the pack and the right part moves it up (top
 * half) or down (bottom half). Every row shows the pack's thumbnail.
 */
public class ReskinBrowserScreen extends Screen {
    private static final int ROW_H = 36;
    private static final int ICON = 32;
    private static final int TOP = 56;
    private static final int BOTTOM_MARGIN = 72;

    private final ReskinManager manager = ReskinManager.INSTANCE;
    private @Nullable String girl;
    private EditBox search;
    private Button girlButton;
    private String query = "";
    private int scrollAvailable;
    private int scrollApplied;
    private Component status = Component.empty();

    public ReskinBrowserScreen(@Nullable String girl) {
        super(Component.translatable("gui.sexmod.reskin.title"));
        this.girl = girl;
        this.status = Component.literal(this.manager.status());
    }

    /** With no packs installed, the download prompt comes first instead of an empty browser. */
    public static void show(Minecraft client, @Nullable String girl) {
        if (ReskinManager.INSTANCE.scan().isEmpty()) client.setScreen(new NoModelsScreen(girl));
        else client.setScreen(new ReskinBrowserScreen(girl));
    }

    @Override
    protected void init() {
        this.search = new EditBox(this.font, this.width - 168, 6, 160, 16, Component.translatable("gui.sexmod.reskin.search"));
        this.search.setHint(Component.translatable("gui.sexmod.reskin.search"));
        this.search.setMaxLength(40);
        this.search.setValue(this.query);
        this.search.setResponder(value -> {
            this.query = value.toLowerCase(Locale.ROOT);
            this.scrollAvailable = 0;
        });
        this.addRenderableWidget(this.search);
        // Two rows, each centred, so the buttons fit even at the largest GUI scale.
        int y1 = this.height - 48;
        int y2 = this.height - 26;
        int x1 = this.width / 2 - 135;
        this.girlButton = this.addRenderableWidget(Button.builder(this.girlLabel(), button -> {
            List<String> girls = new ArrayList<>(ReskinScanner.GIRLS);
            int next = this.girl == null ? 0 : girls.indexOf(this.girl) + 1;
            this.girl = next >= girls.size() ? null : girls.get(next);
            this.scrollAvailable = 0;
            button.setMessage(this.girlLabel());
        }).bounds(x1, y1, 120, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.reskin.rescan"), button -> {
            this.manager.rescan();
            this.status = Component.translatable("gui.sexmod.reskin.rescanned", this.manager.scan().size());
        }).bounds(x1 + 124, y1, 66, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.models.open"), button -> {
            try {
                Files.createDirectories(this.manager.root());
            } catch (java.io.IOException ignored) {
            }
            net.minecraft.util.Util.getPlatform().openPath(this.manager.root());
        }).bounds(x1 + 194, y1, 76, 20).build());
        int x2 = this.width / 2 - 125;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.reskin.download"), button -> this.minecraft.setScreen(new ModelDownloadScreen(this)))
                .bounds(x2, y2, 80, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.reskin.revert"), button -> {
            this.manager.revertAll();
            this.status = Component.translatable("gui.sexmod.reskin.reverted");
        }).bounds(x2 + 84, y2, 80, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose()).bounds(x2 + 168, y2, 82, 20).build());
    }

    private Component girlLabel() {
        return Component.translatable("gui.sexmod.reskin.girl", this.girl == null ? Component.translatable("gui.sexmod.reskin.all") : Component.literal(this.girl));
    }

    private int colWidth() {
        return Math.min(230, (this.width - 30) / 2);
    }

    private int leftX() {
        return this.width / 2 - this.colWidth() - 4;
    }

    private int rightX() {
        return this.width / 2 + 4;
    }

    private int rows() {
        return Math.max(1, (this.height - TOP - BOTTOM_MARGIN) / ROW_H);
    }

    private List<ReskinEntry> available() {
        List<ReskinEntry> list = new ArrayList<>();
        for (ReskinEntry entry : this.manager.scan()) {
            if (this.manager.isApplied(entry)) continue;
            if (this.girl != null && !entry.girls.contains(this.girl)) continue;
            if (!this.query.isEmpty() && !entry.displayName.toLowerCase(Locale.ROOT).contains(this.query) && !entry.girlSummary().contains(this.query)) continue;
            list.add(entry);
        }
        return list;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x();
        double my = event.y();
        if (my < TOP || my >= TOP + this.rows() * ROW_H) return false;
        int row = (int)((my - TOP) / ROW_H);
        int colW = this.colWidth();
        if (mx >= this.leftX() && mx < this.leftX() + colW) {
            List<ReskinEntry> list = this.available();
            int index = this.scrollAvailable + row;
            if (index < list.size()) {
                this.status = this.manager.apply(list.get(index));
                return true;
            }
        } else if (mx >= this.rightX() && mx < this.rightX() + colW) {
            List<ReskinEntry> list = this.manager.appliedEntries();
            int index = this.scrollApplied + row;
            if (index < list.size()) {
                ReskinEntry entry = list.get(index);
                if (mx < this.rightX() + ICON + 4) {
                    this.manager.remove(entry);
                    this.status = Component.translatable("gui.sexmod.reskin.removed", entry.displayName);
                } else if (mx >= this.rightX() + colW - 24) {
                    boolean upper = (my - TOP) % ROW_H < ROW_H / 2.0;
                    this.manager.move(entry, upper ? -1 : 1);
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = scrollY > 0 ? -1 : 1;
        if (mouseX < this.width / 2.0) {
            this.scrollAvailable = Math.max(0, Math.min(Math.max(0, this.available().size() - this.rows()), this.scrollAvailable + step));
        } else {
            this.scrollApplied = Math.max(0, Math.min(Math.max(0, this.manager.appliedEntries().size() - this.rows()), this.scrollApplied + step));
        }
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.manager.uploadPending();
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        int colW = this.colWidth();
        graphics.drawString(this.font, Component.translatable("gui.sexmod.reskin.available"), this.leftX(), TOP - 12, 0xFFA0A0A0);
        graphics.drawString(this.font, Component.translatable("gui.sexmod.reskin.stack"), this.rightX(), TOP - 12, 0xFFA0A0A0);
        graphics.fill(this.leftX() - 2, TOP - 2, this.leftX() + colW + 2, TOP + this.rows() * ROW_H + 2, 0x66000000);
        graphics.fill(this.rightX() - 2, TOP - 2, this.rightX() + colW + 2, TOP + this.rows() * ROW_H + 2, 0x66000000);

        List<ReskinEntry> available = this.available();
        if (available.isEmpty()) this.drawWrapped(graphics, Component.translatable("gui.sexmod.reskin.none"), this.leftX() + colW / 2, TOP + 12, colW - 12);
        for (int i = 0; i < this.rows() && this.scrollAvailable + i < available.size(); i++) {
            this.drawRow(graphics, available.get(this.scrollAvailable + i), this.leftX(), TOP + i * ROW_H, colW, -1, mouseX, mouseY);
        }
        List<ReskinEntry> applied = this.manager.appliedEntries();
        if (applied.isEmpty()) this.drawWrapped(graphics, Component.translatable("gui.sexmod.reskin.none_applied"), this.rightX() + colW / 2, TOP + 12, colW - 12);
        for (int i = 0; i < this.rows() && this.scrollApplied + i < applied.size(); i++) {
            this.drawRow(graphics, applied.get(this.scrollApplied + i), this.rightX(), TOP + i * ROW_H, colW, this.scrollApplied + i, mouseX, mouseY);
        }
        int missing = 0;
        for (String id : this.manager.missingPacks().keySet()) {
            graphics.drawString(this.font, Component.translatable("gui.sexmod.reskin.missing", id), this.rightX(), TOP + this.rows() * ROW_H + 4 + missing * 10, 0xFFFF6060);
            if (++missing >= 2) break;
        }
        graphics.drawCenteredString(this.font, this.status, this.width / 2, this.height - 62, 0xFFFFFF55);
    }

    /** A message centred on {@code centerX}, broken into lines no wider than {@code width}. */
    private void drawWrapped(GuiGraphics graphics, Component text, int centerX, int y, int width) {
        for (var line : this.font.split(text, width)) {
            graphics.drawString(this.font, line, centerX - this.font.width(line) / 2, y, 0xFFB0B0B0);
            y += 10;
        }
    }

    private void drawRow(GuiGraphics graphics, ReskinEntry entry, int x, int y, int colW, int priority, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + colW && mouseY >= y && mouseY < y + ROW_H;
        if (hover) graphics.fill(x, y, x + colW, y + ROW_H - 2, 0x44FFFFFF);
        Identifier thumb = this.manager.thumbnail(entry);
        if (thumb != null) graphics.blit(RenderPipelines.GUI_TEXTURED, thumb, x + 2, y + 1, 0, 0, ICON, ICON, 64, 64, 64, 64);
        else graphics.fill(x + 2, y + 1, x + 2 + ICON, y + 1 + ICON, 0xFF333333);
        String name = this.font.plainSubstrByWidth(entry.displayName, colW - ICON - 34);
        graphics.drawString(this.font, name, x + ICON + 6, y + 4, entry.error == null ? 0xFFFFFFFF : 0xFFFF6060);
        graphics.drawString(this.font, entry.girlSummary() + "  " + entry.flagSummary(), x + ICON + 6, y + 15, 0xFFAAAAAA);
        graphics.drawString(this.font, com.trolmastercard.sexmod.reskin.ModelDownloadManager.formatBytes(entry.totalSize), x + ICON + 6, y + 25, 0xFF808080);
        if (priority >= 0) {
            graphics.drawString(this.font, "#" + (priority + 1), x + colW - 40, y + 4, priority == 0 ? 0xFF55FF55 : 0xFFAAAAAA);
            graphics.drawString(this.font, "^", x + colW - 14, y + 4, 0xFFFFFFFF);
            graphics.drawString(this.font, "v", x + colW - 14, y + 22, 0xFFFFFFFF);
        }
        if (hover) {
            graphics.setTooltipForNextFrame(this.font, Component.literal(entry.displayName + "\n" + entry.files.size() + " files, " + entry.flagSummary()
                    + (entry.error == null ? "" : "\n" + entry.error)), mouseX, mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
