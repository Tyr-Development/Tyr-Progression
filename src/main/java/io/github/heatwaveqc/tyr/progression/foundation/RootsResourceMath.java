package io.github.heatwaveqc.tyr.progression.foundation;

/** Only claim the pinned native 40-Terra maximum or our own last write.
 * No multiplying a boosted cap, minting mana on purchase, or overriding foreign caps. */
public final class RootsResourceMath {
    private RootsResourceMath(){}
    public static final float NATIVE_MAX=40;
    public static final double CAPACITY_LIMIT=MagicSkillMath.LARGE_PERSONAL_CAPACITY_LIMIT;
    public static final double RECOVERY_LIMIT=MagicSkillMath.LARGE_PERSONAL_RECOVERY_LIMIT;
    /** Both staffs divide this float by (efficiency + 1) at affordability and debit.
     * Fractional Terra is native. Never round to integer currency or mutate the component. */
    public static float quote(float nominal,double discount){
        if(!Float.isFinite(nominal)||nominal<=0)return nominal;
        return (float)(nominal*(1-MagicSkillMath.cap(discount,.95)));
    }
    /** One potency unit adds a base spell's worth on e.g. Chorus (8 + 8P).
     * Let each component do its own integer conversion. Lilac calls nextInt(5 - (int)P). */
    public static double potency(double nativeValue,double bonus,boolean lilac){
        double value=nativeValue+bonus;
        return lilac?Math.min(4,value):value;
    }
    /** Shared server/client bounds; a finite full-size pool is not a bad packet. */
    public static boolean validSnapshot(float current,float maximum){
        return Float.isFinite(current)&&Float.isFinite(maximum)&&current>=0&&current<=maximum&&
            maximum>=NATIVE_MAX&&maximum<=NATIVE_MAX*(1+CAPACITY_LIMIT);
    }
    public record Plan(float maximum,float current,boolean owned){}
    public static Plan regen(float max,float current,float nativeTarget,float lastOwned,
                             double capacityRate,double recoveryRate){
        if(!Float.isFinite(max)||!Float.isFinite(current)||!Float.isFinite(nativeTarget)||
           max<=0||current<0||current>max||nativeTarget<current||
           (max!=NATIVE_MAX&&max!=lastOwned))return null;
        float effective=(float)MagicSkillMath.increase(NATIVE_MAX,capacityRate,CAPACITY_LIMIT);
        double gain=MagicSkillMath.increase((double)nativeTarget-current,recoveryRate,RECOVERY_LIMIT);
        float next=(float)Math.min(effective,current+gain);
        return new Plan(effective,next,effective!=NATIVE_MAX);
    }
}
