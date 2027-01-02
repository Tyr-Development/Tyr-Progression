package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.*;

/** Reload-time reverse index. Project only advancing counters, never wallet or login state. */
public final class RankFeedback {
    private RankFeedback() {}
    public record Advance(String path,String skill,int rank,int current,int required,boolean percentage) {
        public Advance(String path,String skill,int rank,int current,int required){
            this(path,skill,rank,current,required,false);
        }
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
            if(SkillChallenges.isOffering(deed.criteria().getFirst().event()))continue;
            if(!done&&!prior.containsAll(deed.after()))continue;
            // Equal weights for AND conditions. Cap each separately, even when a
            // precious ore increments both the overall and the precious counter.
            boolean spirits=deed.criteria().size()>1&&deed.criteria().stream().allMatch(c->
                c.event().equals("external")&&c.selector().startsWith(SoulHarvestPolicy.COMBAT)
                    &&c.count()==deed.criteria().getFirst().count());
            if(!done && !advanced(deed,before,after))continue;
            for(String skill:skills){
                boolean percentage=deed.criteria().size()>1&&!spirits;
                long total=0,count=0;
                double previous=0,progress=0;
                for(int i=0;i<deed.criteria().size();i++){
                    var criterion=deed.criteria().get(i);
                    int floor=SkillChallenges.baseline(deed,criterion,id->{
                        var parents=index.get(path.id()+"#"+id);
                        if(parents==null||!parents.contains(skill))return null;
                        for(var parent:path.milestones())if(parent.id().equals(id))return parent;
                        return null;
                    });
                    int goal=criterion.count()-floor;
                    String key=ProgressionMath.counterKey(deed.id(),i);
                    int oldThirds=before.criterionCount(key+"/thirds");
                    int thirds=after.criterionCount(key+"/thirds");
                    percentage|=thirds>0;
                    previous+=Math.clamp((before.criterionCount(key)+oldThirds/3.0-floor)/goal,0.0,1.0);
                    progress+=Math.clamp((after.criterionCount(key)+thirds/3.0-floor)/goal,0.0,1.0);
                    total+=goal;
                    count+=Math.clamp(after.criterionCount(key)-floor,0,goal);
                }
                if(!done&&(progress<=previous||progress>=deed.criteria().size()))continue;
                percentage|=total>Integer.MAX_VALUE;
                int required=percentage?10_000:(int)total;
                int value=percentage?Math.clamp(Math.round(required*progress/deed.criteria().size()),1,required-1):(int)count;
                int rank=before.skillRank(skill);
                if(done){
                    if(after.skillRank(skill)>rank)
                        result.put(skill,new Advance(path.id(),skill,after.skillRank(skill),required,required));
                }else if(after.skillRank(skill)==rank){
                    result.putIfAbsent(skill,new Advance(path.id(),skill,rank+1,value,required,percentage));
                }
            }
        }
        return List.copyOf(result.values());
    }

    private static boolean advanced(Definition.Milestone deed,Track before,Track after){
        for(int i=0;i<deed.criteria().size();i++){
            String key=ProgressionMath.counterKey(deed.id(),i);
            if(after.criterionCount(key)>before.criterionCount(key)
                    ||after.criterionCount(key+"/thirds")>before.criterionCount(key+"/thirds"))return true;
        }
        return false;
    }
}
