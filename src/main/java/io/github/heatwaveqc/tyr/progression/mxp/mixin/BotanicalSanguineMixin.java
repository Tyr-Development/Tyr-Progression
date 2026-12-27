package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="velrondevs.extrabotany.common.item.equipment.armor.pleiades_combat_maid.SanguinePleiadesCombatMaidSuitItem$EventHandler",remap=false)
abstract class BotanicalSanguineMixin {
    // Only the post-damage read. Never expose a synthetic item to the physical armor replacement routine.
    @WrapOperation(method="onAttackLiving",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private static ItemStack tyr$sanguine(LivingEntity actor,EquipmentSlot slot,Operation<ItemStack> original) {
        return BotanicalPowers.armor(actor,slot,original.call(actor,slot));
    }
}
