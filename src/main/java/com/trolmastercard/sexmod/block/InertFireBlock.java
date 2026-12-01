package com.trolmastercard.sexmod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The original's SexFireBlock: flames for the dragon-breath and energy-ball effects that never spread and never burn
 * anything. They still set entities on fire. The original's flames stayed until put out; these burn out on their own so
 * an energy ball does not leave litter behind (the one adaptation).
 */
public class InertFireBlock extends BaseFireBlock {
    public static final MapCodec<InertFireBlock> CODEC = simpleCodec(InertFireBlock::new);
    public static final int LIFETIME = 60;

    public InertFireBlock(Properties properties) {
        super(properties, 1.0F);
    }

    @Override
    protected MapCodec<? extends BaseFireBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean canBurn(BlockState state) {
        return false;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && level.getBlockState(pos).is(this)) level.scheduleTick(pos, this, LIFETIME + level.getRandom().nextInt(40));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.removeBlock(pos, false);
    }
}
