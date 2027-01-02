package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.data.MechanicalSpec;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import net.minecraft.server.level.ServerPlayer;

/** Aggregate due vital effects before native writes; preserve the five-tick settlement phase. */
final class PeriodicVitals {
    private PeriodicVitals(){}
    private static double due(ServerPlayer p,PathRegistry.Snapshot snapshot,String type,boolean intrinsicOnly){
        double total=0;
        for(var a:ActiveEffects.type(p,snapshot,type)){
            if(intrinsicOnly&&!a.id().equals("tyr_progression/monk/tyr_progression/unlimited/perfect_metabolism/0"))continue;
            int interval=MechanicalSpec.integer(a.effect().params(),"interval_ticks",20,20,200);
            if(p.tickCount%(((interval+4)/5)*5)==0)total+=Math.min(20,a.effect().amountPerRank()*a.rank());
        }
        return Math.min(20,total);
    }
    static void tick(ServerPlayer p){
        var snapshot=PathRegistry.snapshot();
        double damage=due(p,snapshot,"periodic_self_damage",false);
        double saturation=due(p,snapshot,"saturation_regeneration",false);
        if(saturation>0&&!FeignDeath.active(p)){
            var food=p.getFoodData();
            if(ElixirRuntime.denySaturation(food))
                ElixirRuntime.restoreIntrinsic(food,(float)due(p,snapshot,"saturation_regeneration",true));
            else food.setSaturation((float)Math.min(food.getFoodLevel(),food.getSaturationLevel()+saturation));
        }
        if(damage>0&&p.isAlive())p.hurt(p.damageSources().generic(),(float)damage);
    }
}
