package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.kobold.StaffPayloads;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The dragon staff's two screens: naming a tribe you are claiming, and the command screen for the tribe you own. */
public final class StaffScreens {
    private StaffScreens() {}

    public static void open(StaffPayloads.Open open) {
        Minecraft client = Minecraft.getInstance();
        client.setScreen(open.kind() == StaffPayloads.OPEN_NAME ? new NameScreen(open.tribe()) : new CommandScreen(open.tribe(), open.summary()));
    }

    /** The original's TribeNameScreen: a name of up to 15 characters, then Claim. */
    public static final class NameScreen extends Screen {
        private final UUID tribe;
        private EditBox name;

        NameScreen(UUID tribe) {
            super(Component.translatable("gui.sexmod.staff.name_title"));
            this.tribe = tribe;
        }

        @Override
        protected void init() {
            this.name = new EditBox(this.font, this.width / 2 - 100, this.height / 2 - 10, 200, 20, this.title);
            this.name.setMaxLength(15);
            this.addRenderableWidget(this.name);
            this.setInitialFocus(this.name);
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.staff.claim"), button -> this.claim()).bounds(this.width / 2 - 50, this.height / 2 + 20, 100, 20).build());
        }

        private void claim() {
            if (this.name.getValue().isBlank()) return; // an empty field sends nothing
            ClientPacketDistributor.sendToServer(new StaffPayloads.Command(StaffPayloads.CLAIM, this.tribe, BlockPos.ZERO, 0, this.name.getValue()));
            this.onClose();
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 30, 0xFFFFFFFF);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    /** The original's direction pad as buttons: mark, follow, task, cancel, egg, markers. */
    public static final class CommandScreen extends Screen {
        private static boolean markers = true;
        private final UUID tribe;
        private final String[] summary;
        private final BlockPos target;
        private final Direction facing;
        private final boolean log;

        CommandScreen(UUID tribe, String summary) {
            super(Component.translatable("gui.sexmod.staff.title"));
            this.tribe = tribe;
            this.summary = summary.split("\\|", -1);
            Minecraft client = Minecraft.getInstance();
            HitResult hit = client.hitResult;
            if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
                this.target = block.getBlockPos();
                this.facing = client.player == null ? Direction.NORTH : client.player.getDirection();
                this.log = client.level != null && client.level.getBlockState(this.target).is(BlockTags.LOGS);
            } else {
                this.target = BlockPos.ZERO;
                this.facing = Direction.NORTH;
                this.log = false;
            }
        }

        public static boolean markersOn() {
            return markers;
        }

        private void send(int command) {
            ClientPacketDistributor.sendToServer(new StaffPayloads.Command(command, this.tribe, this.target, this.facing.get3DDataValue(), ""));
        }

        @Override
        protected void init() {
            int x = this.width / 2 - 105;
            int y = this.height / 2 - 50;
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.staff.follow"), b -> { this.send(StaffPayloads.FOLLOW); this.onClose(); }).bounds(x, y, 100, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.staff.mark"), b -> { this.send(StaffPayloads.MARK); this.onClose(); }).bounds(x + 110, y, 100, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable(this.log ? "gui.sexmod.staff.fell" : "gui.sexmod.staff.mine"),
                    b -> { this.send(this.log ? StaffPayloads.FELL_TREE : StaffPayloads.MINE); this.onClose(); }).bounds(x, y + 26, 100, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.staff.cancel"), b -> { this.send(StaffPayloads.CANCEL); this.onClose(); }).bounds(x + 110, y + 26, 100, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.staff.egg"), b -> { this.send(StaffPayloads.EGG); this.onClose(); }).bounds(x, y + 52, 100, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("gui.sexmod.staff.markers"), b -> markers = !markers).bounds(x + 110, y + 52, 100, 20).build());
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 80, 0xFFFFFFFF);
            if (this.summary.length >= 6) {
                graphics.drawCenteredString(this.font, Component.translatable("gui.sexmod.staff.summary", this.summary[0], this.summary[1], this.summary[2], this.summary[3], this.summary[5]),
                        this.width / 2, this.height / 2 - 66, 0xFFD0D0D0);
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
