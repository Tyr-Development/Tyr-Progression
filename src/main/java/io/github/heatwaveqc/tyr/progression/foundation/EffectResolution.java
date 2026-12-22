package io.github.heatwaveqc.tyr.progression.foundation;

import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Shared eligibility algorithm, with authoritative player queries provided by the native host.
 * The index contains structure only. Every invocation resolves fresh track, gates and conditions.
 */
public final class EffectResolution {
    private EffectResolution(){}
    // Equipment restrictions and the ongoing ordeal remain in force during suspension.
    private static final Set<String> OBLIGATIONS=Set.of(
        "reserved_fist","armor_lock","equipment_exclusion","blindness_ordeal");
    public interface Live {
        Track track(String path);
        boolean pathEligible(String path);
        default boolean powersSuspended(String path){return false;}
        default int effectiveRank(String path,String skill,int owned){return owned;}
        default boolean equipmentAllows(Definition.Skill skill,Definition.Effect effect){return true;}
        boolean hasActivation(String path,String skill);
        boolean activationActive(String path,String skill);
        boolean effectEligible(String path,String skill,int index);
        boolean sprinting();
        boolean sneaking();
        boolean emptyHand();
        boolean unarmored();
    }
    @FunctionalInterface public interface Occurrence<A>{
        A create(String id,Definition.Effect effect,int rank);
    }
    public static <A> List<A> resolve(List<EffectIndex.PathEffects> groups,Live live,Occurrence<A> create){
        var result=new ArrayList<A>();
        for(var group:groups){
            var path=group.path();
            var track=live.track(path.id());
            if(!track.joined()||!live.pathEligible(path.id()))continue;
            boolean suspended=live.powersSuspended(path.id());
            // Several effects can share one switch. Resolve it once per Path in this query.
            String lastSwitch=null;
            boolean switchActive=false;
            for(var candidate:group.effects()){
                if(suspended&&!OBLIGATIONS.contains(candidate.effect().type()))continue;
                var skill=candidate.skill();
                int rank=live.effectiveRank(path.id(),skill.id(),ProgressionMath.effectRank(path,track,skill,candidate.effect()));
                if(rank<1)continue;
                var effect=candidate.effect().atRank(rank);
                if(!live.equipmentAllows(skill,effect))continue;
                if(live.hasActivation(path.id(),skill.id())&&
                    !"true".equals(effect.params().get("passive"))&&!live.activationActive(path.id(),skill.id()))continue;
                if(!live.effectEligible(path.id(),skill.id(),candidate.index())||!eligible(live,effect,track))continue;
                String pause=effect.params().get("paused_by");
                String control=pause!=null?pause:effect.params().get("requires_active");
                if(control!=null){
                    if(!control.equals(lastSwitch)){
                        lastSwitch=control;
                        switchActive=live.activationActive(path.id(),control);
                    }
                    boolean requiresActive=pause==null;
                    if(switchActive!=requiresActive)continue;
                }
                result.add(create.create(candidate.id(),effect,rank));
            }
        }
        return result;
    }
    private static boolean eligible(Live live,Definition.Effect effect,Track track){
        String milestone=effect.params().get("requires_milestone");
        if(milestone!=null&&!track.completed(milestone))return false;
        if("true".equals(effect.params().get("requires_sprinting"))&&!live.sprinting())return false;
        if("true".equals(effect.params().get("requires_not_sneaking"))&&live.sneaking())return false;
        if(effect.emptyHand()&&!live.emptyHand())return false;
        if(effect.unarmored()&&!live.unarmored())return false;
        return true;
    }
}
