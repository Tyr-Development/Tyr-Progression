package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.SoulHarvestRuntime;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only supply the enchantment input. F&A owns the chance, mob tags and native soul spawns. */
@Pseudo
@Mixin(targets="com.stal111.forbidden_arcanus.common.event.DeathEvents",remap=false)
abstract class ForbiddenSoulLootingMixin {
    @ModifyExpressionValue(method="onLivingDeath",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/damagesource/DamageSource;getWeaponItem()Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private ItemStack tyr$soulWeapon(ItemStack original,LivingDeathEvent event){
        return event.isCanceled()?original:SoulHarvestRuntime.lostSoulWeapon(original,event.getEntity(),event.getSource());
    }
}
