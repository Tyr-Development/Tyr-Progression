package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.NativeLootBonuses;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import org.spongepowered.asm.mixin.Mixin;

/** Include providers such as Primal Magick that finish the count in a cancellable HEAD injection. */
@Mixin(EnchantedCountIncreaseFunction.class)
public abstract class HunterLootingMixin {
    @WrapMethod(method="run")
    private ItemStack tyr$lootCount(ItemStack stack, LootContext context, Operation<ItemStack> original) {
        return NativeLootBonuses.inLootFormula(context, () -> original.call(stack, context));
    }
}
