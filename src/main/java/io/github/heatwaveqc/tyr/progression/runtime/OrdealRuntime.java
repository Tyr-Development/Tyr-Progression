package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.foundation.BlindnessOrdealPolicy;
import io.github.heatwaveqc.tyr.progression.mixin.MobEffectDurationAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import java.util.Map;
import java.util.WeakHashMap;

/** Owns native ordeal lifecycle, including cleanup when the configured skill is lost. */
public final class OrdealRuntime {
    private OrdealRuntime(){}
    private static boolean active(ServerPlayer p){return ModeRuntime.value(p,"ordeal").equals("active");}
    private static void mode(ServerPlayer p,String value){ProgressionApi.setMode(p,BlindnessOrdealState.MODE,value);}
    // Native upgrades can extend the same instance in place. Leave that extension to its source.
    private record Trial(MobEffectInstance effect,int expires){
        boolean unchanged(ServerPlayer p,MobEffectInstance layer){
            return layer.getAmplifier()==0 && !layer.isInfiniteDuration()
                && layer.getDuration()==expires-p.tickCount;
        }
    }
    private static final Map<ServerPlayer,Trial> trials=new WeakHashMap<>();
    public static void removeBlindness(ServerPlayer p){
        Trial trial=trials.remove(p);
        if(trial==null || trial.effect()!=p.getEffect(MobEffects.BLINDNESS))return;
        var layer=trial.effect();
        // A shorter, stronger potion moves the trial into a hidden copy. Let the potion run.
        while(layer!=null && layer.getAmplifier()>0)
            layer=((MobEffectDurationAccess)(Object)layer).tmm$getHiddenEffect();
        if(layer==null || !trial.unchanged(p,layer))return;
        if(layer==trial.effect())p.removeEffect(MobEffects.BLINDNESS);
        else ((MobEffectDurationAccess)(Object)layer).tmm$setDuration(0);
    }
    static void tick(ServerPlayer p){
        if(!active(p))return;
        boolean[] found={false};
        EffectHandlers.dispatch(p,EffectHandlers.ORDEAL,(h,e,r)->{found[0]=true;h.tick(p,e,r);});
        if(!found[0]){mode(p,"off");removeBlindness(p);}
    }
    private static boolean hostileTo(AbstractGolem golem,ServerPlayer p){
        var target=golem.getTarget();
        if(target!=null)return target==p;
        // A golem can lose sight of the player while still angry at them.
        return golem instanceof NeutralMob neutral&&neutral.isAngry()
            &&p.getUUID().equals(neutral.getPersistentAngerTarget());
    }
    static void kill(ServerPlayer p,LivingDeathEvent event){
        if(!active(p)||!p.hasEffect(MobEffects.BLINDNESS)
            ||!Selectors.directFist(p,event.getSource()))return;
        var victim=event.getEntity();
        boolean enemy=victim instanceof Enemy && MonkTraining.hostile(p,victim);
        if(!enemy && !(victim instanceof AbstractGolem golem && hostileTo(golem,p)))return;
        if(!MonkTraining.opponent(p,victim))return;
        EffectHandlers.dispatch(p,EffectHandlers.ORDEAL,(h,e,r)->h.kill(p,event,e,r));
    }
    private static boolean complete(ServerPlayer p,BlindnessOrdealPolicy policy){
        return policy.hasCompletion()&&ProgressionApi.track(p,policy.path()).completed(policy.milestone());
    }
    public static void activeTick(ServerPlayer p,BlindnessOrdealPolicy policy){
        if(complete(p,policy)){mode(p,"done");removeBlindness(p);return;}
        if(!policy.due(p.tickCount))return;
        var current=p.getEffect(MobEffects.BLINDNESS);
        if(current!=null){
            Trial trial=trials.get(p);
            if(trial==null || trial.effect()!=current || current.getDuration()>60 || !trial.unchanged(p,current))return;
        }
        // Vanilla fog fades in the last 20 client ticks. Allow for slower servers between renewals.
        if(p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,100,0,true,false))){
            var applied=p.getEffect(MobEffects.BLINDNESS);
            if(applied!=null)trials.put(p,new Trial(applied,p.tickCount+applied.getDuration()));
        }
    }
    public static void activeKill(ServerPlayer p,LivingDeathEvent event,BlindnessOrdealPolicy policy){
        if(!policy.hasKillEvent())return;
        ProgressionApi.recordExternal(p,policy.killEvent());
        if(complete(p,policy)){mode(p,"done");removeBlindness(p);}
    }
    static void forget(ServerPlayer p){if(active(p)){mode(p,"off");removeBlindness(p);}}
}
