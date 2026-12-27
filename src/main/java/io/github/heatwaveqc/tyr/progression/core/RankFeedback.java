package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.*;

/** Reload-time reverse index. Project only advancing counters, never wallet or login state. */
public final class RankFeedback {
    private RankFeedback() {}
    public record Advance(String path,String skill,int rank,int current,int required) {
        public boolean complete(){return current==required;}
    }

    public static Map<String,List<String>> index(ChannelConfig config){
        var bindings=new HashMap<String,List<String>>();
        config.achievements().forEach((key,deeds)->{
            for(String id:deeds)bindings.computeIfAbsent(key.path()+"#"+id,k->new ArrayList<>()).add(key.skill());
        });
        bindings.replaceAll((key,skills)->skills.stream().sorted().toList());
        return Map.copyOf(bindings);
    }

    /** before/after include effective ranks, including legacy purchases and rank floors. */
    public static List<Advance> changed(Definition.Path path,Track before,Track after,Map<String,List<String>> index){
        if(!before.joined()||!after.joined()||index.isEmpty())return List.of();
        var result=new LinkedHashMap<String,Advance>();
        var prior=new HashSet<>(before.milestones());
        var now=new HashSet<>(after.milestones());
        for(var deed:path.milestones()){
            if(prior.contains(deed.id()))continue;
            var skills=index.get(path.id()+"#"+deed.id());
            if(skills==null)continue;
            boolean done=now.contains(deed.id());
            // Only the combat spirit checklist has homogeneous, additive units.
            boolean spirits=deed.criteria().size()>1&&deed.criteria().stream().allMatch(c->
                c.event().equals("external")&&c.selector().startsWith(SoulHarvestPolicy.COMBAT));
            if(!done&&!spirits&&deed.criteria().size()!=1)continue;
            if(SkillChallenges.isOffering(deed.criteria().getFirst().event()))continue;
            int required=0,previous=0,value=0;
            for(int i=0;i<(spirits?deed.criteria().size():1);i++){
                int goal=deed.criteria().get(i).count();
                var key=ProgressionMath.counterKey(deed.id(),i);
                required+=goal;
                previous+=Math.min(goal,before.criterionCount(key));
                value+=Math.min(goal,after.criterionCount(key));
            }
            if(value<=previous||!done&&(required==1||value>=required))continue;
            for(String skill:skills){
                int rank=before.skillRank(skill);
                if(done){
                    if(after.skillRank(skill)>rank)
                        result.put(skill,new Advance(path.id(),skill,after.skillRank(skill),required,required));
                }else if(after.skillRank(skill)==rank){
                    result.putIfAbsent(skill,new Advance(path.id(),skill,rank+1,value,required));
                }
            }
        }
        return List.copyOf(result.values());
    }
}
