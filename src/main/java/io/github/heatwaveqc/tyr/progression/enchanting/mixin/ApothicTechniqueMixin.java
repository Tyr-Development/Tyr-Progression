package io.github.heatwaveqc.tyr.progression.enchanting.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.ApothicTechniques;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve Apothic's LOW extra roll, LOWEST conversion and single break speed correction. */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apothic_enchanting.ApothEnchEvents", remap = false)
public abstract class ApothicTechniqueMixin {
    @ModifyExpressionValue(method = {"drops", "dropsLowest"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;getWeaponItem()Lnet/minecraft/world/item/ItemStack;"),
        require = 2, allow = 2, remap = false)
    private ItemStack tyr$weapon(ItemStack original, LivingDropsEvent event) {
        return ApothicTechniques.weapon(original, event);
    }

    // In 1.6.4 Scavenger reads the weapon again for the damage-filtered loot condition.
    @ModifyExpressionValue(method = "lambda$drops$1", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;getWeaponItem()Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1, remap = false)
    private static ItemStack tyr$filteredWeapon(ItemStack original, Player player, LivingDropsEvent event) {
        return ApothicTechniques.weapon(original, event);
    }

    @ModifyExpressionValue(method = "breakSpeed(Lnet/neoforged/neoforge/event/entity/player/PlayerEvent$BreakSpeed;)V",
        at = @At(value = "INVOKE", target = "Lorg/apache/commons/lang3/mutable/MutableBoolean;getValue()Ljava/lang/Boolean;"),
        require = 1, allow = 1, remap = false)
    private Boolean tyr$footing(Boolean equipped, PlayerEvent.BreakSpeed event) {
        return equipped || ApothicTechniques.stableFooting(event.getEntity());
    }
}
