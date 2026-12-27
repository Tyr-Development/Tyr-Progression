package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.SentientPowers;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.breakinblocks.neovitae.common.item.sigil.ItemSigilDamned",remap=false)
abstract class SentientDamnedMixin {
    @Inject(method="isCarried",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$owned(Player actor,CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && SentientPowers.damned(actor)) cir.setReturnValue(true);
    }
}
