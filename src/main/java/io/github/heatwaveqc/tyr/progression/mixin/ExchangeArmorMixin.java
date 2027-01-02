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
@Mixin(targets="moze_intel.projecte.events.PlayerEvents",remap=false)
abstract class ExchangeArmorMixin {
    @WrapOperation(method="onLivingDamaged",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;getArmorSlots()Ljava/lang/Iterable;"),require=1,remap=false)
    private static Iterable<ItemStack> tyr$armor(LivingEntity owner,Operation<Iterable<ItemStack>> original){
        return MartialItems.armor(owner,original.call(owner));
    }
}
