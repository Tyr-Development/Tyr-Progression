package io.github.heatwaveqc.tyr.progression.foundation;

public final class PhysicalMasteryMath {
    private PhysicalMasteryMath(){}
    public static float protection(float nativePoints,double earned){
        if(!Float.isFinite(nativePoints)||!Double.isFinite(earned)||earned<=0)return nativePoints;
        // Preserve native values above the cap for other readers; the native
        // CombatRules damage layer clamps the combined total.
        return (float)Math.min(Float.MAX_VALUE,nativePoints+earned);
    }
    /** Bounded raw virtual EPF; vanilla/unknown providers retain existing cap. */
    public static double earnedProtection(double earned,boolean pinnedApothic){
        return Double.isFinite(earned)?Math.max(0,Math.min(pinnedApothic?48:20,earned)):0;
    }
    /** Primal Magick 6.0.7 aegis.json counts each matching tag and falls back only when none match. */
    public static int aegis(int rank, boolean fire, boolean fall, boolean explosion, boolean projectile, boolean magic) {
        int points=(fire?2:0)+(fall?3:0)+(explosion?2:0)+(projectile?2:0)+(magic?2:0);
        return Math.max(1,points)*Math.max(0,Math.min(4,rank));
    }
    public static double damageAfterProtection(double damage,double points){
        return damage*(1-Math.max(0,Math.min(20,points))/25);
    }
    public static int soulLevel(double amount){
        return Double.isFinite(amount)?(int)Math.max(0,Math.min(3,Math.floor(amount))):0;
    }
    public static double soulSpeed(int level){
        return level<=0?0:0.0405+0.0105*(Math.min(3,level)-1);
    }
    public static boolean retainSpeed(boolean eligible,boolean soulTerrain,boolean airborne,boolean previous){
        return eligible&&(soulTerrain||airborne&&previous);
    }
}
