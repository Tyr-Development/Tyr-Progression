package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.Polarice3.Goety.common.items.magic.DarkWand",remap=false)
public abstract class GoetyIntrinsicWandMixin {
    @WrapOperation(method="use",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private ItemStack tyr$implement(Player player, InteractionHand hand, Operation<ItemStack> original) {
        return NativeWandFocus.wand(player,original.call(player,hand));
    }
    @WrapOperation(method="use",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;startUsingItem(Lnet/minecraft/world/InteractionHand;)V"),require=0,remap=false)
    private void tyr$begin(Player player,InteractionHand hand,Operation<Void> original) {
        if (!NativeWandFocus.start(player)) original.call(player,hand);
    }
    @WrapOperation(method="onUseTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getUseItem()Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private ItemStack tyr$current(LivingEntity player, Operation<ItemStack> original) {
        return NativeWandFocus.wand(player,original.call(player));
    }
    @WrapOperation(method="onUseTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;stopUsingItem()V"),require=0,remap=false)
    private void tyr$cancel(LivingEntity player,Operation<Void> original) {
        if (!NativeWandFocus.stop(player)) original.call(player);
    }
}
