package io.github.heatwaveqc.tyr.progression.foundation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Native sword growth measured from SwordMahou's unmodified +3, never the sacrificed item's affixes. */
public record ConsolidationCurve(int mana,double growth,int limit,List<Double> tiers) {
    public static final double FIST=20;
    public static final int RANKS=25;
    public ConsolidationCurve {
        tiers=List.copyOf(tiers);
        if(mana<0 || !Double.isFinite(growth) || growth<=0 || limit<=FIST ||
                tiers.stream().anyMatch(t->!Double.isFinite(t)||t<0))
            throw new IllegalArgumentException("Unsupported Mahou progression configuration");
    }
    public record Step(double damage,int paidKills,int bosses) {
        public boolean eligible(int kills,int sacrificed){
            return bosses>=0 && kills>=paidKills && sacrificed>=bosses;
        }
    }
    public Step step(int rank){
        if(rank<1||rank>RANKS)throw new IllegalArgumentException("Invalid consolidation rank");
        double start=limit>2*FIST ? 2*FIST : FIST*Math.pow(limit/FIST,1d/RANKS);
        double target=rank==RANKS ? limit : start*Math.pow(limit/start,(rank-1d)/(RANKS-1));
        int kills=BigDecimal.valueOf(target).subtract(BigDecimal.valueOf(3))
            .divide(BigDecimal.valueOf(growth),0,RoundingMode.CEILING).intValueExact();
        int bosses=0;
        if(!tiers.isEmpty()){
            while(bosses<tiers.size() && tiers.get(bosses)<target)bosses++;
            if(bosses==tiers.size())bosses=-1;
        }
        return new Step(target,kills,bosses);
    }
}
