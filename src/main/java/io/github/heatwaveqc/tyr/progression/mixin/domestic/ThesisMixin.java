package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inspect the deposited original after vanilla commits. The lectern retains the book on either outcome. */
@Mixin(LecternBlock.class)
abstract class ThesisMixin {
    @Inject(method="tryPlaceBook",at=@At("RETURN"))
    private static void tyr$submitted(LivingEntity actor, Level level, BlockPos pos, BlockState prior,
                                      ItemStack offered, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && actor instanceof ServerPlayer player
                && level.getBlockEntity(pos) instanceof LecternBlockEntity lectern)
            DomesticPaths.placedBook(player,lectern.getBook());
    }
}
