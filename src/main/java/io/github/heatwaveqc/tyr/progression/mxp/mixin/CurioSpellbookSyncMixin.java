package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.client.SpellbookSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Iron's equipment notification can run before the last capacity/active-state update. */
@Pseudo
@Mixin(targets="top.theillusivec4.curios.common.network.client.CuriosClientPackets",remap=false)
public abstract class CurioSpellbookSyncMixin {
    @Inject(method={
        "handle(Ltop/theillusivec4/curios/common/network/server/sync/SPacketSyncStack;)V",
        "handle(Ltop/theillusivec4/curios/common/network/server/sync/SPacketSyncActiveState;)V"
    },at=@At("RETURN"),require=0,remap=false)
    private static void tyr$bookSlot(@Coerce Object packet,CallbackInfo ci){
        SpellbookSync.changed(packet,true);
    }

    @Inject(method={
        "handle(Ltop/theillusivec4/curios/common/network/server/sync/SPacketSyncModifiers;)V",
        "handle(Ltop/theillusivec4/curios/common/network/server/sync/SPacketSyncCurios;)V"
    },at=@At("RETURN"),require=0,remap=false)
    private static void tyr$capacity(@Coerce Object packet,CallbackInfo ci){
        SpellbookSync.changed(packet,false);
    }
}
