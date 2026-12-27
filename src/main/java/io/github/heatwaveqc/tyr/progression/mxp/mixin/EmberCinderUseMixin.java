package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.CarriedMagic;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Cinder rechecks cooldown during use and renders its own charge fraction. */
@Pseudo
@Mixin(targets="com.rekindled.embers.item.CinderStaffItem",remap=false)
public abstract class EmberCinderUseMixin {
    @ModifyExpressionValue(method="onUseTick",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=0),require=0,remap=false)
    private int tyr$cooldown(int ticks,Level level,LivingEntity actor,ItemStack stack,int remaining){
        return CarriedMagic.ticks(actor,ticks,false);
    }
    @ModifyExpressionValue(method="onUseTick",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=1),require=0,remap=false)
    private int tyr$cap(int ticks,Level level,LivingEntity actor,ItemStack stack,int remaining){
        return CarriedMagic.ticks(actor,ticks,true);
    }
    @ModifyExpressionValue(method="onUseTick",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=2),require=0,remap=false)
    private int tyr$divisor(int ticks,Level level,LivingEntity actor,ItemStack stack,int remaining){
        return CarriedMagic.ticks(actor,ticks,true);
    }
}
