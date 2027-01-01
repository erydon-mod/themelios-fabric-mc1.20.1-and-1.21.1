package com.oliver.erydonthemelios.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.SlabBlock;
import net.minecraft.util.math.Direction;

public final class StoneSlabBlock extends SlabBlock {
    public StoneSlabBlock(Settings settings) {
        super(settings);
    }

    @Override
    public boolean isSideInvisible(BlockState state, BlockState neighbor, Direction side) {
        return StoneFaceCulling.hidden(state, neighbor, side);
    }
}
