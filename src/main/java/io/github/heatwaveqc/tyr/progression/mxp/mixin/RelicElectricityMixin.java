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
@Mixin(targets="it.hurts.sskirillss.relics.network.packets.item.jellyfish_necklace.C2SChainedElectricityPacket",remap=false)
public abstract class RelicElectricityMixin {
    @Inject(method="lambda$handle$2(Lit/hurts/sskirillss/relics/network/packets/item/jellyfish_necklace/C2SChainedElectricityPacket;Ltop/theillusivec4/curios/api/type/capability/ICuriosItemHandler;)Ljava/util/Optional;",
            at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void tyr$arc(@Coerce Object packet,@Coerce Object inventory,CallbackInfoReturnable<Optional<?>> result) {
        var inner = RelicControls.resolve(packet,inventory,true);
        if (inner!=null) result.setReturnValue(inner);
    }
}
