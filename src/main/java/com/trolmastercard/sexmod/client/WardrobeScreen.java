package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.SetBonesPayload;
import com.trolmastercard.sexmod.WardrobeCode;
import com.trolmastercard.sexmod.wear.WearPart;
import com.trolmastercard.sexmod.wear.WearType;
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
    /** The wear parts ticked as worn (not yet applied), in the order they were put on. */
    private final Set<String> worn = new java.util.LinkedHashSet<>();
    /** Showing the wear parts instead of the bones. */
    private boolean partsMode;
    private EditBox search;
    private String filter = "";
    private int page;
    private int pageSize = 10;
    private Component status = Component.empty();

    public WardrobeScreen(GirlEntity girl) {
        super(Component.translatable("gui.sexmod.wardrobe.title", girl.getDisplayName()));
        this.girl = girl;
        this.hidden.addAll(Arrays.stream(girl.hiddenBones().split(",")).filter(name -> !name.isEmpty()).toList());
        this.worn.addAll(girl.wornParts());
    }

    /** Opens on the wear parts page instead of the bones. */
    public WardrobeScreen showParts() {
        this.partsMode = true;
        return this;
    }

    /** The wear parts ticked as worn (not yet applied). */
    public Set<String> wornParts() {
        return this.worn;
    }

    /** The parts this character can wear, filtered by the search. */
    private List<WearPart> visibleParts() {
        List<WearPart> all = new ArrayList<>(WearRegistry.forGirl(this.girl.girlType()));
        all.removeIf(part -> !this.filter.isEmpty() && !part.name().toLowerCase().contains(this.filter));
        return all;
    }

    /** Puts a part on or takes it off; a part for an anchor spot replaces the one that is already there. */
    public void toggleWorn(WearPart part) {
        if (this.worn.remove(part.name())) return;
        if (part.type() != WearType.CUSTOM_BONE) {
            this.worn.removeIf(name -> {
                WearPart other = WearRegistry.get(name);
                return other != null && other.type() == part.type();
            });
        }
        this.worn.add(part.name());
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
        int x = this.width / 2 - 140;
        this.search = new EditBox(this.font, x, 32, 96, 18, Component.translatable("gui.sexmod.wardrobe.search"));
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

    /** Copy and paste of the clipboard code (the original's "code$parts"), the reskin browser and the bones / parts switch. */
    private void addCodeButtons() {
        if (BodySlidersScreen.applies(this.girl.girlType())) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.body"), b -> Minecraft.getInstance().setScreen(new BodySlidersScreen(this.girl))).bounds(6, 6, 56, 20).build());
        }
        int x = this.width / 2 - 140;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.copy"), b -> this.copy()).bounds(x + 100, 31, 40, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.paste"), b -> this.paste()).bounds(x + 144, 31, 40, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable(this.partsMode ? "gui.sexmod.wardrobe.bones" : "gui.sexmod.wardrobe.parts"), b -> {
            this.partsMode = !this.partsMode;
            this.page = 0;
            this.rebuild();
        }).bounds(x + 188, 31, 46, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.reskins"), b -> ReskinBrowserScreen.show(Minecraft.getInstance(), this.girl.girlType().id.equals("luna") ? "cat" : this.girl.girlType().id)).bounds(x + 238, 31, 46, 20).build());
    }

    public void copy() {
        Minecraft.getInstance().keyboardHandler.setClipboard(WardrobeCode.format(this.girl.girlType(), String.join(",", this.hidden.stream().sorted().toList()), String.join(",", this.worn)));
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
        if (!parsed.parts().isEmpty()) {
            this.worn.clear();
            for (String name : parsed.parts()) {
                WearPart part = WearRegistry.get(name);
                if (part == null || part.fits(this.girl.girlType().id)) this.worn.add(name);
            }
        }
        this.status = Component.translatable("msg.sexmod.wand_pasted", this.hidden.size());
        this.rebuild();
    }

    private void rebuildList() {
        int x = this.width / 2 - 120;
        int y = 56;
        this.pageSize = Math.max(3, (this.height - y - 36) / 21);
        int start = this.page * this.pageSize;
        int total;
        if (this.partsMode) {
            List<WearPart> parts = this.visibleParts();
            total = parts.size();
            for (int i = start; i < Math.min(start + this.pageSize, parts.size()); i++) {
                WearPart part = parts.get(i);
                Component label = Component.literal((this.worn.contains(part.name()) ? "[worn]  " : "[off]   ") + part.name() + "  (" + part.type().name().toLowerCase() + ")");
                this.addRenderableWidget(Button.builder(label, button -> {
                    this.toggleWorn(part);
                    this.rebuild();
                }).bounds(x, y, 240, 20).build());
                y += 21;
            }
        } else {
            List<String> bones = this.visibleBones();
            total = bones.size();
            for (int i = start; i < Math.min(start + this.pageSize, bones.size()); i++) {
                String bone = bones.get(i);
                Component label = Component.literal((this.hidden.contains(bone) ? "[hidden]  " : "[shown]   ") + bone);
                this.addRenderableWidget(Button.builder(label, button -> {
                    if (!this.hidden.remove(bone)) this.hidden.add(bone);
                    this.rebuild();
                }).bounds(x, y, 240, 20).build());
                y += 21;
            }
        }
        int footerY = this.height - 28;
        if (this.page > 0) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.prev"), b -> { this.page--; this.rebuild(); }).bounds(x, footerY, 52, 20).build());
        }
        if (start + this.pageSize < total) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.next"), b -> { this.page++; this.rebuild(); }).bounds(x + 56, footerY, 52, 20).build());
        }
        this.addRenderableWidget(Button.builder(Component.translatable(this.partsMode ? "gui.sexmod.wardrobe.take_off" : "gui.sexmod.wardrobe.show_all"), b -> {
            if (this.partsMode) this.worn.clear();
            else this.hidden.clear();
            this.rebuild();
        }).bounds(x + 112, footerY, 62, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.wardrobe.apply"), b -> this.apply()).bounds(x + 178, footerY, 62, 20).build());
    }

    private void apply() {
        ClientPacketDistributor.sendToServer(new SetBonesPayload(this.girl.getId(), String.join(",", this.hidden)));
        ClientPacketDistributor.sendToServer(new com.trolmastercard.sexmod.SetWearPayload(this.girl.getId(), String.join(",", this.worn)));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, this.status, this.width / 2, 23, 0xFFA0FFA0);
        if (this.partsMode && this.visibleParts().isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.wardrobe.no_parts"), this.width / 2, 80, 0xFFFF8080);
        } else if (!this.partsMode && BoneCatalog.bones(this.girl.girlType()).isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.wardrobe.empty"), this.width / 2, 80, 0xFFFF8080);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
