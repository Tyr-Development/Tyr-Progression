package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.MalumAttunement;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native duration and sprint tests use this boolean outside the Lodestone responder bus. */
@Pseudo
@Mixin(targets="team.lodestar.lodestone.helpers.CurioHelper",remap=false)
abstract class LodestoneRuneMixin {
    @Inject(method="hasCurioEquipped",at=@At("RETURN"),cancellable=true,require=0)
    private static void tyr$rune(LivingEntity wearer,Item item,CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && MalumAttunement.has(wearer,item)) result.setReturnValue(true);
    }
}
