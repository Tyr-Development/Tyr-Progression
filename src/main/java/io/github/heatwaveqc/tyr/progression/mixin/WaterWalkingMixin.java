package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.WaterWalking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlock.class)
public abstract class WaterWalkingMixin {
    @Inject(method="getCollisionShape",at=@At("RETURN"),cancellable=true)
    private void tyr$waterSurface(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
                                  CallbackInfoReturnable<VoxelShape> result) {
        if (!result.getReturnValue().isEmpty() || !(context instanceof EntityCollisionContext actor)
                || !(actor.getEntity() instanceof Player player)) return;
        var surface = WaterWalking.collision(player, state.getFluidState(), level, pos, context);
        if (!surface.isEmpty()) result.setReturnValue(surface);
    }
}
