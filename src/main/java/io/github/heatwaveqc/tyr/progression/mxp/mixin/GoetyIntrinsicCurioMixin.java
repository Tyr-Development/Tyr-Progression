package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Goety 3.2.3 uses both class predicates and exact-item checks for worn powers. */
@Pseudo
@Mixin(targets="com.Polarice3.Goety.utils.CuriosFinder",remap=false)
public abstract class GoetyIntrinsicCurioMixin {
    @Inject(method="findCurio(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/Item;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$exact(LivingEntity owner,Item item,CallbackInfoReturnable<ItemStack> result) {
        if (result.getReturnValue().isEmpty()) tyr$lookup(owner,stack -> stack.is(item),result);
    }
    @Inject(method="findCurio(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$matching(LivingEntity owner,Predicate<ItemStack> match,CallbackInfoReturnable<ItemStack> result) {
        if (result.getReturnValue().isEmpty()) tyr$lookup(owner,match,result);
    }
    @Inject(method="findRing(Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$wanting(Player owner,CallbackInfoReturnable<ItemStack> result) {
        if (result.getReturnValue().isEmpty()) tyr$lookup(owner,stack ->
                BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("ring_of_want"),result);
    }
    @org.spongepowered.asm.mixin.Unique
    private static void tyr$lookup(LivingEntity owner,Predicate<ItemStack> match,CallbackInfoReturnable<ItemStack> result) {
        ItemStack stack = RelicAssimilation.goety(owner,match);
        if (!stack.isEmpty()) result.setReturnValue(stack);
    }
}
