package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.ArsAccessories;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="top.theillusivec4.curios.mixin.CuriosUtilMixinHooks",remap=false)
public abstract class ArsCharmConditionsMixin {
    @Inject(method="canWalkOnPowderSnow(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$snow(LivingEntity wearer,CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && ArsAccessories.conditional(wearer,true)) result.setReturnValue(true);
    }
    @Inject(method="canNeutralizePiglins(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$gold(LivingEntity wearer,CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && ArsAccessories.conditional(wearer,false)) result.setReturnValue(true);
    }
}
