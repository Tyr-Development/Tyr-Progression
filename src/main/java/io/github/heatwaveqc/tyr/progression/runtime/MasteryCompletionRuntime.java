package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import net.minecraft.server.level.ServerPlayer;

/** Achievement receipt generated from declarative, server-owned mastery requirements. */
public final class MasteryCompletionRuntime {
    private MasteryCompletionRuntime(){}
    public static void tick(ServerPlayer p){
        if(p.tickCount%20!=0||!p.isAlive()||p.isCreative()||p.isSpectator()
            ||NewbieMode.isNewbie(p)||p instanceof net.neoforged.neoforge.common.util.FakePlayer)return;
        for(var entry:PathRegistry.criterionGrants().entrySet()){
            String path=entry.getKey();
            if(!ProgressionApi.track(p,path).joined()||!PathRegistry.eligible(p,path))continue;
            for(var grant:entry.getValue()){
                var holder=p.getServer().getAdvancements().get(grant.advancement());
                if(holder==null)continue;
                var criterion=holder.value().criteria().get(grant.criterion());
                // Only an explicitly authored impossible criterion can be granted.
                // Never fabricate native kills, gear acquisition or other triggers.
                if(criterion==null||criterion.trigger()!=net.minecraft.advancements.CriteriaTriggers.IMPOSSIBLE)continue;
                var progress=p.getAdvancements().getOrStartProgress(holder).getCriterion(grant.criterion());
                if(progress!=null&&!progress.isDone()&&grant.condition().test(p))
                    p.getAdvancements().award(holder,grant.criterion());
            }
        }
        for(var entry:PathRegistry.masteryCompletions().entrySet()){
            String path=entry.getKey();var spec=entry.getValue();
            var track=ProgressionApi.track(p,path);
            if(!track.joined())continue;
            if(track.completed(spec.milestone())){
                var mastery=spec.disciplines();
                if(mastery==null||track.completed(mastery.receipt())||track.skillRank(mastery.receipt())>0
                        ||!PathRegistry.eligible(p,path))continue;
                boolean pinnacle=false;
                if(mastery.groups().size()<4){
                    var tier=p.getServer().getAdvancements().get(
                            net.minecraft.resources.ResourceLocation.parse("apotheosis:progression/pinnacle"));
                    pinnacle=tier!=null&&p.getAdvancements().getOrStartProgress(tier).isDone();
                }
                if(mastery.meets(java.util.List.copyOf(RelicAssimilation.masteryReceipts(p,track.milestones())),pinnacle))
                    ProgressionApi.recordFiltered(p,Signal.external(mastery.receipt()),candidate->candidate.id().equals(path));
                continue;
            }
            if(!PathRegistry.milestoneEligible(p,path,spec.milestone()))continue;
            if(spec.condition().test(p))
                ProgressionApi.recordFiltered(p,Signal.external(spec.event()),candidate->candidate.id().equals(path));
        }
    }
}
