package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GroveHome;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recheck a queued bed return after native vetoes, including any warmup or attempted redirection. */
@Pseudo
@Mixin(targets="dev.ftb.mods.ftbessentials.util.TeleportPos",remap=false)
abstract class GroveHomeMixin implements GroveHome.BedDestination {
    @Unique private GroveHome.Return tyr$request;
    @Unique private static final ThreadLocal<GroveHome.Return> tyr$committing = new ThreadLocal<>();

    @Override public void tyr$bedReturn(GroveHome.Return request) { tyr$request=request; }

    @Inject(method="teleport",at=@At(value="INVOKE",target="Ldev/ftb/mods/ftbessentials/util/TeleportPos;actuallyTeleport(Lnet/minecraft/server/level/ServerPlayer;)Ldev/ftb/mods/ftbessentials/api/TeleportResult;"),require=0,remap=false)
    private void tyr$begin(ServerPlayer player,CallbackInfoReturnable<Object> ci) {
        if (tyr$request!=null) tyr$committing.set(tyr$request);
    }

    @Inject(method="actuallyTeleport",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void tyr$verify(ServerPlayer player,CallbackInfoReturnable<Object> ci) {
        var pending = tyr$committing.get();
        tyr$committing.remove();
        if (pending!=null && (pending!=tyr$request || !pending.valid(player))) ci.setReturnValue(pending.prevented());
    }

    @Inject(method="teleport",at=@At("RETURN"),require=0,remap=false)
    private void tyr$returned(ServerPlayer player,CallbackInfoReturnable<Object> ci) {
        tyr$committing.remove();
        if (tyr$request!=null) tyr$request.finish(player,ci.getReturnValue());
    }
}
