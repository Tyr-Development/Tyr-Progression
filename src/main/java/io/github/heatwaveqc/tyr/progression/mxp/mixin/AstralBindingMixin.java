package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.AstralBindings;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="hellfirepvp.astralsorcery.common.lumen.binding.LumenBindingType",remap=false)
abstract class AstralBindingMixin {
    @Inject(method="getActiveBinding",at=@At("RETURN"),cancellable=true,remap=false,require=0)
    private void tyr$active(ItemStack stack,LivingEntity actor,CallbackInfoReturnable<Optional<?>> cir) {
        if (cir.getReturnValue().isEmpty() && AstralBindings.equipped(actor,stack)
                && MxpReflect.call(this,"getBinding",stack) instanceof Optional<?> binding)
            cir.setReturnValue(binding);
    }
}
