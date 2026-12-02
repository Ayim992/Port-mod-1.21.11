package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.ActionPayload;
import com.trolmastercard.sexmod.GirlActions;
import com.trolmastercard.sexmod.GirlEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Right-click menu for a character; the chosen action is validated and paid for on the server. */
public class ActionScreen extends Screen {
    private int pageSize = 8;
    private record Option(String action, Component label) {}

    private final GirlEntity girl;
    private final List<Option> options = new ArrayList<>();
    private int page;

    public ActionScreen(GirlEntity girl) {
        super(Component.translatable("gui.sexmod.title", girl.getDisplayName()));
        this.girl = girl;
        boolean realGalath = girl.isGalath() && !girl.isPlayerForm();
        if (girl.girlType() == com.trolmastercard.sexmod.GirlType.GOBLIN && !girl.isPlayerForm()) {
            // the caught thief offers her two choices
            this.options.add(new Option(GirlActions.USE_HER, Component.translatable("action.sexmod.use_her")));
            this.options.add(new Option(GirlActions.TAKE_STUFF, Component.translatable("action.sexmod.take_stuff")));
            return;
        }
        for (GirlActions.Action action : GirlActions.forType(girl.girlType())) {
            if (GirlActions.HIDDEN.contains(action.id())) continue;
            if (action.id().equals("threesome") && !girl.hasMang()) continue;
            // Ellie: the hug first; only after it her bed scenes (the original's hug gate).
            if (girl.girlType() == com.trolmastercard.sexmod.GirlType.ELLIE && !girl.isPlayerForm()) {
                boolean bedScene = action.id().equals("cowgirl") || action.id().equals("missionary");
                if (girl.hugged() ? (action.id().equals("hug") || action.id().equals("carry")) : bedScene) continue;
            }
            // Galath: the ground scenes only when she is standing; in the air only the ride.
            if (realGalath && !girl.galathBrain().grounded() && !GirlActions.RIDE.equals(action.id())) continue;
            if (!realGalath && GirlActions.RIDE.equals(action.id())) continue; // only a real Galath carries her master
            var me = net.minecraft.client.Minecraft.getInstance().player;
            if (action.extras().masterOnly() && (me == null || !me.getUUID().equals(girl.getOwnerId()))) continue;
            Component name = Component.translatable(action.translationKey());
            Component label = action.cost() == null ? name
                    : Component.translatable("gui.sexmod.cost", name, action.count(), new ItemStack(action.cost()).getHoverName());
            if (action.extras().cost2() != null && action.cost() != null) {
                label = Component.translatable("gui.sexmod.cost2", name, action.count(), new ItemStack(action.cost()).getHoverName(),
                        action.extras().count2(), new ItemStack(action.extras().cost2()).getHoverName());
            }
            this.options.add(new Option(action.id(), label));
        }
        if (girl.girlType().follower && !girl.isPlayerForm() && !girl.isGalath() && (girl.girlType() != com.trolmastercard.sexmod.GirlType.BEE || girl.isTamed())) {
            var me = net.minecraft.client.Minecraft.getInstance().player;
            boolean mine = me != null && me.getUUID().equals(girl.getOwnerId());
            if (!girl.hasOwner()) {
                this.options.add(new Option(GirlActions.FOLLOW, Component.translatable("action.sexmod.follow")));
            } else if (mine) {
                this.options.add(new Option(GirlActions.UNFOLLOW, Component.translatable("action.sexmod.unfollow")));
                if (girl.girlType().companion) this.options.add(new Option(GirlActions.EQUIPMENT, Component.translatable("action.sexmod.equipment")));
                if (girl.girlType().storage) this.options.add(new Option(GirlActions.STORAGE, Component.translatable("action.sexmod.storage")));
            }
            if (!girl.hasOwner() || mine) {
                this.options.add(new Option(GirlActions.SET_HOME, Component.translatable("action.sexmod.sethome")));
                this.options.add(new Option(GirlActions.GO_HOME, Component.translatable("action.sexmod.gohome")));
            }
        }
        if (girl.girlType().hasOutfit()) {
            this.options.add(girl.isDressed()
                    ? new Option(GirlActions.STRIP, Component.translatable("action.sexmod.strip"))
                    : new Option(GirlActions.DRESS, Component.translatable("action.sexmod.dress")));
        }
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 120;
        int y = 48;
        // Fit as many rows as the screen allows above the footer row.
        this.pageSize = Math.max(3, (this.height - y - 36) / 22);
        int start = this.page * this.pageSize;
        for (int i = start; i < Math.min(start + this.pageSize, this.options.size()); i++) {
            Option option = this.options.get(i);
            this.addRenderableWidget(Button.builder(option.label(), button -> this.choose(option)).bounds(x, y, 240, 20).build());
            y += 22;
        }
        int footerY = this.height - 28;
        if (this.page > 0) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.prev"), button -> this.turnPage(-1)).bounds(x, footerY, 75, 20).build());
        }
        if (start + this.pageSize < this.options.size()) {
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.next"), button -> this.turnPage(1)).bounds(x + 82, footerY, 75, 20).build());
        }
        this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.close"), button -> this.onClose()).bounds(x + 165, footerY, 75, 20).build());
    }

    private void turnPage(int delta) {
        this.page += delta;
        this.clearWidgets();
        this.init();
    }

    private void choose(Option option) {
        ClientPacketDistributor.sendToServer(new ActionPayload(this.girl.getId(), option.action()));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.hint"), this.width / 2, 33, 0xFFD0D0D0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
