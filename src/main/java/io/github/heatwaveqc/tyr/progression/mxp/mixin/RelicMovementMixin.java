package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicControls;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"it.hurts.sskirillss.relics.network.packets.item.kinetic_belt.C2SSetActive",
                "it.hurts.sskirillss.relics.network.packets.item.roller_skate.C2SCreateSpark"},remap=false)
public abstract class RelicMovementMixin {
    @Inject(method="lambda$handle$0(Ltop/theillusivec4/curios/api/type/capability/ICuriosItemHandler;)Ljava/util/Optional;",
            at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void tyr$movement(@Coerce Object inventory,CallbackInfoReturnable<Optional<?>> result) {
        var inner = RelicControls.resolve(this,inventory,false);
        if (inner!=null) result.setReturnValue(inner);
    }
}
