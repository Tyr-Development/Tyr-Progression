package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="velrondevs.extrabotany.common.item.equipment.bauble.PureDaisyPendantItem$EventHandler",remap=false)
abstract class BotanicalPendantMixin {
    @WrapOperation(method="onPlayerInteract",at=@At(value="INVOKE",target="Lvelrondevs/botania/common/handler/EquipmentHandler;findOrEmpty(Ljava/util/function/Predicate;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private static ItemStack tyr$pendant(Predicate<ItemStack> matches,LivingEntity entity,Operation<ItemStack> original) {
        var real=original.call(matches,entity);
        if (!real.isEmpty()) return real;
        var pendant=BotanicalPowers.accessory(entity,"pure_daisy_pendant");
        return !pendant.isEmpty() && matches.test(pendant) ? pendant : real;
    }
}
