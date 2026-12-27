package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.JawrAccessories;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.sterner.witchery.feature.bark_belt.BarkBeltHandler",remap=false)
abstract class JawrBarkMixin {
    @Inject(method="tick",at=@At("HEAD"),require=0,remap=false)
    private void tyr$recharge(Player p,CallbackInfo ci) {
        JawrAccessories.bark(p);
    }

    @Inject(method="hurt",at=@At("HEAD"),require=0,remap=false)
    private void tyr$absorb(LivingEntity entity,DamageSource source,float damage,CallbackInfoReturnable<Float> cir) {
        JawrAccessories.bark(entity);
    }
}
