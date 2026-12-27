package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.CarriedMagic;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets={"com.sammy.malum.common.item.curiosities.weapons.staff.HexStaffItem",
    "com.sammy.malum.common.item.curiosities.weapons.staff.ErosionScepterItem",
    "com.sammy.malum.common.item.curiosities.weapons.staff.UnwindingChaosStaffItem"},remap=false)
public abstract class MalumStaffBoltMixin {
    @ModifyExpressionValue(method="fireProjectile",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeMap;getValue(Lnet/minecraft/core/Holder;)D"),
        require=0,remap=false)
    private double tyr$boltDamage(double amount,@Local(argsOnly=true) LivingEntity actor){
        return CarriedMagic.boltDamage(actor,amount);
    }
}
