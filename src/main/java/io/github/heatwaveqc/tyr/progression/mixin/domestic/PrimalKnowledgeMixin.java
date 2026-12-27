package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Primal Magick 6.0.7 reports whole knowledge gained after accepting a positive payment. */
@Pseudo
@Mixin(targets="com.verdantartifice.primalmagick.common.research.ResearchManager",remap=false)
abstract class PrimalKnowledgeMixin {
    @WrapOperation(method="addKnowledge(Lnet/minecraft/world/entity/player/Player;Lcom/verdantartifice/primalmagick/common/research/KnowledgeType;IZ)Z",
        at=@At(value="INVOKE",target="Lcom/verdantartifice/primalmagick/common/stats/StatsManager;incrementValue(Lnet/minecraft/world/entity/player/Player;Lcom/verdantartifice/primalmagick/common/stats/Stat;I)V"),require=0,remap=false)
    private static void tyr$earned(Player player,@Coerce Object stat,int delta,Operation<Void> original,
            Player actor,@Coerce Object knowledge,int points,boolean scheduleSync) {
        original.call(player,stat,delta);
        if (actor==player && player instanceof ServerPlayer p && points>0 && delta>0 && knowledge instanceof Enum<?> type)
            Fieldwork.knowledge(p,"primalmagick",type.name(),delta);
    }
}
