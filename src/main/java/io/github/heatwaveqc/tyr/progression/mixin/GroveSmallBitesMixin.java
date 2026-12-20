package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.Pixie;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A preserved serving applies once and bypasses native container creation and finish receipts. */
@Mixin(LivingEntity.class)
abstract class GroveSmallBitesMixin {
    @Inject(method="completeUsingItem",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;finishUsingItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"),cancellable=true)
    private void tyr$sample(CallbackInfo ci) {
        if ((Object)this instanceof ServerPlayer p && Pixie.preserve(p,p.getUseItem())) {
            p.stopUsingItem();
            ci.cancel();
        }
    }
}
