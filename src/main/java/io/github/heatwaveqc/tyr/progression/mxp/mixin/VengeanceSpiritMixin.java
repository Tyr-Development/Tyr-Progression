package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.EvilCraftPowers;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="org.cyclops.evilcraft.entity.monster.EntityVengeanceSpirit",remap=false)
abstract class VengeanceSpiritMixin {
    @Inject(method="shouldDirectSpiritToPlayer",at=@At("RETURN"),cancellable=true,require=0)
    private static void tyr$invited(LivingDeathEvent death,CallbackInfoReturnable<Boolean> cir){
        if(!cir.getReturnValueZ() && EvilCraftPowers.invite(death))cir.setReturnValue(true);
    }
}
