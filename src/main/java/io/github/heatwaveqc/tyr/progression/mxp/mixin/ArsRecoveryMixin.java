package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.MonkTraining;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Count only a native regeneration write's accepted increase, excluding potions and pool changes. */
@Pseudo
@Mixin(targets="com.hollingsworth.arsnouveau.common.event.ManaCapEvents",remap=false)
public abstract class ArsRecoveryMixin {
    @WrapOperation(method="playerOnTick(Lnet/neoforged/neoforge/event/tick/PlayerTickEvent$Pre;)V",
        at=@At(value="INVOKE",target="Lcom/hollingsworth/arsnouveau/common/capability/ManaCap;addMana(D)D"),require=0,remap=false)
    private static double tyr$recover(@Coerce Object pool,double value,Operation<Double> original,net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre event){
        double before=MxpReflect.number(MxpReflect.call(pool,"getCurrentMana"));
        double result=original.call(pool,value);
        if(event.getEntity() instanceof ServerPlayer player)
            MonkTraining.units(player,"recovery",MxpReflect.number(MxpReflect.call(pool,"getCurrentMana"))-before);
        return result;
    }
}
