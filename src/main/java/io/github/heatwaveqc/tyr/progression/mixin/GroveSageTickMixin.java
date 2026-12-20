package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GroveSage;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Server-side Hexerei plate ticks only burn the active bundle. Client particles stay native. */
@Pseudo
@Mixin(targets="net.joefoxe.hexerei.tileentity.SageBurningPlateTile",remap=false)
abstract class GroveSageTickMixin {
    @Inject(method="tick()V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void tyr$burn(CallbackInfo ci) {
        if (GroveSage.skipBurn((BlockEntity)(Object)this)) ci.cancel();
    }
}
