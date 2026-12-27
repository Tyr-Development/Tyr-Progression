package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.runtime.SoulHarvestRuntime;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirror the native spirit multiplier only. Never emulate an equipped weapon or named-target overrides. */
@Pseudo
@Mixin(targets="com.klikli_dev.occultism.handlers.PlayerEventHandler",remap=false)
abstract class OccultismKnifeCombatMixin {
    @Inject(method="spiritIesniumDamage",at=@At("RETURN"),require=0,remap=false)
    private static void tyr$spiritFist(LivingIncomingDamageEvent event,CallbackInfo ci){
        if(!event.isCanceled()&&event.getAmount()>0
                &&Selectors.entity("#occultism:healed_by_demons_dream_fruit",event.getEntity())
                &&SoulHarvestRuntime.knife(event.getEntity(),event.getSource()))
            event.setAmount(3*event.getAmount());
    }
}
