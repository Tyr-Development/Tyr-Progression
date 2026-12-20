package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.HexStaffFocus;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Recheck the server's current empty-hand grant before each native pattern. */
@Pseudo
@Mixin(targets = "at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv", remap = false)
public abstract class HexStaffGateMixin {
    @Inject(method = "handleNewPatternOnServer", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void tyr$focus(ServerPlayer player, @Coerce Object message, CallbackInfo ci) {
        if (HexStaffFocus.rejectPattern(player, message)) ci.cancel();
    }
}
