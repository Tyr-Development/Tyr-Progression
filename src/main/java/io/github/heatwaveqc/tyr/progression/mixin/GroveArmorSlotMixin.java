package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.forge.Plating;
import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.Absorption;
import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.Pixie;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Add server vetoes to inventory armor slots without replacing native binding checks. */
@Mixin(targets="net.minecraft.world.inventory.ArmorSlot")
abstract class GroveArmorSlotMixin {
    @Shadow @Final private LivingEntity owner;
    @Inject(method="mayPickup",at=@At("HEAD"),cancellable=true)
    private void tyr$bind(Player player, CallbackInfoReturnable<Boolean> result) {
        if (owner instanceof ServerPlayer p && (Absorption.bound(p,((Slot)(Object)this).getItem(),false)
                || Plating.bound(p,((Slot)(Object)this).getItem())))
            result.setReturnValue(false);
    }
    @Inject(method="mayPlace",at=@At("HEAD"),cancellable=true)
    private void tyr$clothing(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (owner instanceof ServerPlayer p && (Plating.active(p) || Pixie.forbiddenArmor(p,stack))) result.setReturnValue(false);
    }
}
