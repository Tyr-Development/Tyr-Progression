package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GroveSage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hexerei 0.5.0.3 writes the lit state only after checking flint, the bundle and prior unlit state. */
@Pseudo
@Mixin(targets="net.joefoxe.hexerei.block.custom.SageBurningPlate",remap=false)
abstract class GroveSageLightMixin {
    @Inject(method="useItemOn",at=@At(value="INVOKE",ordinal=0,shift=At.Shift.AFTER,
        target="Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
        require=0,remap=false)
    private void tyr$lit(ItemStack stack,BlockState before,Level level,BlockPos pos,Player actor,InteractionHand hand,
                         BlockHitResult hit,CallbackInfoReturnable<ItemInteractionResult> ci) {
        if (actor instanceof ServerPlayer p) GroveSage.light(p,pos);
    }
}
