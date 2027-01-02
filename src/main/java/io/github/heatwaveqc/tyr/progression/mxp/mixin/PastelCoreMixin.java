package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.PastelPowers;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="earth.terrarium.pastel.attachments.data.azure_dike.AzureDikeProvider",remap=false)
abstract class PastelCoreMixin {
    @ModifyExpressionValue(method="absorbDamage",at=@At(value="INVOKE",
        target="Learth/terrarium/pastel/items/trinkets/PastelTrinketItem;hasEquipped(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/Item;)Z"),require=1,remap=false)
    private static boolean tyr$drawback(boolean physical,LivingEntity actor){
        return physical||PastelPowers.vulnerable(actor);
    }
}
