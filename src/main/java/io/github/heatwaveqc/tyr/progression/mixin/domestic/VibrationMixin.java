package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Narrow new step and brush signals relative to this listener's own radius. */
@Mixin(VibrationSystem.Listener.class)
abstract class VibrationMixin {
    @Inject(method="handleGameEvent",at=@At("HEAD"),cancellable=true)
    private void tyr$silentDig(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context,
                                Vec3 pos, CallbackInfoReturnable<Boolean> result) {
        if (!(context.sourceEntity() instanceof ServerPlayer p)) return;
        if (!event.is(GameEvent.STEP) && !((event.is(GameEvent.ITEM_INTERACT_START)
                || event.is(GameEvent.ITEM_INTERACT_FINISH)) && p.getUseItem().is(Items.BRUSH))) return;
        int rank=DomesticPaths.scholar(p,"silent_dig");
        if (rank==0) return;
        var listener=(VibrationSystem.Listener)(Object)this;
        var target=listener.getListenerSource().getPosition(level);
        if (target.isPresent() && target.get().distanceTo(pos)>listener.getListenerRadius()*(1-.1*rank))
            result.setReturnValue(false);
    }
}
