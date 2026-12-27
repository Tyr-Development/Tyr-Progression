package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.client.ClientVision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="org.cyclops.evilcraft.entity.monster.EntityVengeanceSpirit",remap=false)
abstract class SpectralSightMixin {
    @Inject(method="isClientVisible()Z",at=@At("RETURN"),cancellable=true,require=0)
    private void tyr$reveal(CallbackInfoReturnable<Boolean> cir){
        if(!cir.getReturnValueZ() && ClientVision.spectral())cir.setReturnValue(true);
    }
}
