package com.oliver.erydonthemelios.gametest;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShapes;

import java.util.ArrayList;
import java.util.List;

/** Check the actual 1.20.1 block states and their registered collision shapes. */
public final class StoneJoinGameTests {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void dryAndWaterloggedJoins(TestContext context) {
        boolean enabled = Boolean.parseBoolean(System.getProperty("erydon.perf.stoneFaceCulling", "true"));
        List<BlockState> boxes = new ArrayList<>();
        for (String shape : List.of("layer", "layer_vertical", "slice_horizontal", "slice_vertical", "post", "slab")) {
            boxes.addAll(block(shape).getStateManager().getStates());
        }
        var world = context.getWorld();
        for (var from : boxes) {
            var fromShape = from.getCollisionShape(world, BlockPos.ORIGIN);
            for (var to : boxes) {
                var toShape = to.getCollisionShape(world, BlockPos.ORIGIN);
                for (Direction side : Direction.values()) {
                    boolean expected = enabled && VoxelShapes.isSideCovered(fromShape, toShape, side);
                    if (from.isSideInvisible(to, side) != expected) {
                        context.assertTrue(false, from + " facing " + side + " against " + to);
                    }
                }
            }
            context.assertTrue(!from.isSideInvisible(Blocks.GLASS.getDefaultState(), Direction.UP),
                    "Do not hide faces against glass");
        }

        for (var cylinder : List.of(block("cylinder_small"), block("cylinder_large"))) {
            for (var from : cylinder.getStateManager().getStates()) {
                var oppositeWater = from.cycle(Properties.WATERLOGGED);
                for (Direction side : Direction.values()) {
                    boolean cap = enabled && side.getAxis() == Direction.Axis.Y;
                    context.assertTrue(from.isSideInvisible(oppositeWater, side) == cap, "Matching cylinder ends");
                    context.assertTrue(!from.isSideInvisible(boxes.get(0), side), "Cylinder and layer");
                }
                var other = block(cylinder == block("cylinder_small") ? "cylinder_large" : "cylinder_small");
                context.assertTrue(!from.isSideInvisible(other.getDefaultState(), Direction.UP), "Unequal cylinder ends");
            }
        }
        context.complete();
    }

    private static Block block(String shape) {
        return Registries.BLOCK.getOrEmpty(new Identifier("themelios", "aganite_" + shape)).orElseThrow();
    }
}
