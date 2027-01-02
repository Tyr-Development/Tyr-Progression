package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.MartialItems;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="pixlepix.auracascade.block.entity.KaleidoscopicEnchanterLogic",remap=false)
abstract class KaleidoscopicFistMixin {
    @WrapOperation(method="handleAfterDamage",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"),require=1,remap=false)
    private static ItemStack tyr$pair(LivingEntity owner,Operation<ItemStack> original){
        return MartialItems.paired(owner,original.call(owner));
    }
}
