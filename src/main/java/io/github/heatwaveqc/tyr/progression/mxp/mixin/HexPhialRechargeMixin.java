package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.HexPhial;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Supply the reserve only if Hexcasting found no valid physical target. Keep its own checks and fee. */
@Pseudo
@Mixin(targets="at.petrak.hexcasting.common.casting.actions.spells.OpRecharge",remap=false)
public abstract class HexPhialRechargeMixin {
    @Coerce
    @WrapOperation(method="execute",at=@At(value="INVOKE",target="Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;getHeldItemToOperateOn(Ljava/util/function/Predicate;)Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment$HeldItemInfo;"),require=0,allow=1,remap=false)
    private Object tyr$recharge(@Coerce Object env, Predicate<ItemStack> accepts, Operation<Object> original) {
        Object real = original.call(env, accepts);
        return real != null ? real : HexPhial.rechargeTarget(env, accepts);
    }
}
