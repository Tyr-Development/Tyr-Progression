package io.github.heatwaveqc.tmm.transformations.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Presence;
import io.github.heatwaveqc.tyr.progression.runtime.Enrollment;
import net.minecraft.server.level.ServerPlayer;
import io.github.heatwaveqc.tmm.transformations.core.NativeSpeciesJoinGuard;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import io.github.heatwaveqc.tmm.transformations.core.ProviderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** JAWR lycanthrope entrypoint: enforce shared acquisition policy; cures remain untouched. */
@Pseudo
@Mixin(targets = "dev.sterner.witchery.feature.affliction.werewolf.WerewolfLeveling", remap = false)
public abstract class NewbieWerewolfAcquisitionMixin {
    @Inject(method = "setLevel(Lnet/minecraft/server/level/ServerPlayer;I)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void tmm$denyNewbieWerewolf(ServerPlayer player, int level, CallbackInfo ci, @Share("entering") LocalBooleanRef entering) {
        if (level > 0 && !NativeSpeciesJoinGuard.permit(
                player, ProviderState.JAWR_LYCANTHROPE, "Werewolf")) {
            ci.cancel();
            return;
        }
        if (level > 0 && player.server.isSameThread())
            entering.set(ProviderFlags.adminSnapshot(player).get(Form.JAWR_WEREWOLF)==Presence.ABSENT);
    }

    @Inject(method = "setLevel(Lnet/minecraft/server/level/ServerPlayer;I)V",
            at = @At("RETURN"), remap = false)
    private void tyr$afterWerewolfChange(ServerPlayer player, int level, CallbackInfo ci, @Share("entering") LocalBooleanRef entering) {
        Enrollment.nativeChange(player,Form.JAWR_WEREWOLF,entering.get());
    }
}
