package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Filter only the actual wear on a recipe's returned tool. */
@Mixin(ResultSlot.class)
abstract class PreparedToolMixin {
    @ModifyExpressionValue(method="onTake",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/crafting/RecipeManager;getRemainingItemsFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> tyr$tools(NonNullList<ItemStack> remainders,@Local CraftingInput grid,
            @Local(argsOnly=true) Player player) {
        if (player instanceof ServerPlayer p && Kitchen.preparing(p))
            for (int i=0;i<remainders.size();i++) Kitchen.spare(p,grid.getItem(i),remainders.get(i));
        return remainders;
    }
}
