package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.PrimalRunes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.LootContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.verdantartifice.primalmagick.common.loot.LootModifiers",remap=false)
public abstract class PrimalRuneLootMixin {
    @Inject(method="getEnchantLevel(Lnet/minecraft/world/level/storage/loot/LootContext;Lnet/minecraft/resources/ResourceKey;)I",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$rune(LootContext context, ResourceKey<Enchantment> key, CallbackInfoReturnable<Integer> result) {
        if (result.getReturnValueI() != 0) return;
        int rank = PrimalRunes.loot(context,key);
        if (rank > 0) result.setReturnValue(rank);
    }
}
