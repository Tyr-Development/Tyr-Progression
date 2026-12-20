package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.UtilityEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Modify the native fruit stack at the successful vanilla pick boundary. */
@Mixin(SweetBerryBushBlock.class)
public abstract class SweetBerryHarvestMixin {
    @ModifyExpressionValue(method="useWithoutItem",at=@At(value="NEW",
        target="(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tyr$matureFruit(ItemStack stack,BlockState state,Level world,BlockPos pos,Player player,BlockHitResult hit){
        if (!(player instanceof ServerPlayer p) || p.level()!=world) return stack;
        var fruit=UtilityEffects.pickedProduce(p,state,stack);
        return state.getValue(SweetBerryBushBlock.AGE)==SweetBerryBushBlock.MAX_AGE
                ? io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Garden.fruit(p,pos,fruit) : fruit;
    }
}
