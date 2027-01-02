package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.PastelPowers;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import java.util.List;

@Pseudo
@Mixin(targets="earth.terrarium.pastel.api.item.AzureDikeItem",remap=false)
public interface PastelDikeMixin {
    @ModifyExpressionValue(method="recalculate",at=@At(value="INVOKE",
        target="Ltop/theillusivec4/curios/api/type/capability/ICuriosItemHandler;findCurios(Ljava/util/function/Predicate;)Ljava/util/List;"),require=1,remap=false)
    private List<?> tyr$equipment(List<?> equipped,LivingEntity actor){
        return PastelPowers.contributions(equipped,actor);
    }
}
