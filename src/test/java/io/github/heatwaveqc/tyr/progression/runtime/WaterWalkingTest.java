package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaterWalkingTest {
    private record Pool(int depth) implements BlockGetter {
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public int getHeight() { return 384; }
        public int getMinBuildHeight() { return -64; }
        public BlockState getBlockState(BlockPos pos) {
            return (pos.getY() > 0 ? Blocks.AIR : pos.getY() > -depth ? Blocks.WATER : Blocks.STONE).defaultBlockState();
        }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        VoxelShape floor(BlockPos pos, double feet, boolean descending) {
            var context = new EntityCollisionContext(descending, feet, ItemStack.EMPTY, f -> false, null) {};
            return WaterWalking.surface(getFluidState(pos), this, pos, context);
        }
    }

    @Test void stepOffShoreAndStayOnTheSurfaceAcrossBlockBoundaries() {
        for (int depth : new int[]{1, 3}) {
            var pool = new Pool(depth);
            double top = pool.getFluidState(BlockPos.ZERO).getHeight(pool, BlockPos.ZERO);
            // The first gravity step crosses into the water block but stays above the fluid.
            double feet = 1;
            double dy = -.08 * .98;
            for (double x : new double[]{0.4, 0.65, 0.95, 1.25, 1.25, 1.25, 1.5, 1.8, 2.1}) {
                var pos = BlockPos.containing(x, 0, 0);
                var floor = pool.floor(pos, feet, false).move(pos.getX(), 0, 0);
                var body = new AABB(x - .3, feet, .2, x + .3, feet + 1.8, .8);
                double movement = floor.collide(Direction.Axis.Y, body, dy);
                assertEquals(Math.max(top, feet + dy), feet + movement, 1e-7);
                feet += movement;
                dy = ((movement == dy ? dy : 0) - .08) * .98;
                assertEquals(.3, floor.collide(Direction.Axis.X, body, .3), 1e-7);
            }
            assertEquals(top, feet, 1e-7);
        }
    }

    @Test void crouchingAndSwimmingNeverFindAnUnderwaterFloor() {
        var pool = new Pool(3);
        double top = pool.getFluidState(BlockPos.ZERO).getHeight(pool, BlockPos.ZERO);
        assertTrue(pool.floor(BlockPos.ZERO, top, true).isEmpty());
        assertTrue(pool.floor(BlockPos.ZERO, top - .01, false).isEmpty());
        assertTrue(pool.floor(BlockPos.ZERO.below(), .1, false).isEmpty());
    }
}
