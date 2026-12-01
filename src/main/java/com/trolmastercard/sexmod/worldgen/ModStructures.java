package com.trolmastercard.sexmod.worldgen;

import com.trolmastercard.sexmod.Main;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Main.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Main.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<GirlHouseStructure>> GIRL_HOUSE =
            TYPES.register("girl_house", () -> () -> GirlHouseStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> HOUSE_PIECE =
            PIECES.register("girl_house", () -> (StructurePieceType)GirlHousePiece::new);

    private ModStructures() {}
}
