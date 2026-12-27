package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.ArsAccessories;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.hollingsworth.arsnouveau.api.util.CuriosUtil",remap=false)
public abstract class ArsCurioMixin {
    @Inject(method="getAllWornItems(Lnet/minecraft/world/entity/LivingEntity;)Lnet/neoforged/neoforge/items/IItemHandlerModifiable;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$spellEquipment(LivingEntity caster,CallbackInfoReturnable<IItemHandlerModifiable> result) {
        var actual = result.getReturnValue();
        var projected = ArsAccessories.equipped(caster,actual);
        if (actual!=projected) result.setReturnValue(projected);
    }
}
