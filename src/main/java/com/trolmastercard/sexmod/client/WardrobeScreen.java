package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.SetBonesPayload;
import com.trolmastercard.sexmod.WardrobeCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Girl wand wardrobe: tick bones of the character's model off or on, search by name, apply. */
public class WardrobeScreen extends Screen {
    private final GirlEntity girl;
    private final Set<String> hidden = new HashSet<>();
    private EditBox search;
    private String filter = "";
    private int page;
    private int pageSize = 10;
    private Component status = Component.empty();

    public WardrobeScreen(GirlEntity girl) {
        super(Component.translatable("gui.sexmod.wardrobe.title", girl.getDisplayName()));
        this.girl = girl;
        this.hidden.addAll(Arrays.stream(girl.hiddenBones().split(",")).filter(name -> !name.isEmpty()).toList());
    }

    /** The bones currently ticked as hidden (not yet applied). */
    public Set<String> hiddenBones() {
        return this.hidden;
    }

    private List<String> visibleBones() {
        List<String> all = new ArrayList<>(BoneCatalog.bones(this.girl.girlType()));
        all.removeIf(name -> !this.filter.isEmpty() && !name.toLowerCase().contains(this.filter));
        return all;
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 120;
        this.search = new EditBox(this.font, x, 32, 150, 18, Component.translatable("gui.sexmod.wardrobe.search"));
        this.search.setValue(this.filter);
        this.search.setResponder(value -> {
            this.filter = value.toLowerCase();
            this.page = 0;
            this.rebuild();
        });
        this.addRenderableWidget(this.search);
        this.addCodeButtons();
        this.rebuildList();
    }

    private void rebuild() {
        this.clearWidgets();
        this.addRenderableWidget(this.search);
        this.addCodeButtons();
        this.rebuildList();
    }

    /** Copy and paste of the clipboard code (the original's "code$parts"). */
    private void addCodeButtons() {
        int x = this.width / 2 - 120;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.copy"), b -> this.copy()).bounds(x + 154, 31, 42, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.paste"), b -> this.paste()).bounds(x + 198, 31, 42, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.reskins"), b -> ReskinBrowserScreen.show(Minecraft.getInstance(), this.girl.girlType().id.equals("luna") ? "cat" : this.girl.girlType().id)).bounds(x + 242, 31, 60, 20).build());
    }

    public void copy() {
        Minecraft.getInstance().keyboardHandler.setClipboard(WardrobeCode.format(this.girl.girlType(), String.join(",", this.hidden.stream().sorted().toList())));
        this.status = Component.translatable("msg.sexmod.wand_copied", this.girl.getDisplayName());
    }

    public void paste() {
        WardrobeCode.Parsed parsed = WardrobeCode.parse(Minecraft.getInstance().keyboardHandler.getClipboard());
        if (parsed == null) {
            this.status = Component.translatable("msg.sexmod.wand_bad_code");
            return;
        }
        if (parsed.type() != null && parsed.type() != this.girl.girlType()) {
            this.status = Component.translatable("msg.sexmod.wand_other_character", parsed.type().id);
            return;
        }
        Set<String> known = new HashSet<>(BoneCatalog.bones(this.girl.girlType()));
        this.hidden.clear();
        for (String bone : parsed.bones()) {
            if (known.isEmpty() || known.contains(bone)) this.hidden.add(bone);
        }
        this.status = Component.translatable("msg.sexmod.wand_pasted", this.hidden.size());
        this.rebuild();
    }

    private void rebuildList() {
        int x = this.width / 2 - 120;
        int y = 56;
        List<String> bones = this.visibleBones();
        this.pageSize = Math.max(3, (this.height - y - 36) / 21);
        int start = this.page * this.pageSize;
        for (int i = start; i < Math.min(start + this.pageSize, bones.size()); i++) {
            String bone = bones.get(i);
            Component label = Component.literal((this.hidden.contains(bone) ? "[hidden]  " : "[shown]   ") + bone);
            this.addRenderableWidget(Button.builder(label, button -> {
                if (!this.hidden.remove(bone)) this.hidden.add(bone);
                this.rebuild();
            }).bounds(x, y, 240, 20).build());
            y += 21;
        }
        int footerY = this.height - 28;
        if (this.page > 0) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.prev"), b -> { this.page--; this.rebuild(); }).bounds(x, footerY, 52, 20).build());
        }
        if (start + this.pageSize < bones.size()) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.next"), b -> { this.page++; this.rebuild(); }).bounds(x + 56, footerY, 52, 20).build());
        }
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.show_all"), b -> { this.hidden.clear(); this.rebuild(); }).bounds(x + 112, footerY, 62, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.apply"), b -> this.apply()).bounds(x + 178, footerY, 62, 20).build());
    }

    private void apply() {
        ClientPacketDistributor.sendToServer(new SetBonesPayload(this.girl.getId(), String.join(",", this.hidden)));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, this.status, this.width / 2, 23, 0xFFA0FFA0);
        if (BoneCatalog.bones(this.girl.girlType()).isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.wardrobe.empty"), this.width / 2, 80, 0xFFFF8080);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
