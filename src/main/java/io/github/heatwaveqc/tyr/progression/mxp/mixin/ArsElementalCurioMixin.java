package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.ArsAccessories;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="alexthw.ars_elemental.util.CompatUtils",remap=false)
public abstract class ArsElementalCurioMixin {
    @Inject(method="getCurio(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ltop/theillusivec4/curios/api/SlotResult;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$school(LivingEntity caster,Predicate<ItemStack> filter,CallbackInfoReturnable<Object> result) {
        if (!(MxpReflect.call(result.getReturnValue(),"stack") instanceof ItemStack stack) || !stack.isEmpty()) return;
        var schools = ArsAccessories.elemental(caster,filter);
        if (!schools.isEmpty()) result.setReturnValue(schools.getFirst());
    }

    @Inject(method="getCurios(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ljava/util/List;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$schools(LivingEntity caster,Predicate<ItemStack> filter,CallbackInfoReturnable<List<Object>> result) {
        var schools = ArsAccessories.elemental(caster,filter);
        if (schools.isEmpty()) return;
        var joined = new ArrayList<>(result.getReturnValue());
        joined.addAll(schools);
        result.setReturnValue(joined);
    }
}
