package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.verdantartifice.primalmagick.common.wands.ManaManager",remap=false)
public abstract class PrimalIntrinsicManaMixin {
    @WrapOperation(method={"getMana","getAllMana","getMaxMana","getOffhandStack"},
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private static ItemStack tyr$typedPool(Player player, Operation<ItemStack> original) {
        return NativeWandFocus.primal(player,original.call(player));
    }
}
