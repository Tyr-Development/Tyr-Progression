package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.IronAssimilation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only extend Iron's own passive predicate. No virtual inventory, attribute or cooldown injection. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.item.curios.CurioBaseItem",remap=false)
public abstract class IronIntrinsicCurioMixin {
    @Inject(method="isEquippedBy(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$internalized(LivingEntity entity, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && entity instanceof ServerPlayer player
                && (Object) this instanceof Item item && IronAssimilation.equipped(player,item))
            result.setReturnValue(true);
    }
}
