package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.CampfireBlock;
import org.spongepowered.asm.mixin.Mixin;

/** A deliberate relight moves the kitchen only after the fire actually changes state. */
@Mixin({FlintAndSteelItem.class,FireChargeItem.class})
abstract class KitchenFireMixin {
    @WrapMethod(method="useOn")
    private InteractionResult tyr$fire(UseOnContext context,Operation<InteractionResult> original) {
        var pos=context.getClickedPos();
        boolean ready=CampfireBlock.canLight(context.getLevel().getBlockState(pos));
        var result=original.call(context);
        if (ready && result.consumesAction() && context.getPlayer() instanceof ServerPlayer p) Kitchen.light(p,pos);
        return result;
    }
}
