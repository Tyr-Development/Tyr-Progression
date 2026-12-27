package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.foundation.BrewingPractice;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.BrewingReceipts;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.Polarice3.Goety.common.blocks.BrewCauldronBlock",remap=false)
abstract class GoetyBrewPracticeMixin {
    @WrapOperation(method="useItemOn",at=@At(value="INVOKE",
        target="Lcom/Polarice3/Goety/utils/ItemHelper;addAndConsumeItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"),require=0,remap=false)
    private void tyr$bottle(Player player,InteractionHand hand,ItemStack result,Operation<Void> original) {
        var held=player.getItemInHand(hand);
        int before=held.is(Items.GLASS_BOTTLE) ? held.getCount() : 0;
        String id=BrewingReceipts.id(result);
        original.call(player,hand,result);
        var after=player.getItemInHand(hand);
        if(BrewingPractice.goety(id,before,after.is(Items.GLASS_BOTTLE) ? after.getCount() : 0))
            BrewingReceipts.complete(player,"goety","3.2.3");
    }
}
