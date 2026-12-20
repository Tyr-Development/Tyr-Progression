package io.github.heatwaveqc.tyr.progression.enchanting.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.NativeHarvest;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The early empty check and the native Boon loot context must see the same pickaxe. */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apothic_enchanting.enchantments.components.BoonComponent", remap = false)
public abstract class ApothicBoonMixin {
    @ModifyExpressionValue(method = "provideBenefits", at = @At(value = "INVOKE",
        target = "Lnet/neoforged/neoforge/event/level/BlockDropsEvent;getTool()Lnet/minecraft/world/item/ItemStack;"),
        require = 2, allow = 2, remap = false)
    private static ItemStack tyr$boonTool(ItemStack real, BlockDropsEvent event) {
        return NativeHarvest.boonTool(real, event);
    }
}
