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

/** JAWR vampire entrypoint: enforce shared acquisition policy; cures remain untouched. */
@Pseudo
@Mixin(targets = "dev.sterner.witchery.feature.affliction.vampire.VampireLeveling", remap = false)
public abstract class NewbieVampireAcquisitionMixin {
    @Inject(method = "setLevel(Lnet/minecraft/server/level/ServerPlayer;I)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void tmm$denyNewbieVampire(ServerPlayer player, int level, CallbackInfo ci, @Share("entering") LocalBooleanRef entering) {
        if (level > 0 && !NativeSpeciesJoinGuard.permit(
                player, ProviderState.JAWR_VAMPIRE, "Vampire")) {
            ci.cancel();
            return;
        }
        if (level > 0 && player.server.isSameThread())
            entering.set(ProviderFlags.adminSnapshot(player).get(Form.JAWR_VAMPIRE)==Presence.ABSENT);
    }

    @Inject(method = "setLevel(Lnet/minecraft/server/level/ServerPlayer;I)V",
            at = @At("RETURN"), remap = false)
    private void tyr$afterVampireChange(ServerPlayer player, int level, CallbackInfo ci, @Share("entering") LocalBooleanRef entering) {
        Enrollment.nativeChange(player,Form.JAWR_VAMPIRE,entering.get());
    }
}
