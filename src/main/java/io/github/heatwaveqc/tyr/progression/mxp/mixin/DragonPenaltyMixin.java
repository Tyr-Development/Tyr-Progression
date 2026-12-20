package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.ascension.DragonProvider;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep shared native species penalties, leaving independent physiology untouched. */
@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.registry.dragon.penalty.DragonPenalty", remap=false)
public abstract class DragonPenaltyMixin {
    @Inject(method="apply(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/Holder;)V",
        at=@At("HEAD"), cancellable=true, require=0, remap=false)
    private void tyr$sharedPenalty(ServerPlayer player, Holder<?> penalty, CallbackInfo callback) {
        if (DragonProvider.suppress(player, penalty)) callback.cancel();
    }
}
