package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.PsiFocus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="vazkii.psi.common.core.handler.PsiArmorHandler",remap=false)
abstract class PsiIntrinsicArmorMixin {
    // Reuse Psi's own sensor, damage, tick and jump event lifecycle and recursion guard.
    @Inject(method="onEvent",at=@At("TAIL"),require=0,remap=false)
    private static void tyr$innerSuit(@Coerce Object event,CallbackInfo ci) {
        PsiFocus.armor(event);
    }
}
