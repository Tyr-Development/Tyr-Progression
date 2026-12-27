package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.PsiFocus;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.moratan251.psitweaks.common.items.curios.CuriosSlotChecker",remap=false)
abstract class PsiIntrinsicRangeMixin {
    @Inject(method="hasItemInMagicSlot",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$paidRange(Player actor,Class<?> type,CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && PsiFocus.accessory(actor,type)) cir.setReturnValue(true);
    }
}
