package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.CarriedMagic;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Server-side Caster Orb use. Keep its native strict comparison and resonance curve. */
@Pseudo
@Mixin(targets="com.rekindled.embers.network.message.MessageCasterOrb",remap=false)
public abstract class EmberCasterOrbMixin {
    @ModifyExpressionValue(method="lambda$handle$1",at=@At(value="INVOKE",
        target="Lcom/rekindled/embers/api/augment/IAugment;getCost()D",ordinal=0),require=0,remap=false)
    private static double tyr$admit(double amount,@Local ServerPlayer player){
        return CarriedMagic.emberPrice(player,amount);
    }
    @ModifyArg(method="lambda$handle$1",
        at=@At(value="INVOKE",target="Lcom/rekindled/embers/augment/CasterOrbAugment;setCooldown(Ljava/util/UUID;F)V"),
        index=1,require=0,remap=false)
    private static float tyr$cooldown(float ticks,@Local ServerPlayer player){
        return ticks==(int)ticks ? CarriedMagic.ticks(player,(int)ticks,false) : ticks;
    }
    @ModifyArg(method="lambda$handle$1",
        at=@At(value="INVOKE",target="Lcom/rekindled/embers/api/projectile/EffectDamage;<init>(FLjava/util/function/Function;ID)V"),
        index=0,require=0,remap=false)
    private static float tyr$damage(float amount,@Local ServerPlayer player){
        return CarriedMagic.damage(player,amount);
    }
}
