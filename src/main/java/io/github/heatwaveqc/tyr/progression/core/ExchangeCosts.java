package io.github.heatwaveqc.tyr.progression.core;

import java.math.BigInteger;
import java.util.List;
import java.util.function.Predicate;

/** One purchase per native upgrade family. A different ring family still costs another slot. */
public final class ExchangeCosts {
    private ExchangeCosts(){}
    private static final List<String> LIFE=List.of("body_stone","soul_stone","life_stone");
    private static final List<String> VOID=List.of("black_hole_band","gem_of_eternal_density","void_ring");
    private static final List<String> ARCANA=List.of("zero_ring","ignition_ring","harvest_goddess_band","swiftwolf_rending_gale","arcana_ring");
    public static boolean prepaid(String item,String slot,Predicate<String> paid){
        var family=switch(slot){
            case "necklace" -> LIFE;
            case "ring" -> VOID.contains(item)?VOID:ARCANA;
            default -> List.<String>of();
        };
        return family.contains(item)&&family.stream().anyMatch(other->!other.equals(item)&&paid.test(other));
    }
    public static BigInteger remaining(BigInteger balance,boolean feed,boolean heal,boolean combined){
        if(!feed&&!heal||balance.compareTo(BigInteger.valueOf(combined||feed&&heal?128:64))<0)return balance;
        return balance.subtract(BigInteger.valueOf(feed&&heal?128:64));
    }
}
