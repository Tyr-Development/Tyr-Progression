package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="velrondevs.extrabotany.common.item.equipment.armor.shadow_warrior.ShadowWarriorArmorItem",remap=false)
abstract class BotanicalShadowTickMixin {
    @WrapOperation(method="shadowiumTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private ItemStack tyr$sunAndShade(LivingEntity actor,EquipmentSlot slot,Operation<ItemStack> original,
            ItemStack stack,Level level,Entity entity,int index,boolean selected) {
        var real=original.call(actor,slot);
        return real.isEmpty() && slot==EquipmentSlot.HEAD && stack.getItem()==(Object)this
            && actor instanceof Player p && BotanicalPowers.selected(p,this) ? stack : real;
    }
}
