package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.JawrAccessories;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.sterner.witchery.feature.mog_and_gulg.MogGulgHandler",remap=false)
abstract class JawrGulgMixin {
    @Inject(method="hasCurio",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$gurdle(LivingEntity wearer,Item item,CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && JawrAccessories.gulg(wearer,item)) cir.setReturnValue(true);
    }
}
