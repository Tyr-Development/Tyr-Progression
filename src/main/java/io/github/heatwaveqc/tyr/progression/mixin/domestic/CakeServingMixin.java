package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Attribute only a real native slice. Merely placing or striking a cake never serves it. */
@Mixin(CakeBlock.class)
abstract class CakeServingMixin {
    @WrapOperation(method="eat",at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;eat(IF)V"))
    private static void tyr$slice(FoodData data,int nutrition,float saturation,Operation<Void> original,
            @Local(argsOnly=true) Player diner,@Local(argsOnly=true) BlockPos pos,@Local(argsOnly=true) BlockState state) {
        if (diner instanceof ServerPlayer p) Kitchen.slice(p,pos,state.getValue(CakeBlock.BITES));
        else original.call(data,nutrition,saturation);
    }
}
