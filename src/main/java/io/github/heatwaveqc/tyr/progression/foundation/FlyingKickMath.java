package io.github.heatwaveqc.tyr.progression.foundation;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pure geometry and bounded rank scaling shared by the aerial strike handler and tests. */
public final class FlyingKickMath {
    private FlyingKickMath(){}
    public static double radius(double base,double perRank,int rank){
        if(rank<1||!Double.isFinite(base)||!Double.isFinite(perRank)||base<0||perRank<0)return 0;
        return Math.min(16,base+perRank*rank);
    }
    public static boolean onRoute(AABB target,AABB body,Vec3 delta){
        var swept=target.inflate(body.getXsize()/2,body.getYsize()/2,body.getZsize()/2);
        var start=body.getCenter();
        return swept.contains(start)||swept.contains(start.add(delta))||swept.clip(start,start.add(delta)).isPresent();
    }
    public static boolean inRadius(double distanceSquared,double radius){
        return Double.isFinite(distanceSquared)&&distanceSquared>=0&&radius>0&&distanceSquared<=radius*radius;
    }
}
