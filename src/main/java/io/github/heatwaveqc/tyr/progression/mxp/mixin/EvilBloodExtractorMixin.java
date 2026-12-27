package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.EvilCraftPowers;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Replace the initial multiplier only. The native Vein Sword branch assigns, never multiplies again. */
@Pseudo
@Mixin(targets="org.cyclops.evilcraft.item.ItemBloodExtractor",remap=false)
abstract class EvilBloodExtractorMixin {
    @ModifyVariable(method="bloodObtainEvent",at=@At(value="STORE",ordinal=0),ordinal=0,require=0)
    private float tyr$yield(float value,LivingDeathEvent death){
        return EvilCraftPowers.extraction(value,death);
    }
}
