package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.SpellTraining;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Bind only the actual hurt call after the provider's cancellable pre-event. */
@Pseudo
@Mixin(targets="com.hollingsworth.arsnouveau.api.spell.IDamageEffect",remap=false)
public interface ArsTrainingDamageMixin {
    @WrapOperation(method="attemptDamage",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=0,remap=false)
    private boolean tyr$hurt(Entity target,DamageSource source,float amount,Operation<Boolean> original,
                             Level level,LivingEntity caster,@Coerce Object stats,@Coerce Object context){
        return SpellTraining.arsDamage(context,caster,target,source,()->original.call(target,source,amount));
    }
}
