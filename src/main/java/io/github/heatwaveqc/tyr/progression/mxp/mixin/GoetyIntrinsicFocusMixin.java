package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The real offhand Focus retains all enchantments and native conditions. */
@Pseudo
@Mixin(targets="com.Polarice3.Goety.api.items.magic.IWand",remap=false)
public interface GoetyIntrinsicFocusMixin {
    @Inject(method="getFocus(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void tyr$paidFocus(ItemStack wand, CallbackInfoReturnable<ItemStack> result) {
        ItemStack focus = NativeWandFocus.focus(wand);
        if (!focus.isEmpty()) result.setReturnValue(focus);
    }
}
