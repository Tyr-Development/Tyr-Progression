package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.foundation.ClothingPolicy;
import io.github.heatwaveqc.tyr.progression.runtime.ClothingApi;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Discount clothing only when Lone Druid samples coverage. Malum owns timing and all consequences. */
@Pseudo
@Mixin(targets = "com.sammy.malum.common.geas.pact.earthen.LoneDruidGeas", remap = false)
public abstract class MalumLoneDruidMixin {
    @ModifyExpressionValue(
        method = "update(Lnet/neoforged/neoforge/event/tick/EntityTickEvent$Pre;Lnet/minecraft/world/entity/LivingEntity;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getArmorCoverPercentage()F"),
        require = 0, allow = 1, remap = false)
    private float tyr$discountClothing(float coverage, EntityTickEvent.Pre event, LivingEntity wearer) {
        return ClothingPolicy.discountClothing(coverage, wearer.getArmorSlots(), ClothingApi::isNonProtective);
    }
}
