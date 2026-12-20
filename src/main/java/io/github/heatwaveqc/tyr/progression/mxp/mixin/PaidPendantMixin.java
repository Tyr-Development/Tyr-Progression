package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.BareZerker;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** EvilCraft applies each effect before executing its drain. Pair only those two
 * operations in this loop iteration, without recasting or charging again. */
@Pseudo
@Mixin(targets="org.cyclops.evilcraft.item.ItemPrimedPendant",remap=false)
public abstract class PaidPendantMixin {
    @WrapOperation(method="inventoryTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=0,remap=false)
    private boolean tyr$effect(Player player, MobEffectInstance input, Operation<Boolean> original,
                              @Share("tyrPendant") LocalRef<MobEffectInstance> pending) {
        boolean applied = original.call(player,input);
        var live = applied ? player.getEffect(input.getEffect()) : null;
        pending.set(live != null && live.getAmplifier()==input.getAmplifier()
                && live.getDuration()==input.getDuration() ? live : null);
        return applied;
    }

    @WrapOperation(method="inventoryTick",at=@At(value="INVOKE",target="Lorg/cyclops/evilcraft/item/ItemPrimedPendant;consume(ILnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Lnet/neoforged/neoforge/fluids/FluidStack;"),require=0,remap=false)
    private FluidStack tyr$paid(@Coerce Object pendant, int cost, ItemStack stack, Player player,
                                Operation<FluidStack> original, @Share("tyrPendant") LocalRef<MobEffectInstance> pending) {
        var effect=pending.get();
        pending.set(null);
        var paid=original.call(pendant,cost,stack,player);
        if(effect!=null && cost>0 && paid!=null && paid.getAmount()==cost)
            BareZerker.pendant(player,effect,paid);
        return paid;
    }
}
