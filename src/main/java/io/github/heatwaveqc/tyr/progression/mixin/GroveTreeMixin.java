package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.Dryad;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A configured feature attempt is insufficient evidence. Observe the actual resulting trunk. */
@Mixin(SaplingBlock.class)
abstract class GroveTreeMixin {
    @Inject(method="advanceTree",at=@At("RETURN"))
    private void tyr$grown(ServerLevel level,BlockPos pos,BlockState state,RandomSource random,CallbackInfo ci) {
        Dryad.grown(level,pos,state);
    }
}
