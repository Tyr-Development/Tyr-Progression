package io.github.heatwaveqc.tyr.progression.core;

import java.util.HashMap;
import java.util.Map;

/** One pass over immutable purchases. A rank counts once regardless of price or funding system. */
public final class ContributionIndex {
    private final Map<String,Map<String,Integer>> ranks=new HashMap<>();
    private final Map<String,Long> counts=new HashMap<>(), committed=new HashMap<>(), ordinary=new HashMap<>();
    private final Map<String,Map<String,Long>> spent=new HashMap<>();

    public ContributionIndex(Iterable<ExperienceEconomy.PaidRank> purchases){
        for(var purchase:purchases){
            String path=purchase.path(), system=purchase.system();
            long cost=purchase.pointCost();
            ranks.computeIfAbsent(path,k->new HashMap<>()).merge(purchase.skill(),1,Integer::sum);
            counts.merge(path,1L,Long::sum);
            spent.computeIfAbsent(path,k->new HashMap<>()).merge(system,cost,Long::sum);
            committed.merge(system,cost,Long::sum);
            if(!purchase.administrative())ordinary.merge(system,cost,Long::sum);
        }
    }
    int rank(String path,String skill){return ranks.getOrDefault(path,Map.of()).getOrDefault(skill,0);}
    long count(String path){return counts.getOrDefault(path,0L);}
    long spent(String path,String system){return spent.getOrDefault(path,Map.of()).getOrDefault(system,0L);}
    public long available(String system,long earned){
        return ExperienceEconomy.available(earned,ordinary.getOrDefault(system,0L),committed.getOrDefault(system,0L));
    }
}
