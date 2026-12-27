package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import net.minecraft.world.level.storage.loot.LootContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve Curios' loot context for native hat, scarf, heater and Seven Sins callbacks. */
@Pseudo
@Mixin(targets="top.theillusivec4.curios.common.capability.CurioInventoryCapability",remap=false)
public abstract class RelicLootMixin {
    @Inject(method="getFortuneLevel(Lnet/minecraft/world/level/storage/loot/LootContext;)I",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$fortune(LootContext context, CallbackInfoReturnable<Integer> result) {
        int bonus = RelicAssimilation.loot(this,context,"getFortuneLevel");
        if (bonus != 0) result.setReturnValue(result.getReturnValueI() + bonus);
    }
    @Inject(method="getLootingLevel(Lnet/minecraft/world/level/storage/loot/LootContext;)I",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$looting(LootContext context, CallbackInfoReturnable<Integer> result) {
        int bonus = RelicAssimilation.loot(this,context,"getLootingLevel");
        if (bonus != 0) result.setReturnValue(result.getReturnValueI() + bonus);
    }
}
