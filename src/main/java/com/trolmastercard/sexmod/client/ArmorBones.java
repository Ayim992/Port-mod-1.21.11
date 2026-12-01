package com.trolmastercard.sexmod.client;

import com.trolmastercard.sexmod.GirlType;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The original models' armor and clothing bone groups (HeadArmor/TopArmor/BottomArmor/ShoesArmor and the
 * Attachments/Top/Bottom groups hidden under them), plus the material tints it applied to the armor bones.
 */
public final class ArmorBones {
    public record Groups(List<String> head, List<String> chest, List<String> legs, List<String> feet,
                         List<String> hideForHead, List<String> hideForChest, List<String> hideForLegs) {
        public List<String> armor(int slot) {
            return switch (slot) {
                case 0 -> this.head;
                case 1 -> this.chest;
                case 2 -> this.legs;
                default -> this.feet;
            };
        }

        public List<String> hiddenUnder(int slot) {
            return switch (slot) {
                case 0 -> this.hideForHead;
                case 1 -> this.hideForChest;
                case 2 -> this.hideForLegs;
                default -> List.of();
            };
        }
    }

    private static final List<String> HELMET = List.of("armorHelmet");
    private static final List<String> CHEST = List.of("armorShoulderR", "armorShoulderL", "armorChest", "armorBoobs");
    private static final List<String> LEGS = List.of("armorBootyR", "armorBootyL", "armorPantsLowL", "armorPantsLowR", "armorPantsUpR", "armorPantsUpL", "armorHip");
    private static final List<String> SHOES = List.of("armorShoesL", "armorShoesR");
    private static final Groups NONE = new Groups(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

    private static final Map<GirlType, Groups> GROUPS = Map.of(
            GirlType.JENNY, new Groups(HELMET, CHEST, LEGS, SHOES, List.of(),
                    List.of("boobsFlesh", "upperBodyL", "upperBodyR"),
                    List.of("fleshL", "fleshR", "vagina", "curvesL", "curvesR", "kneeL", "kneeR")),
            GirlType.ELLIE, new Groups(HELMET, CHEST, LEGS, SHOES, List.of("headband"),
                    List.of("boobsFlesh", "upperBodyL", "upperBodyR"),
                    List.of("fleshL", "fleshR", "vagina", "hotpants", "slip", "curvesL", "curvesR", "kneeL", "kneeR")),
            GirlType.BIA, new Groups(HELMET, CHEST, LEGS, SHOES, List.of("leaf7", "leaf8"),
                    List.of("bra", "upperBodyR", "upperBodyL"),
                    List.of("slip", "fleshL", "fleshR", "vagina", "curvesL", "curvesR", "kneeL", "kneeR")),
            GirlType.LUNA, new Groups(HELMET, CHEST, LEGS, SHOES, List.of(),
                    List.of("boobsFlesh", "cloth"),
                    List.of("fleshL", "fleshR", "vagina", "curvesL", "curvesR", "kneeL", "kneeR", "cloth")),
            GirlType.SLIME, new Groups(HELMET, CHEST, LEGS, SHOES, List.of("bigblob"),
                    List.of("boobsFlesh", "upperBodyL", "upperBodyR", "cloth"),
                    List.of("fleshL", "fleshR", "vagina", "curvesL", "curvesR", "kneeL", "kneeR")),
            GirlType.BEE, new Groups(HELMET, CHEST, LEGS, SHOES, List.of("band", "feeler", "feeler2", "brow", "brow2", "brow3", "brow4"),
                    List.of("boobsFlesh", "upperBodyL", "upperBodyR"),
                    List.of("sideL", "sideR", "fleshL", "fleshR", "vagina", "curvesL", "curvesR", "kneeL", "kneeR")),
            GirlType.ALLIE, new Groups(HELMET, CHEST, List.of(), List.of(), List.of(),
                    List.of("boobsFlesh", "clothes", "clothesR", "clothesL"), List.of()),
            GirlType.GALATH, new Groups(HELMET, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));

    private ArmorBones() {}

    public static Groups of(GirlType type) {
        return GROUPS.getOrDefault(type, NONE);
    }

    /** Equipment slot order used in the render data: 0 head, 1 chest, 2 legs, 3 feet. */
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** RGB tint for an armor piece (the original tinted by material), or -1 if the stack is not armor. */
    public static int tint(ItemStack stack) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        if (stack.isEmpty() || equippable == null) return -1;
        String material = equippable.assetId().map(key -> key.identifier().getPath()).orElse("");
        if (material.contains("leather")) {
            var dye = stack.get(DataComponents.DYED_COLOR);
            return dye == null ? 0xA06540 : dye.rgb() & 0xFFFFFF;
        }
        if (material.contains("gold")) return 0xF2C230;
        if (material.contains("chain")) return 0x8E9298;
        if (material.contains("iron")) return 0xC8CCD2;
        if (material.contains("diamond")) return 0x38D8CC;
        if (material.contains("netherite")) return 0x4A4348;
        if (material.contains("copper")) return 0xC97B5A;
        if (material.contains("turtle")) return 0x5FB04A;
        return 0xB0B0B0;
    }
}
