package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.reskin.ArchiveIndex;
import com.trolmastercard.sexmod.reskin.ModelDownloadManager;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Picks custom model packs from the archive on GitHub instead of pulling the whole ~560 MB archive. The list comes from one
 * cached API call; search by pack, character or path, tick single packs or take everything that matches, and watch one pack
 * download at a time with pause, resume and cancel. Downloads land in {@code sexmod/custom_models/<group>/} and keep going when
 * the screen is closed; {@code /models} brings it back. When a batch finishes the pack list is scanned again.
 */
public class ModelDownloadScreen extends Screen {
    private static final int ROW_H = 12;
    private static final int LIST_TOP = 54;

    private final @Nullable Screen parent;
    private final Set<String> selected = new LinkedHashSet<>();
    private final List<ArchiveIndex.Pack> visible = new ArrayList<>();
    private EditBox search;
    private Button downloadButton;
    private Button pauseButton;
    private String query = "";
    private int scroll;
    private Component status = Component.empty();
    private List<ArchiveIndex.Pack> lastPacks = List.of();

    public ModelDownloadScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.sexmod.download.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ArchiveIndex.setCacheFile(ModelPacks.root().resolve("archive_index.json"));
        ArchiveIndex.loadAsync(false);
        this.search = new EditBox(this.font, 10, 30, 190, 16, Component.translatable("gui.sexmod.reskin.search"));
        this.search.setHint(Component.translatable("gui.sexmod.reskin.search"));
        this.search.setMaxLength(48);
        this.search.setValue(this.query);
        this.search.setResponder(value -> {
            this.query = value.toLowerCase(Locale.ROOT);
            this.rebuild();
        });
        this.addRenderableWidget(this.search);
        // Two rows, each centred, so the buttons fit even at the largest GUI scale.
        int y1 = this.height - 50;
        int y2 = this.height - 26;
        int x1 = this.width / 2 - 150;
        this.downloadButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.download.selected"), button -> this.startSelected()).bounds(x1, y1, 80, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.download.all"), button -> this.start(new ArrayList<>(this.visible))).bounds(x1 + 84, y1, 80, 20).build());
        this.pauseButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.download.pause"), button -> {
            if (ModelDownloadManager.INSTANCE.snapshot().status() == ModelDownloadManager.Status.PAUSED) ModelDownloadManager.INSTANCE.resume();
            else ModelDownloadManager.INSTANCE.pause();
        }).bounds(x1 + 168, y1, 60, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> ModelDownloadManager.INSTANCE.cancel()).bounds(x1 + 232, y1, 68, 20).build());
        int x2 = this.width / 2 - 125;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.models.open"), button -> {
            try {
                Files.createDirectories(ModelPacks.root());
            } catch (java.io.IOException ignored) {
            }
            net.minecraft.util.Util.getPlatform().openPath(ModelPacks.root());
        }).bounds(x2, y2, 90, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.download.refresh"), button -> ArchiveIndex.loadAsync(true)).bounds(x2 + 94, y2, 70, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose()).bounds(x2 + 168, y2, 82, 20).build());
        this.rebuild();
    }

    private void rebuild() {
        this.visible.clear();
        for (ArchiveIndex.Pack pack : this.lastPacks = ArchiveIndex.state().packs()) {
            if (this.query.isEmpty() || pack.path.toLowerCase(Locale.ROOT).contains(this.query)) this.visible.add(pack);
        }
        this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, this.visible.size() - this.rows())));
    }

    private int rows() {
        return Math.max(1, (this.height - LIST_TOP - 98) / ROW_H);
    }

    private void startSelected() {
        List<ArchiveIndex.Pack> picked = new ArrayList<>();
        for (ArchiveIndex.Pack pack : ArchiveIndex.state().packs()) if (this.selected.contains(pack.path)) picked.add(pack);
        this.start(picked);
    }

    private void start(List<ArchiveIndex.Pack> packs) {
        if (packs.isEmpty()) {
            this.status = Component.translatable("gui.sexmod.download.nothing");
            return;
        }
        boolean started = ModelDownloadManager.INSTANCE.start(packs, ModelPacks.root(), () -> this.minecraft.execute(ReskinManager.INSTANCE::rescan));
        this.status = started ? Component.translatable("gui.sexmod.download.started", packs.size(), ModelPacks.root().toString()) : Component.translatable("gui.sexmod.download.busy");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        int row = (int)((event.y() - LIST_TOP) / ROW_H);
        if (event.x() >= 10 && event.x() < this.width - 10 && event.y() >= LIST_TOP && row < this.rows() && this.scroll + row < this.visible.size()) {
            String path = this.visible.get(this.scroll + row).path;
            if (!this.selected.remove(path)) this.selected.add(path);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scroll = Math.max(0, Math.min(Math.max(0, this.visible.size() - this.rows()), this.scroll + (scrollY > 0 ? -3 : 3)));
        return true;
    }

    @Override
    public void tick() {
        if (ArchiveIndex.state().packs() != this.lastPacks) this.rebuild();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        ArchiveIndex.State index = ArchiveIndex.state();
        Component header = index.loading() ? Component.translatable("gui.sexmod.download.loading")
                : index.error() != null ? Component.literal(index.error()) : Component.translatable("gui.sexmod.download.count", this.visible.size(), index.packs().size(), this.selected.size());
        graphics.drawString(this.font, header, 210, 34, index.error() != null ? 0xFFFF6060 : 0xFFA0A0A0);
        graphics.fill(8, LIST_TOP - 2, this.width - 8, LIST_TOP + this.rows() * ROW_H + 2, 0x66000000);
        for (int i = 0; i < this.rows() && this.scroll + i < this.visible.size(); i++) {
            ArchiveIndex.Pack pack = this.visible.get(this.scroll + i);
            int y = LIST_TOP + i * ROW_H;
            boolean picked = this.selected.contains(pack.path);
            if (mouseY >= y && mouseY < y + ROW_H && mouseX >= 10 && mouseX < this.width - 10) graphics.fill(10, y, this.width - 10, y + ROW_H, 0x33FFFFFF);
            graphics.drawString(this.font, picked ? "[x]" : "[ ]", 12, y + 2, picked ? 0xFF55FF55 : 0xFFAAAAAA);
            graphics.drawString(this.font, this.font.plainSubstrByWidth(pack.path, this.width - 110), 36, y + 2, 0xFFFFFFFF);
            String size = ModelDownloadManager.formatBytes(pack.size);
            graphics.drawString(this.font, size, this.width - 14 - this.font.width(size), y + 2, 0xFF909090);
        }

        ModelDownloadManager.Snapshot snapshot = ModelDownloadManager.INSTANCE.snapshot();
        this.pauseButton.setMessage(Component.translatable(snapshot.status() == ModelDownloadManager.Status.PAUSED ? "gui.sexmod.download.resume" : "gui.sexmod.download.pause"));
        this.pauseButton.active = snapshot.status() == ModelDownloadManager.Status.RUNNING || snapshot.status() == ModelDownloadManager.Status.PAUSED;
        this.downloadButton.active = !ModelDownloadManager.INSTANCE.isBusy() && !this.selected.isEmpty();
        int y = this.height - 80;
        graphics.drawCenteredString(this.font, this.statusLine(snapshot), this.width / 2, y, 0xFFFFFF55);
        if (snapshot.status() == ModelDownloadManager.Status.RUNNING || snapshot.status() == ModelDownloadManager.Status.PAUSED) {
            int barW = Math.min(300, this.width - 40);
            int x = this.width / 2 - barW / 2;
            graphics.fill(x, y + 12, x + barW, y + 20, 0xFF333333);
            double done = snapshot.totalBytes() > 0 ? Math.min(1.0, snapshot.doneBytes() / (double)snapshot.totalBytes()) : 0.0;
            graphics.fill(x, y + 12, x + (int)(barW * done), y + 20, 0xFF55AA55);
        }
    }

    private Component statusLine(ModelDownloadManager.Snapshot snapshot) {
        return switch (snapshot.status()) {
            case RUNNING, DOWNLOADING -> Component.translatable("gui.sexmod.download.progress", snapshot.finished() + 1, snapshot.total(), snapshot.current(),
                    ModelDownloadManager.formatBytes(snapshot.currentDone()), ModelDownloadManager.formatBytes(snapshot.currentTotal()), ModelDownloadManager.formatBytes(snapshot.speedBps()));
            case PAUSED -> Component.translatable("gui.sexmod.download.paused", snapshot.finished(), snapshot.total());
            case DONE -> Component.translatable("gui.sexmod.download.done", snapshot.finished());
            case FAILED -> Component.translatable("gui.sexmod.download.failed", snapshot.failed(), snapshot.error());
            case CANCELLED -> Component.translatable("gui.sexmod.download.cancelled");
            default -> this.status;
        };
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
