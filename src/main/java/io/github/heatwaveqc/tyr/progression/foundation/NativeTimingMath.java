package io.github.heatwaveqc.tyr.progression.foundation;

/** Integer native timing units; no reduction of native free/instant operations into a new charge. */
public final class NativeTimingMath {
    private NativeTimingMath(){}
    public static final double LIMIT=.95;
    public static boolean supportedIron(String version) {
        return "1.21.1-3.16.3".equals(version) || "1.21.1-3.16.4".equals(version);
    }
    /** Iron's LONG cast is wind-up; CONTINUOUS duration is beneficial channel lifetime. */
    public static int ironWindup(int ticks,String castType,double rate){
        return "LONG".equals(castType)?(int)MagicSkillMath.reduce(ticks,rate,LIMIT):ticks;
    }
    /** Explicit class, not every IChargingSpell. Leeching uses a native preparation gate
     * and an independent payment/shot cadence, with no elapsed-dependent spell callbacks. */
    public static boolean goetyChargeSupported(String className){
        return "com.Polarice3.Goety.common.magic.spells.necromancy.LeechingSpell".equals(className);
    }
    public static int goetyChargePreparation(int ticks,String className,double rate){
        return goetyChargeSupported(className)?(int)MagicSkillMath.reduce(ticks,rate,LIMIT):ticks;
    }
    public static int cooldown(int ticks,double rate){
        return (int)MagicSkillMath.reduce(ticks,rate,LIMIT);
    }
    /** Persistent deadline duration; retain native long units and zero/positive floors. */
    public static long cooldown(long ticks,double rate){
        return MagicSkillMath.reduce(ticks,rate,LIMIT);
    }
    /** A native comparison elapsed > threshold admits first cast at threshold+1. */
    public static int strictThreshold(int threshold,double rate){
        if(threshold<0||threshold==Integer.MAX_VALUE)return threshold;
        return (int)MagicSkillMath.reduce((long)threshold+1,rate,LIMIT)-1;
    }
    /** Scriptor 2.0.14 converts raw cost to ticks by dividing by Silver Tongue then multiplying by .2.
     * Preserve an originally positive actual tick, and leave an originally sub-tick cost unchanged. */
    public static long scriptorCost(long raw,long divisor,double rate){
        if(raw<=0||divisor<1||divisor>Integer.MAX_VALUE+2L)return raw;
        long minimum=5L*divisor;
        if(raw<minimum)return raw;
        return Math.min(raw,Math.max(minimum,MagicSkillMath.reduce(raw,rate,LIMIT)));
    }
}
