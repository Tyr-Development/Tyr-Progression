package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.CarriedMagic;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.sammy.malum.common.item.curiosities.weapons.staff.AbstractStaffItem",remap=false)
public abstract class MalumStaffChargeMixin {
    @ModifyExpressionValue(method={"onUseTick","releaseUsing"},at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeMap;getValue(Lnet/minecraft/core/Holder;)D"),
        require=0,remap=false)
    private double tyr$staffSeconds(double amount,@Local(argsOnly=true) LivingEntity actor){
        return CarriedMagic.staffSeconds(actor,amount);
    }
}
