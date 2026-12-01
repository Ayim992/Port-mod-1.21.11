package com.trolmastercard.sexmod;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

/**
 * A companion's equipment: slot 0 weapon, 1 bow, 2 helmet, 3 chestplate, 4 leggings, 5 boots, 6 spare
 * (the original's seven slots). The container is nine wide so it fits the vanilla one-row chest screen;
 * the last two slots are disabled.
 */
public class GirlInventory extends SimpleContainer {
    public static final int WEAPON = 0, BOW = 1, HEAD = 2, CHEST = 3, LEGS = 4, FEET = 5, SPARE = 6, USED = 7;

    private final GirlEntity girl;

    public GirlInventory(GirlEntity girl) {
        super(9);
        this.girl = girl;
        this.addListener(container -> girl.syncEquipment());
    }

    public static EquipmentSlot equipmentFor(int slot) {
        return switch (slot) {
            case WEAPON -> EquipmentSlot.MAINHAND;
            case HEAD -> EquipmentSlot.HEAD;
            case CHEST -> EquipmentSlot.CHEST;
            case LEGS -> EquipmentSlot.LEGS;
            case FEET -> EquipmentSlot.FEET;
            default -> null;
        };
    }

    public boolean accepts(int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        return switch (slot) {
            case WEAPON -> !(stack.getItem() instanceof BowItem) && !(stack.getItem() instanceof ArrowItem);
            case BOW -> stack.getItem() instanceof BowItem;
            case HEAD -> this.girl.isValidEquipment(stack, EquipmentSlot.HEAD);
            case CHEST -> this.girl.isValidEquipment(stack, EquipmentSlot.CHEST);
            case LEGS -> this.girl.isValidEquipment(stack, EquipmentSlot.LEGS);
            case FEET -> this.girl.isValidEquipment(stack, EquipmentSlot.FEET);
            case SPARE -> true;
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return this.accepts(slot, stack);
    }

    /** A one-row chest menu over this container whose slots refuse items that do not belong. */
    public ChestMenu createMenu(int containerId, net.minecraft.world.entity.player.Inventory playerInventory) {
        ChestMenu menu = new ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x1, containerId, playerInventory, this, 1);
        for (int i = 0; i < 9; i++) {
            Slot old = menu.slots.get(i);
            final int index = i;
            Slot slot = new Slot(this, i, old.x, old.y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return GirlInventory.this.accepts(index, stack);
                }
            };
            slot.index = i;
            menu.slots.set(i, slot);
        }
        return menu;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.girl.isAlive() && player.distanceToSqr(this.girl) < 64.0;
    }
}
