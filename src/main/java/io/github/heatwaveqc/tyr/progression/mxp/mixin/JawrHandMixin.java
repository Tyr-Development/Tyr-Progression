package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.JawrFocus;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.sterner.witchery.feature.infusion.InfusionHandler",remap=false)
public abstract class JawrHandMixin {
    @Inject(method="hasWitchesHand",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$innerHand(Player player,CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && JawrFocus.hand(player)) result.setReturnValue(true);
    }
}
