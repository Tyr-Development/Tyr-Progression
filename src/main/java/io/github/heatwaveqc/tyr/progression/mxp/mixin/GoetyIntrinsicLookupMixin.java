package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.Polarice3.Goety.utils.WandUtil",remap=false)
public abstract class GoetyIntrinsicLookupMixin {
    @Inject(method="findWand(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$castingWand(LivingEntity entity, CallbackInfoReturnable<ItemStack> result) {
        var wand = NativeWandFocus.wand(entity,ItemStack.EMPTY);
        if (!NativeWandFocus.focus(wand).isEmpty()) result.setReturnValue(wand);
    }
}
