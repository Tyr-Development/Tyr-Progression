package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.MalumAttunement;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Gaze checks physical inventory again inside its own native responder.
 * Only the exact virtual stack in this player's current callback also qualifies. */
@Pseudo
@Mixin(targets="com.strawberry.gaze.common.item.curiosities.curios.head.CurioAdaptiveResistanceWheel",remap=false)
abstract class GazeWheelMixin {
    @ModifyExpressionValue(method="incomingDamageEvent",at=@At(value="INVOKE",
        target="Ljava/util/Optional;isEmpty()Z"),require=0,allow=1,remap=false)
    private boolean tyr$wearer(boolean missing,LivingDamageEvent.Pre damage,LivingEntity a,LivingEntity b,ItemStack wheel){
        return missing && !MalumAttunement.owns(damage.getEntity(),wheel);
    }
}
