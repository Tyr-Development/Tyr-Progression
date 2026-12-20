package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Credit only a thrower's actual potion restoration of a wounded target. */
@Mixin(targets="net.minecraft.world.effect.HealOrHarmMobEffect")
abstract class GrovePotionMixin {
    @WrapOperation(method="applyInstantenousEffect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private void tyr$healing(LivingEntity target,float amount,Operation<Void> original,
        @Local(argsOnly=true,ordinal=0) Entity source,@Local(argsOnly=true,ordinal=1) Entity owner) {
        float before = target.getHealth();
        original.call(target,amount);
        if (source instanceof ThrownPotion && !target.isInvertedHealAndHarm() && owner instanceof ServerPlayer p && target!=p
            && target.getHealth()>before) GrovePaths.potionHeal(p,target);
    }
}
