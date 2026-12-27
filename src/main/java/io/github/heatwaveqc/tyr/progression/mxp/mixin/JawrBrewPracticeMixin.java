package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.BrewingReceipts;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Both SUCCESS returns follow a completed custom potion or cauldron brewing recipe,
 * inventory insertion (or drop), and executed tank drain. No fluid interaction is observed. */
@Pseudo
@Mixin(targets="dev.sterner.witchery.content.block.cauldron.CauldronBlockEntity",remap=false)
abstract class JawrBrewPracticeMixin {
    @WrapMethod(method="handleGlassBottleInteraction(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/ItemInteractionResult;",require=0,remap=false)
    private ItemInteractionResult tyr$bottle(Player player,ItemStack bottle,Operation<ItemInteractionResult> original) {
        int before=bottle.is(Items.GLASS_BOTTLE) ? bottle.getCount() : 0;
        var result=original.call(player,bottle);
        if(result==ItemInteractionResult.SUCCESS && before==bottle.getCount()+1)
            BrewingReceipts.complete(player,"witchery","0.5.42+mc1.21.1");
        return result;
    }
}
