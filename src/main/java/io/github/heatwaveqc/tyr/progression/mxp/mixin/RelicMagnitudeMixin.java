package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"it.hurts.sskirillss.relics.api.relics.data.AbilityStatData",
                "it.hurts.sskirillss.relics.api.relics.data.SynergyStatData"},remap=false)
public abstract class RelicMagnitudeMixin {
    @Inject(method="getValue()D",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$masteredStat(CallbackInfoReturnable<Double> result) {
        double before = result.getReturnValueD();
        double after = RelicAssimilation.magnitude(this,before);
        if (after != before) result.setReturnValue(after);
    }
}
