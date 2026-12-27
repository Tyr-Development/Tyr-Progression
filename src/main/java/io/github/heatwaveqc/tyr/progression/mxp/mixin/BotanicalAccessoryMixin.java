package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="velrondevs.botania.common.handler.EquipmentHandler",remap=false)
abstract class BotanicalAccessoryMixin {
    @Inject(method="findOrEmpty(Lnet/minecraft/world/item/Item;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;",
        at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$owned(Item item,LivingEntity entity,CallbackInfoReturnable<ItemStack> cir) {
        if (!cir.getReturnValue().isEmpty()) return;
        var owned=BotanicalPowers.accessory(entity,item);
        if (!owned.isEmpty()) cir.setReturnValue(owned);
    }
}
