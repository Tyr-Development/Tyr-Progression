package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.CarriedMagic;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.sugar.Local;

/** Embers 1.5.9. Only the first cost read is the affordability check.
 * The second goes to the shared removeEmber hook with its nominal amount. */
@Pseudo
@Mixin(targets={"com.rekindled.embers.item.CinderStaffItem","com.rekindled.embers.item.BlazingRayItem"},remap=false)
public abstract class EmberCastMixin {
    @ModifyExpressionValue(method="use",at=@At(value="INVOKE",target="Ljava/lang/Double;doubleValue()D",ordinal=0),require=0,remap=false)
    private double tyr$admit(double amount, Level level, Player player, net.minecraft.world.InteractionHand hand){
        return CarriedMagic.emberPrice(player, amount);
    }

    @ModifyExpressionValue(method="use",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=0),require=0,remap=false)
    private int tyr$cooldown(int ticks, Level level, Player player, net.minecraft.world.InteractionHand hand){
        return CarriedMagic.ticks(player,ticks,false);
    }

    // The cap and the divisor must use the same duration. Leave lifetime untouched.
    @ModifyExpressionValue(method="releaseUsing",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=0),require=0,remap=false)
    private int tyr$cap(int ticks, ItemStack stack, Level level, LivingEntity actor, int left){
        return CarriedMagic.ticks(actor,ticks,true);
    }
    @ModifyExpressionValue(method="releaseUsing",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=1),require=0,remap=false)
    private int tyr$divisor(int ticks, ItemStack stack, Level level, LivingEntity actor, int left){
        return CarriedMagic.ticks(actor,ticks,true);
    }

    @ModifyArg(method="releaseUsing",
        at=@At(value="INVOKE",target="Lcom/rekindled/embers/api/projectile/EffectDamage;<init>(FLjava/util/function/Function;ID)V"),
        index=0,require=0,remap=false)
    private float tyr$damage(float amount, @Local(argsOnly=true) LivingEntity actor){
        return CarriedMagic.damage(actor,amount);
    }
}
