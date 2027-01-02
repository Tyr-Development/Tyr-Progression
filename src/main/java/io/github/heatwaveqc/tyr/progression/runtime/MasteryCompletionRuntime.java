package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import net.minecraft.server.level.ServerPlayer;
import io.github.heatwaveqc.tyr.progression.data.TimedEnrollment;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Achievement receipt generated from declarative, server-owned mastery requirements. */
public final class MasteryCompletionRuntime {
    private MasteryCompletionRuntime(){}
    private record Attempt(TimedEnrollment.Summit rule,Vec3 position,int last,int ticks) {}
    private static final Map<UUID,Map<String,Attempt>> attempts=new HashMap<>();
    private static final Set<UUID> notified=new HashSet<>();
    static void clear(ServerPlayer p){attempts.remove(p.getUUID());notified.remove(p.getUUID());}

    private static String obstruction(ServerPlayer p,TimedEnrollment.Summit rule) {
        var level=p.serverLevel();
        var pos=p.blockPosition();
        var rite=rule.ritual();
        long time=Math.floorMod(level.getDayTime(),24000L);
        if(!level.dimension().location().toString().equals(rite.dimension())||!rite.acceptsSunrise(time))
            return "Watch the sunrise on a summit at Y "+rule.minimumY()+" or higher";
        if(!p.isShiftKeyDown()||!p.onGround()||p.isPassenger()||p.getAbilities().flying
                ||p.getX()!=p.xo||p.getY()!=p.yo||p.getZ()!=p.zo)return "Crouch and stand still";
        if(!p.getMainHandItem().isEmpty()||!p.getOffhandItem().isEmpty()||!ClothingApi.isUnarmored(p))
            return "Remove armor and empty both hands";
        var look=p.getLookAngle();
        if(rite.window(time,look.x)!=2||Math.abs(look.y)>=rite.maxAbsLookY())return "Face east toward the horizon";
        if(level.isRaining()||!level.canSeeSky(pos))return "Wait for a clear sky";
        if(pos.getY()<rule.minimumY())return "Ascend to Y "+rule.minimumY()+" or higher";
        // Only a qualified, stationary observer at sunrise reaches this loaded-column check.
        {
            var source=level.getChunkSource();
            var chunks=new HashMap<Long,net.minecraft.world.level.chunk.LevelChunk>();
            if(!rule.summit(pos.getY(),(dx,dz)->{
                int x=pos.getX()+dx,z=pos.getZ()+dz;
                var chunk=chunks.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(x>>4,z>>4),
                    k->source.getChunkNow(x>>4,z>>4));
                return chunk==null?Integer.MIN_VALUE:chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
            }))return "Find a fully visible summit within "+rule.tolerance()+" blocks of the highest point";
        }
        return null;
    }

    private static boolean contemplation(ServerPlayer p,String path,PathRegistry.MasteryCompletion spec){
        var rule=spec.summit();
        if(notified.add(p.getUUID()))
            p.sendSystemMessage(Component.literal(rule.title()+" — ascend a mountain and watch the sunrise. "
                +"At Y "+rule.minimumY()+" or higher, crouch still at the summit facing east for "
                +rule.ritual().ticks()/20+" seconds, unarmored with empty hands under a clear sky."));
        var prior=attempts.getOrDefault(p.getUUID(),Map.of()).get(path);
        boolean continuing=prior!=null&&prior.rule()==rule&&prior.last()+1==p.tickCount
                &&prior.position().equals(p.position());
        int count=TimedEnrollment.nextTicks(continuing?2:0,continuing?prior.ticks():0,2,true);
        String reason=obstruction(p,rule);
        if(reason!=null){
            if(prior!=null)attempts.get(p.getUUID()).remove(path);
            if(prior!=null || p.tickCount%100==0 && p.isShiftKeyDown())
                p.displayClientMessage(Component.literal(rule.title()+" · "+reason),true);
            return false;
        }
        if(count>=rule.ritual().ticks()){
            if(prior!=null)attempts.get(p.getUUID()).remove(path);
            return true;
        }
        attempts.computeIfAbsent(p.getUUID(),id->new HashMap<>()).put(path,new Attempt(rule,p.position(),p.tickCount,count));
        if(count==1||count%20==0)p.displayClientMessage(Component.literal(rule.title()+" · "+count+"/"+rule.ritual().ticks()),true);
        return false;
    }

    public static void tick(ServerPlayer p){
        boolean periodic=p.tickCount%20==0;
        if(!periodic&&!p.isShiftKeyDown()&&!attempts.containsKey(p.getUUID()))return;
        if(!p.isAlive()||p.isCreative()||p.isSpectator()
            ||NewbieMode.isNewbie(p)||p instanceof net.neoforged.neoforge.common.util.FakePlayer){clear(p);return;}
        if(periodic)for(var entry:PathRegistry.criterionGrants().entrySet()){
            String path=entry.getKey();
            if(!ProgressionApi.track(p,path).joined()||!PathRegistry.eligible(p,path))continue;
            for(var grant:entry.getValue()){
                var holder=p.getServer().getAdvancements().get(grant.advancement());
                if(holder==null)continue;
                var criterion=holder.value().criteria().get(grant.criterion());
                // Only an explicitly authored impossible criterion can be granted.
                // Never fabricate native kills, gear acquisition or other triggers.
                if(criterion==null||criterion.trigger()!=net.minecraft.advancements.CriteriaTriggers.IMPOSSIBLE)continue;
                var progress=p.getAdvancements().getOrStartProgress(holder).getCriterion(grant.criterion());
                if(progress!=null&&!progress.isDone()&&grant.condition().test(p))
                    p.getAdvancements().award(holder,grant.criterion());
            }
        }
        for(var entry:PathRegistry.masteryCompletions().entrySet()){
            String path=entry.getKey();var spec=entry.getValue();
            if(!periodic&&(spec.summit()==null||!p.isShiftKeyDown()&&!attempts.containsKey(p.getUUID())))continue;
            if(!periodic&&!attempts.containsKey(p.getUUID())&&!spec.summit().ritual().acceptsSunrise(
                    Math.floorMod(p.level().getDayTime(),24000L)))continue;
            var track=ProgressionApi.track(p,path);
            if(!track.joined())continue;
            if(track.completed(spec.milestone())){
                if(!periodic)continue;
                var mastery=spec.disciplines();
                if(mastery==null||track.completed(mastery.receipt())||track.skillRank(mastery.receipt())>0
                        ||!PathRegistry.eligible(p,path))continue;
                boolean pinnacle=false;
                if(mastery.groups().size()<4){
                    var tier=p.getServer().getAdvancements().get(
                            net.minecraft.resources.ResourceLocation.parse("apotheosis:progression/pinnacle"));
                    pinnacle=tier!=null&&p.getAdvancements().getOrStartProgress(tier).isDone();
                }
                if(mastery.meets(java.util.List.copyOf(RelicAssimilation.masteryReceipts(p,track.milestones())),pinnacle))
                    ProgressionApi.recordFiltered(p,Signal.external(mastery.receipt()),candidate->candidate.id().equals(path));
                continue;
            }
            if(!PathRegistry.milestoneEligible(p,path,spec.milestone())||!spec.condition().test(p)){
                var active=attempts.get(p.getUUID());
                if(active!=null)active.remove(path);
                continue;
            }
            if(spec.summit()==null||contemplation(p,path,spec))
                ProgressionApi.recordFiltered(p,Signal.external(spec.event()),candidate->candidate.id().equals(path));
        }
        var active=attempts.get(p.getUUID());
        if(active!=null){
            active.values().removeIf(attempt->attempt.last()!=p.tickCount);
            if(active.isEmpty())attempts.remove(p.getUUID());
        }
    }
}
