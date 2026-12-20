package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.Absorption;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remove retained stacks before the ordinary death-drop pipeline can collect them. */
@Mixin(Player.class)
abstract class GroveEquipmentMixin {
    @Inject(method="dropEquipment", at=@At("HEAD"))
    private void tyr$retainAbsorbed(CallbackInfo ci) {
        if ((Object)this instanceof ServerPlayer p) Absorption.retain(p);
    }
}
