package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.foundation.BlindnessOrdealPolicy;
import io.github.heatwaveqc.tyr.progression.runtime.taming.TamingRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Owns native ordeal lifecycle, including cleanup when the configured skill is lost. */
public final class OrdealRuntime {
    private OrdealRuntime(){}
    private static boolean active(ServerPlayer p){return ModeRuntime.value(p,"ordeal").equals("active");}
    private static void mode(ServerPlayer p,String value){ProgressionApi.setMode(p,BlindnessOrdealState.MODE,value);}
    public static void removeBlindness(ServerPlayer p){p.removeEffect(MobEffects.BLINDNESS);}
    static void tick(ServerPlayer p){
        if(!active(p))return;
        boolean[] found={false};
        EffectHandlers.dispatch(p,EffectHandlers.ORDEAL,(h,e,r)->{found[0]=true;h.tick(p,e,r);});
        if(!found[0])mode(p,"off"); // External blindness expires naturally as before.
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
            ||event.getSource().getDirectEntity()!=p||!event.getSource().is(DamageTypes.PLAYER_ATTACK)
            ||!p.getMainHandItem().isEmpty())return;
        var victim=event.getEntity();
        if(!(victim instanceof Enemy)&&!(victim instanceof AbstractGolem golem&&hostileTo(golem,p)))return;
        if(victim.isAlliedTo(p)||p.isAlliedTo(victim)
            ||victim instanceof Mob mob&&TamingRuntime.hasCompanionReceipt(mob))return;
        EffectHandlers.dispatch(p,EffectHandlers.ORDEAL,(h,e,r)->h.kill(p,event,e,r));
    }
    private static boolean complete(ServerPlayer p,BlindnessOrdealPolicy policy){
        return policy.hasCompletion()&&ProgressionApi.track(p,policy.path()).completed(policy.milestone());
    }
    public static void activeTick(ServerPlayer p,BlindnessOrdealPolicy policy){
        if(complete(p,policy)){mode(p,"done");removeBlindness(p);return;}
        if(policy.due(p.tickCount))p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,45,0,true,false));
    }
    public static void activeKill(ServerPlayer p,LivingDeathEvent event,BlindnessOrdealPolicy policy){
        if(!policy.hasKillEvent())return;
        ProgressionApi.recordExternal(p,policy.killEvent());
        if(complete(p,policy)){mode(p,"done");removeBlindness(p);}
    }
    static void forget(ServerPlayer p){if(active(p)){mode(p,"off");removeBlindness(p);}}
}
