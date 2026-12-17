package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.NativeLootBonuses;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;
import org.spongepowered.asm.mixin.Mixin;

/** Preserve the actual attacker and victim for the original rare-drop check. */
@Mixin(LootItemRandomChanceWithEnchantedBonusCondition.class)
public abstract class HunterRareLootMixin {
    @WrapMethod(method="test(Lnet/minecraft/world/level/storage/loot/LootContext;)Z")
    private boolean tyr$lootChance(LootContext context, Operation<Boolean> original) {
        return NativeLootBonuses.inLootFormula(context, () -> original.call(context));
    }
}
