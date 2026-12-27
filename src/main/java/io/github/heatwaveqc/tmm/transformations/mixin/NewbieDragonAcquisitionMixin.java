package io.github.heatwaveqc.tmm.transformations.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import io.github.heatwaveqc.tyr.progression.runtime.paths.ascension.AscensionPaths;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.server.level.ServerPlayer;
import io.github.heatwaveqc.tmm.transformations.core.NativeSpeciesJoinGuard;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dragon Survival species entrypoint: enforce shared acquisition policy without blocking cures. */
@Pseudo
@Mixin(targets = "by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler", remap = false)
public abstract class NewbieDragonAcquisitionMixin {
    @Shadow(remap = false) private Holder<?> dragonSpecies;

    @Inject(method = "setSpecies(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/Holder;Z)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void tmm$denyNewbieDragon(Player player, Holder<?> species, boolean savedForSoul, CallbackInfo ci,
            @Share("newBody") LocalBooleanRef newBody) {
        newBody.set(dragonSpecies == null);
        if (species != null && player instanceof ServerPlayer server
                && !NativeSpeciesJoinGuard.permitDragon(server,
                    species.unwrapKey().map(key -> key.location()).orElse(null))) {
            ci.cancel();
        }
    }
    @Inject(method = "setSpecies(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/Holder;Z)V",
            at = @At("RETURN"), remap = false)
    private void tyr$observeDragonChange(Player player, Holder<?> species, boolean savedForSoul, CallbackInfo ci,
            @Share("newBody") LocalBooleanRef newBody) {
        if (player instanceof ServerPlayer server && server.server.isSameThread()) {
            if (newBody.get() && dragonSpecies != null)
                AscensionPaths.firstBody(server, dragonSpecies.unwrapKey().map(key -> key.location().toString()).orElse(""));
            io.github.heatwaveqc.tyr.progression.runtime.Enrollment.dragonSpeciesChanged(server,newBody.get() && dragonSpecies!=null);
        }
    }
}
