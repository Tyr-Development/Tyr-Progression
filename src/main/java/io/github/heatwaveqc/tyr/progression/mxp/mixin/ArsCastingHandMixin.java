package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.SpellTraining;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Capture the native casting hand before the resolver can launch a delayed spell. */
@Pseudo
@Mixin(targets="com.hollingsworth.arsnouveau.api.spell.AbstractCaster",remap=false)
public abstract class ArsCastingHandMixin {
    @Inject(method="getSpellResolver",at=@At("HEAD"),require=0,remap=false)
    private void tyr$hand(@Coerce Object context,Level level,LivingEntity actor,InteractionHand hand,CallbackInfoReturnable<Object> cir){
        SpellTraining.arsCast(context,actor,hand);
    }
}
