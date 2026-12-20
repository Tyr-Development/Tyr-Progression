package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrushableBlockEntity.class)
abstract class BrushCompletionMixin {
    // The loot table opens on the first stroke. Only the finishing server stroke returns true.
    @Inject(method="brush(JLnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/Direction;)Z",
            at=@At("RETURN"), require=1)
    private void tyr$finished(long time, Player player, Direction face, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() || !(player instanceof ServerPlayer finisher)) return;
        var original = ((BrushableBlockEntity)(Object)this).getBlockState();
        if (original.is(Blocks.SUSPICIOUS_SAND) || original.is(Blocks.SUSPICIOUS_GRAVEL))
            ProgressionApi.recordExternal(finisher, "tyr_progression:brush_completed");
    }
}
