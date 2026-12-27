package io.github.heatwaveqc.tyr.progression.foundation;

/** Fresh sword + one Smite V book per iteration. No prior-work penalty or level-dependent player tax. */
public final class SmitePrice {
    private SmitePrice(){}
    public static long points(int level){
        long n=level;
        if(n<=0)return 0;
        if(n>1000000000L)return Long.MAX_VALUE;
        return n<=16 ? n*(n+6) : n<=31 ? (5*n*n-81*n+720)/2 : (9*n*n-325*n+4440)/2;
    }
    public static int level(long points){
        int low=0,high=1;
        while(high<1000000000 && points(high)<=points)high*=2;
        while(low+1<high){
            int mid=low+(high-low)/2;
            if(points(mid)<=points)low=mid;
            else high=mid;
        }
        return low;
    }
    public record Price(int books,int points){}
    public static Price forGain(double gain,double nerf,int anvilCost){
        // Caliburn simulates the enchanted hit against a skeleton, retaining (1 - nerf)
        // of the enchantment delta. Smite V adds five lots of 2.5 undead damage.
        double increment=12.5*(1-nerf);
        if(!Double.isFinite(gain)||gain<=0||!Double.isFinite(increment)||increment<=0||anvilCost<0)return null;
        double books=Math.ceil(gain/increment);
        long levels=5L*Math.max(1,anvilCost/2);
        if(levels>Integer.MAX_VALUE || books>Integer.MAX_VALUE/points((int)levels))return null;
        return new Price((int)books,(int)(books*points((int)levels)));
    }
}
