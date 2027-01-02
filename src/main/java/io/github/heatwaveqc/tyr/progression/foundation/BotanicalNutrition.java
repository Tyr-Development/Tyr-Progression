package io.github.heatwaveqc.tyr.progression.foundation;

/** Half-second pulses. Keep fractional income, but never bank more than the next point of hunger. */
public final class BotanicalNutrition {
    private BotanicalNutrition(){}
    public static long plus(long a,long b){
        if(a<0||b<0)throw new IllegalArgumentException("Negative mana");
        return b>Long.MAX_VALUE-a?Long.MAX_VALUE:a+b;
    }
    public record Bite(double remaining,int cost,int food,float saturation){}
    public static Bite quote(double saved,double income,double fraction,long available,int food,float saturation){
        if(income<=0||fraction<=0||fraction>=1||!Double.isFinite(income+fraction+saved)
                ||food>=20&&saturation>=20)return new Bite(0,0,0,0);
        double budget=Math.min(1250,Math.max(0,saved)+income*fraction);
        int spend=(int)Math.min(Math.max(0,available),Math.floor(budget+1e-9));
        if(food<20) {
            if(spend<1250)return new Bite(budget,0,0,0);
            return new Bite(0,1250,1,Math.min(4.8F,Math.max(0,food+1-saturation)));
        }
        float deficit=Math.max(0,food-saturation);
        spend=Math.min(spend,(int)Math.ceil(deficit*2500.0/9.6));
        return new Bite(Math.max(0,budget-spend),spend,0,Math.min(deficit,(float)(spend*9.6/2500)));
    }
}
