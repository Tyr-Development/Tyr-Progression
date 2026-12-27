package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.AstralBindings;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="hellfirepvp.astralsorcery.common.crystal.CrystalPropertyCalculator",remap=false)
abstract class AstralStrengthMixin {
    @Inject(method="getLumenBindingEffectRate",at=@At("RETURN"),cancellable=true,remap=false,require=0)
    private static void tyr$benchmark(ItemStack stack,@Coerce Object lumen,CallbackInfoReturnable<Float> cir) {
        if (AstralBindings.intrinsic(stack)) cir.setReturnValue(.8F*cir.getReturnValueF());
    }
}
