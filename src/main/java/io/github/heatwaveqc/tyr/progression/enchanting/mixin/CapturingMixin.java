package io.github.heatwaveqc.tyr.progression.enchanting.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.ApothicTechniques;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="dev.shadowsoffire.apothic_spawners.ASEvents",remap=false)
abstract class CapturingMixin {
    @ModifyExpressionValue(method="handleCapturing",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;getWeaponItem()Lnet/minecraft/world/item/ItemStack;"),
        require=1,allow=1,remap=false)
    private ItemStack tyr$capturing(ItemStack original,LivingDropsEvent event) {
        return ApothicTechniques.capturing(original,event);
    }
}
