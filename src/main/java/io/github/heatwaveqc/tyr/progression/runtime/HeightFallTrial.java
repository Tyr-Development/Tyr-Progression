package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.data.HeightFallTrialSpec;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import java.util.*;

/** Scoped native landing guard. No invulnerability flag, timer or teleport. */
public final class HeightFallTrial {
    private HeightFallTrial(){}
    private record Qualified(String path,HeightFallTrialSpec spec){}
    /** The same transient start position used by vanilla's fall-from-height trigger. */
    public interface FallStart { Vec3 tyr$fallStart(); }
    private static final ThreadLocal<ServerPlayer> LANDING=new ThreadLocal<>();
    private static boolean actor(ServerPlayer p){
        return p.isAlive()&&!(p instanceof FakePlayer)&&!p.isCreative()&&!p.isSpectator()
            &&!p.isPassenger()&&!p.isFallFlying()&&!p.getAbilities().flying&&!NewbieMode.isNewbie(p)
            &&p.getServer()!=null&&p.getServer().isSameThread()
            &&p.getServer().getPlayerList().getPlayer(p.getUUID())==p;
    }
    private static boolean supported(ServerPlayer p){
        var level=p.serverLevel();
        var pos=p.getOnPosLegacy();
        if(!level.hasChunkAt(pos)||Math.abs(p.getY()-pos.getY())>2)return false;
        var state=level.getBlockState(pos);
        return !state.isAir()&&!state.getCollisionShape(level,pos).isEmpty()
            &&!level.noCollision(p,p.getBoundingBox().move(0,-0.125,0));
    }
    private static List<Qualified> qualify(ServerPlayer p,Vec3 start,double dy){
        var trials=PathRegistry.heightFallTrials();
        if(trials.isEmpty()||start==null)return List.of();
        var dimension=p.serverLevel().dimension().location().toString();
        var results=new ArrayList<Qualified>();
        for(var entry:new TreeMap<>(trials).entrySet()){
            String id=entry.getKey();
            for(var spec:entry.getValue()){
                if(!spec.qualifies(dimension,start.y,p.getY(),p.fallDistance,dy))continue;
                if(!actor(p))return List.of();
                var path=PathRegistry.get(id);
                if(path==null||PathRegistry.channel(id)==null||!PathRegistry.eligible(p,id))continue;
                var track=ProgressionApi.track(p,id);
                if(!track.joined()||track.completed(spec.milestone()))continue;
                var milestone=path.milestones().stream().filter(m->m.id().equals(spec.milestone())).findFirst().orElse(null);
                if(milestone==null||!ProgressionMath.canCollectMilestone(milestone,track)
                    ||!PathRegistry.milestoneEligible(p,id,spec.milestone()))continue;
                if(!spec.advancement().isEmpty()){
                    var advancement=p.getServer().getAdvancements().get(ResourceLocation.parse(spec.advancement()));
                    if(advancement==null||!advancement.value().criteria().containsKey(spec.advancementCriterion())){
                        ProgressionMod.LOGGER.warn("Height fall trial {} missing configured advancement criterion",spec.milestone());
                        continue;
                    }
                }
                results.add(new Qualified(id,spec));
            }
        }
        return results;
    }
    /** Only solid landings can protect against damage. A surface reset already has
     * the exact distance and position that vanilla will pass to the advancement. */
    public static void aroundLanding(ServerPlayer p,Vec3 start,double dy,boolean solid,Runnable original){
        if(LANDING.get()!=null){original.run();return;}
        var trials=qualify(p,start,dy);
        if(trials.isEmpty()||(solid&&!supported(p))){original.run();return;}
        var level=p.serverLevel();
        var at=p.position();
        if(solid){
            LANDING.set(p);
            try{original.run();}finally{LANDING.remove();}
        }else original.run();
        // The native landing completed without changing dimension or relocating.
        if(((FallStart)p).tyr$fallStart()!=null||!actor(p)||p.serverLevel()!=level
            ||p.position().distanceToSqr(at)>0.25)return;
        for(var trial:trials){
            var spec=trial.spec();
            ProgressionApi.recordFiltered(p,new Signal("height_fall_trial",spec.milestone(),Set.of()),
                path->path.id().equals(trial.path()));
            if(!ProgressionApi.track(p,trial.path()).completed(spec.milestone()))continue;
            // Vanilla can already have awarded this criterion; award is idempotent.
            // Never use the historical advancement receipt as proof of this trial.
            if(!spec.advancement().isEmpty()){
                var advancement=p.getServer().getAdvancements().get(ResourceLocation.parse(spec.advancement()));
                if(advancement!=null&&advancement.value().criteria().containsKey(spec.advancementCriterion()))
                    p.getAdvancements().award(advancement,spec.advancementCriterion());
            }
        }
    }
    public static void protectLanding(LivingIncomingDamageEvent event){
        var scope=LANDING.get();
        if(scope!=null&&event.getEntity()==scope&&event.getSource().is(DamageTypes.FALL)
            &&event.getSource().getEntity()==null&&event.getSource().getDirectEntity()==null)
            event.setCanceled(true);
    }
}
