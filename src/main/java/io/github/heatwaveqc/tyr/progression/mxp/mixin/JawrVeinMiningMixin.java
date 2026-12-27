package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.foundation.WitcheryGear;
import io.github.heatwaveqc.tyr.progression.runtime.JawrAccessories;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The two direct operations must be replaced together for an intrinsic cast.
 * Keep all of JAWR's selection, limits and timing, including for physical rings. */
@Pseudo
@Mixin(targets="dev.sterner.witchery.feature.hags_ring.VeinMiningTracker",remap=false)
abstract class JawrVeinMiningMixin implements JawrAccessories.GuardedTracker {
    @Inject(method="startVeinMining",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void tyr$start(ServerPlayer p,List<BlockPos> positions,CallbackInfo ci) {
        if (!JawrAccessories.begin(this,p,positions)) ci.cancel();
    }

    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void tyr$validate(ServerPlayer p,CallbackInfo ci) {
        if (!JawrAccessories.validate(p)) ci.cancel();
    }

    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/block/Block;dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V"),
        require=1,remap=false)
    private void tyr$defer(BlockState state,Level level,BlockPos pos,BlockEntity be,Entity actor,ItemStack stack,
                           Operation<Void> original,ServerPlayer p) {
        WitcheryGear.drops(JawrAccessories.mining(p),()->original.call(state,level,pos,be,actor,stack));
    }

    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"),require=1,remap=false)
    private boolean tyr$destroy(Level level,BlockPos pos,boolean moving,Operation<Boolean> original,ServerPlayer p) {
        return JawrAccessories.remove(p,level,pos,()->original.call(level,pos,moving));
    }
}
