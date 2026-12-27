package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.CombatSpirits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

@Pseudo
@Mixin(targets="com.sammy.malum.common.entity.spirit.SpiritItemEntity",remap=false)
public abstract class MalumSpiritCollectionMixin {
    @WrapOperation(method="collect",at=@At(value="INVOKE",
        target="Ljava/util/Optional;ifPresent(Ljava/util/function/Consumer;)V"),require=0,allow=1,remap=false)
    private void tyr$delivery(Optional<?> collector,Consumer<?> pickup,Operation<Void> original,@Local ItemStack stack){
        CombatSpirits.collect((Entity)(Object)this,stack,()->original.call(collector,pickup));
    }
}
