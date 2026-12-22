package io.github.heatwaveqc.tyr.progression.foundation;

/** Movement states that must retain normal water entry. */
public final class WaterWalkingPolicy {
    private WaterWalkingPolicy(){}
    public static boolean allowed(boolean crouching,boolean passenger,boolean submerged,boolean flying){
        return !crouching&&!passenger&&!submerged&&!flying;
    }
}
