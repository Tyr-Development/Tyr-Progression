package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import org.spongepowered.asm.mixin.Shadow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticRules;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lootr's brushable block entity does not inherit vanilla's completion hook. */
@Pseudo
@Mixin(targets="noobanidus.mods.lootr.common.block.entity.LootrBrushableBlockEntity",remap=false)
abstract class LootrBrushMixin {
    private static final String BRUSH="IBrushable$brush(JLnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/Direction;)Z";
    @Unique private int tyr$tenths;
    @Shadow(remap=false) private int brushCount;

    @Inject(method=BRUSH,at=@At(value="INVOKE",target="Lnoobanidus/mods/lootr/common/block/entity/LootrBrushableBlockEntity;getCompletionState()I",ordinal=0,shift=At.Shift.AFTER),require=0,remap=false)
    private void tyr$steady(long time,Player player,Direction side,CallbackInfoReturnable<Boolean> result) {
        if (!(player instanceof ServerPlayer p) || !Fieldwork.supportedLootr()) return;
        if (brushCount==0) tyr$tenths=0;
        tyr$tenths=DomesticRules.brushTenths(tyr$tenths,DomesticPaths.scholar(p,"steady_brush"));
        brushCount+=tyr$tenths/10;
        tyr$tenths%=10;
    }

    @WrapOperation(method="dropContent(Lnet/minecraft/world/entity/player/Player;)V",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=0,remap=false)
    private boolean tyr$found(Level level, Entity entity, Operation<Boolean> original,@Local(argsOnly=true) Player player) {
        boolean delivered=original.call(level,entity);
        if (delivered && entity instanceof ItemEntity item && player instanceof ServerPlayer p && Fieldwork.supportedLootr())
            Fieldwork.drop(p,item);
        return delivered;
    }

    @Inject(method=BRUSH,at=@At("RETURN"),require=0,remap=false)
    private void tyr$complete(long time,Player player,Direction side,CallbackInfoReturnable<Boolean> result) {
        var block=(BlockEntity)(Object)this;
        if (!result.getReturnValueZ() || !(player instanceof ServerPlayer p)
                || !Fieldwork.supportedLootr() || !Fieldwork.suspicious(block.getBlockState())) return;
        ProgressionApi.recordExternal(p,"tyr_progression:brush_completed");
        Fieldwork.completed(p,block.getBlockPos());
    }
}
