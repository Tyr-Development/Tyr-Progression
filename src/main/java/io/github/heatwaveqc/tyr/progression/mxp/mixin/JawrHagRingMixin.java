package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.foundation.WitcheryGear;
import io.github.heatwaveqc.tyr.progression.runtime.JawrAccessories;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="dev.sterner.witchery.content.item.WitchesHandItem",remap=false)
abstract class JawrHagRingMixin {
    @ModifyExpressionValue(method="useOn",at=@At(value="INVOKE",target="Ljava/lang/Boolean;booleanValue()Z",ordinal=0),require=0,remap=false)
    private boolean tyr$miner(boolean equipped,UseOnContext context) {
        return equipped || JawrAccessories.ring(context,WitcheryGear.MINER);
    }

    @ModifyExpressionValue(method="useOn",at=@At(value="INVOKE",target="Ljava/lang/Boolean;booleanValue()Z",ordinal=1),require=0,remap=false)
    private boolean tyr$lumber(boolean equipped,UseOnContext context) {
        return equipped || JawrAccessories.ring(context,WitcheryGear.LUMBER);
    }
}
