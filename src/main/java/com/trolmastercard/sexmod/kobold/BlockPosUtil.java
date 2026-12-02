package com.trolmastercard.sexmod.kobold;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

final class BlockPosUtil {
    private BlockPosUtil() {}

    static BlockPos of(Vec3 at) {
        return BlockPos.containing(at);
    }
}
