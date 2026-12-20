package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only the durability debit of the completed brush action can be spared. */
@Mixin(BrushItem.class)
abstract class BrushWearMixin {
    @WrapOperation(method="onUseTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void tyr$salvage(ItemStack stack,int damage,LivingEntity entity,EquipmentSlot slot,Operation<Void> original) {
        if (damage>0 && entity instanceof ServerPlayer p) {
            int rank=DomesticPaths.scholar(p,"salvage");
            if (rank>0 && p.getRandom().nextDouble()<.15*rank) damage--;
        }
        if (damage>0) original.call(stack,damage,entity,slot);
    }
}
