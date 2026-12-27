package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.AurealFocus;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.stal111.forbidden_arcanus.common.item.MagicWandItem",remap=false)
public abstract class AurealWandMixin {
    @WrapOperation(method="use",at=@At(value="INVOKE",target="Lcom/stal111/forbidden_arcanus/common/essence/EssenceHelper;hasEnoughAureal(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z"),require=0,remap=false)
    private boolean tyr$start(Level world, LivingEntity actor, ItemStack wand, Operation<Boolean> check){
        return check.call(world,actor,AurealFocus.quote(actor,wand));
    }
    @WrapMethod(method="releaseUsing",require=0,remap=false)
    private void tyr$release(ItemStack wand, Level world, LivingEntity actor, int left, Operation<Void> release){
        int duration=wand.getUseDuration(actor);
        if (duration-left>=AurealFocus.ticks(actor)) left=Math.min(left,duration-30);
        release.call(AurealFocus.quote(actor,wand),world,actor,left);
    }
    @ModifyReturnValue(method="getUseProgress",at=@At("RETURN"),require=0,remap=false)
    private static float tyr$preview(float value,ItemStack stack,LivingEntity actor){
        return Math.min(1f,value*30f/AurealFocus.ticks(actor));
    }
}
