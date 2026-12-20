package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Garden;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the successful native growth branch contributes fractional garden progress. */
@Mixin(CropBlock.class)
abstract class CropGrowthMixin {
    @Inject(method="randomTick",at=@At(value="INVOKE",
            target="Lnet/neoforged/neoforge/common/CommonHooks;fireCropGrowPost(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",shift=At.Shift.AFTER))
    private void tyr$growing(BlockState old,ServerLevel level,BlockPos pos,RandomSource random,CallbackInfo ci) {
        Garden.growth(level,pos,old);
    }
}
