package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.GildedMechanics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Goety replaces soul fire contact with a status also used by spells. Keep immunity local to the block. */
@Mixin({BaseFireBlock.class,CampfireBlock.class})
abstract class SoulFireContactMixin {
    @WrapMethod(method="entityInside")
    private void tyr$soulFire(BlockState state,Level level,BlockPos pos,Entity entity,Operation<Void> original){
        if(entity instanceof ServerPlayer player
            && (state.is(Blocks.SOUL_FIRE) || state.is(Blocks.SOUL_CAMPFIRE) && state.getValue(CampfireBlock.LIT))
            && GildedMechanics.fireImmune(player))return;
        original.call(state,level,pos,entity);
    }
}
