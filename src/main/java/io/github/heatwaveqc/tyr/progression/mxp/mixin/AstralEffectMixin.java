package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.AstralBindings;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="hellfirepvp.astralsorcery.common.lumen.binding.effect.LumenBindingEffect",remap=false)
abstract class AstralEffectMixin {
    @WrapOperation(method="forEachEffect(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/Class;Ljava/util/function/BiFunction;)Ljava/util/List;",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getAllSlots()Ljava/lang/Iterable;"),
        require=0,remap=false)
    private static Iterable<ItemStack> tyr$roles(LivingEntity entity,Operation<Iterable<ItemStack>> original) {
        return AstralBindings.include(entity,original.call(entity));
    }
}
