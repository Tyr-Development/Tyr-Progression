package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticRules;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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
    @Shadow private int brushCount;
    @Unique private int tyr$tenths;

    // Only native, accepted strokes reach this read. Keep fractional progress on the block.
    @Inject(method="brush",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/entity/BrushableBlockEntity;getCompletionState()I",ordinal=0,shift=At.Shift.AFTER))
    private void tyr$steady(long time, Player player, Direction face, CallbackInfoReturnable<Boolean> result) {
        if (!(player instanceof ServerPlayer p)) return;
        if (brushCount==0) tyr$tenths=0;
        tyr$tenths=DomesticRules.brushTenths(tyr$tenths,DomesticPaths.scholar(p,"steady_brush"));
        brushCount+=tyr$tenths/10;
        tyr$tenths%=10;
    }

    @WrapOperation(method="dropContent",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean tyr$drop(Level level, Entity entity, Operation<Boolean> original,
                             @com.llamalad7.mixinextras.sugar.Local(argsOnly=true) Player player) {
        boolean delivered=original.call(level,entity);
        if (delivered && entity instanceof ItemEntity item && player instanceof ServerPlayer p)
            Fieldwork.drop(p,item);
        return delivered;
    }

    // The loot table opens on the first stroke. Only the finishing server stroke returns true.
    @Inject(method="brush(JLnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/Direction;)Z",
            at=@At("RETURN"), require=1)
    private void tyr$finished(long time, Player player, Direction face, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() || !(player instanceof ServerPlayer finisher)) return;
        var original = ((BrushableBlockEntity)(Object)this).getBlockState();
        if (original.is(Blocks.SUSPICIOUS_SAND) || original.is(Blocks.SUSPICIOUS_GRAVEL)) {
            ProgressionApi.recordExternal(finisher, "tyr_progression:brush_completed");
            Fieldwork.completed(finisher,((BrushableBlockEntity)(Object)this).getBlockPos());
        }
    }
}
