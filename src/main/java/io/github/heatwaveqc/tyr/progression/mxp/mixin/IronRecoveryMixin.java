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
@Mixin(targets="io.redspace.ironsspellbooks.capabilities.magic.MagicManager",remap=false)
public abstract class IronRecoveryMixin {
    @WrapOperation(method="regenPlayerMana(Lnet/minecraft/server/level/ServerPlayer;Lio/redspace/ironsspellbooks/api/magic/MagicData;)Z",
        at=@At(value="INVOKE",target="Lio/redspace/ironsspellbooks/api/magic/MagicData;setMana(F)V"),require=0,remap=false)
    private void tyr$recover(@Coerce Object pool,float value,Operation<Void> original,ServerPlayer player){
        double before=MxpReflect.number(MxpReflect.call(pool,"getMana"));
        original.call(pool,value);
        MonkTraining.units(player,"recovery",MxpReflect.number(MxpReflect.call(pool,"getMana"))-before);
    }
}
