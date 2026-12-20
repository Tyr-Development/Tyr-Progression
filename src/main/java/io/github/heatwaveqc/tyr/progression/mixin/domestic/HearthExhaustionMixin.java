package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Resolve the maker's food values at native consumption and protect subsequent exhaustion. */
@Mixin(Player.class)
abstract class HearthExhaustionMixin {
    @ModifyVariable(method="eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("HEAD"),argsOnly=true)
    private FoodProperties tyr$serve(FoodProperties food,@Local(argsOnly=true) ItemStack stack) {
        return (Object)this instanceof ServerPlayer p ? Kitchen.serving(p,stack,food) : food;
    }

    @Inject(method="causeFoodExhaustion",at=@At("HEAD"),cancellable=true)
    private void tyr$protect(float amount,CallbackInfo ci) {
        if (amount>0 && (Object)this instanceof ServerPlayer p && Kitchen.protectedFromExhaustion(p)) ci.cancel();
    }
}
