package com.oliver.erydonthemelios.options;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import java.util.List;
import java.util.Set;

public final class OptionPolicy {
    // Neighbour shapes, waterlogging and slab ownership stay with vanilla.
    private static final Set<String> ADJUSTABLE = Set.of("layers", "axis", "top", "facing", "half");

    public static BlockPos anchor(BlockView world, BlockPos pos) { return pos; }

    public static List<Property<?>> controls(BlockView world, BlockPos pos, BlockState state) {
        return state.getProperties().stream().filter(p -> ADJUSTABLE.contains(p.getName())).toList();
    }

    public static List<BlockState> choices(BlockView world, BlockPos pos, BlockState state, Property<?> p) {
        return Options.values(state, p);
    }

    public static boolean apply(ServerPlayerEntity player, BlockPos pos, BlockState old, BlockState state) {
        var world = player.getServerWorld();
        return world.getBlockState(pos) == old && state.canPlaceAt(world, pos)
                && world.setBlockState(pos, state, Block.NOTIFY_ALL);
    }
}
