package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.AurealFocus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.stal111.forbidden_arcanus.common.entity.projectile.AurealMissile",remap=false)
public abstract class AurealMissileMixin {
    @WrapOperation(method="onHitEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=0,remap=false)
    private boolean tyr$missile(Entity target,DamageSource source,float amount,Operation<Boolean> hit){
        // Preserve the native magic source. Do not grant melee rewards or rewrite kill credit.
        if (((Projectile)(Object)this).getOwner() instanceof ServerPlayer owner && owner!=target)
            amount=AurealFocus.damage(owner,amount);
        return hit.call(target,source,amount);
    }
}
