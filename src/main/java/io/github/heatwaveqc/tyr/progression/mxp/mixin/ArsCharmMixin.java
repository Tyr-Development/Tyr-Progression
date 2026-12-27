package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.ArsAccessories;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.github.jarva.arsadditions.setup.registry.CharmRegistry",remap=false)
public abstract class ArsCharmMixin {
    @Inject(method="getCharm(Lnet/minecraft/world/entity/LivingEntity;Lcom/github/jarva/arsadditions/setup/registry/CharmRegistry$CharmType;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$chargedCharm(LivingEntity caster,@Coerce Object type,CallbackInfoReturnable<ItemStack> result) {
        if (!result.getReturnValue().isEmpty()) return;
        var charm = ArsAccessories.charm(caster,type);
        if (!charm.isEmpty()) result.setReturnValue(charm);
    }
}
