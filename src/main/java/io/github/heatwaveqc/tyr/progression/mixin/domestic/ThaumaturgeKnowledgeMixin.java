package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The cancellable KnowledgeGained event precedes the write. Only the successful
 * whole-level branch sends a knowledge-gain notification, after addKnowledgePoints. */
@Pseudo
@Mixin(targets="com.leclowndu93150.thaumaturge.content.research.ResearchManager",remap=false)
abstract class ThaumaturgeKnowledgeMixin {
    @Inject(method="gainKnowledge(Lnet/minecraft/server/level/ServerPlayer;Lcom/leclowndu93150/thaumaturge/api/capability/KnowledgeType;Lnet/minecraft/core/Holder;I)Z",
        at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/network/PacketDistributor;sendToPlayer(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",shift=At.Shift.AFTER),
        require=0,remap=false)
    private static void tyr$committed(ServerPlayer player,@Coerce Object knowledge,Holder<?> category,int points,
            CallbackInfoReturnable<Boolean> result,@Local(index=8) int levels){
        if(points>0&&knowledge instanceof Enum<?> type)
            Fieldwork.knowledge(player,"thaumaturge",type.name(),levels);
    }
}
