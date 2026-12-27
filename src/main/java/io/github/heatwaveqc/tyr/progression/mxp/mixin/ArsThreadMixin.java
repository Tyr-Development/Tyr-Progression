package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.ArsThreadEvents;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Extend the two native Ars spell-perk lookups with slotted, server-owned threads. */
@Pseudo
@Mixin(targets="com.hollingsworth.arsnouveau.api.util.PerkUtil", remap=false)
public abstract class ArsThreadMixin {
    @Inject(method="getPerksFromLiving(Lnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;",
        at=@At("RETURN"), require=0, remap=false)
    private static void tyr$threads(LivingEntity wearer, CallbackInfoReturnable<List<Object>> result) {
        if (wearer instanceof ServerPlayer player) ArsThreadEvents.append(player,result.getReturnValue());
    }

    @Inject(method="countForPerk(Lcom/hollingsworth/arsnouveau/api/perk/IPerk;Lnet/minecraft/world/entity/LivingEntity;)I",
        at=@At("RETURN"), require=0, remap=false, cancellable=true)
    private static void tyr$level(@Coerce Object perk, LivingEntity wearer, CallbackInfoReturnable<Integer> result) {
        if (result.getReturnValueI()==0) {
            int level=ArsThreadEvents.count(wearer,perk);
            if(level>0)result.setReturnValue(level);
        }
    }
    @Inject(method="getHolderForPerk(Lcom/hollingsworth/arsnouveau/api/perk/IPerk;Lnet/minecraft/world/entity/LivingEntity;)Loshi/util/tuples/Pair;",
        at=@At("RETURN"), require=0, remap=false, cancellable=true)
    private static void tyr$undying(@Coerce Object perk, LivingEntity wearer, CallbackInfoReturnable<Object> result) {
        if (result.getReturnValue()==null && wearer instanceof ServerPlayer player) {
            Object holder=ArsThreadEvents.undying(player,perk);
            if (holder!=null) result.setReturnValue(holder);
        }
    }
}
