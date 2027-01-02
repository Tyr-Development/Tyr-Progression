package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.heatwaveqc.tyr.progression.runtime.MartialItems;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.leclowndu93150.thaumaturge.content.equipment.runic.RunicShielding",remap=false)
abstract class RunicEquipmentMixin {
    // The provider still rescans, clamps absorption, waits for recharge and drains ambient Vis.
    @ModifyReturnValue(method="worn",at=@At("RETURN"),require=1,remap=false)
    private static int tyr$offeredRunes(int worn,ServerPlayer owner){
        return worn+MartialItems.runicBonus(owner);
    }
}
