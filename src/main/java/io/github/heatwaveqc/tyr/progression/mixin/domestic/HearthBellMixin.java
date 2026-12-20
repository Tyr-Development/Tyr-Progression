package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ignore redstone and failed strikes. */
@Mixin(BellBlock.class)
abstract class HearthBellMixin {
    @Inject(method="attemptToRing(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z",at=@At("RETURN"))
    private void tyr$ring(Entity source,Level level,BlockPos pos,Direction face,CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && source instanceof ServerPlayer p) Kitchen.bell(p,pos);
    }
}
