package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.ChantMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Use the original caster argument, never the target or a damage-source fallback.
 * Both words invert their effects on undead. */
@Pseudo
@Mixin(targets={"com.ssblur.scriptor.word.action.HarmAction","com.ssblur.scriptor.word.action.HealAction"},remap=false)
public abstract class ScriptorLivingEffectMixin {
    @WrapOperation(method="apply",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"),require=0,remap=false)
    private void tyr$heal(LivingEntity target,float amount,Operation<Void> original,@Coerce Object caster){
        original.call(target,ChantMagic.written(caster,amount));
    }
    @WrapOperation(method="apply",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=0,remap=false)
    private boolean tyr$harm(LivingEntity target,DamageSource source,float amount,Operation<Boolean> original,@Coerce Object caster){
        return original.call(target,source,ChantMagic.written(caster,amount));
    }
}
