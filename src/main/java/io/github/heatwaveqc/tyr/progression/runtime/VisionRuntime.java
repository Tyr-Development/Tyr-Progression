package io.github.heatwaveqc.tyr.progression.runtime;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.NightVisionProjection;
import io.github.heatwaveqc.tyr.progression.data.MechanicalSpec;
import io.github.heatwaveqc.tyr.progression.network.VisionNetwork;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Ranked capabilities with persistent player preferences, independent of potion effects. */
public final class VisionRuntime {
    private VisionRuntime(){}
    public static final String NIGHT="enhanced_night_vision",LAVA="lava_vision";
    private record Grant(int nightAmplifier,int lava,int astralStage,int otherworld,int flags){}
    private static final Map<UUID,Grant> LAST=new HashMap<>();
    private static String key(String type){return "tyr_progression:"+type;}
    private static boolean enabled(ServerPlayer p,EffectRuntime.Active active){
        String fallback=MechanicalSpec.bool(active.effect().params(),"default_enabled",true)?"on":"off";
        return ProgressionApi.mode(p,key(active.effect().type()),fallback).equals("on");
    }
    private static boolean usable(ServerPlayer player){
        return player.isAlive()&&!player.isSpectator()&&!player.isCreative();
    }
    private static Grant grant(ServerPlayer player){
        if(!usable(player))return new Grant(-1,0,0,0,0);
        int astralStage=AstralResearchStage.stage(player);
        if(NewbieMode.isNewbie(player))return new Grant(-1,0,astralStage,0,0);
        boolean night=ActiveEffects.type(player,NIGHT).stream().anyMatch(a->enabled(player,a));
        int lava=0;
        for(var a:ActiveEffects.type(player,LAVA)){
            if(enabled(player,a))
                lava=Math.max(lava,Math.max(1,(int)Math.ceil(MechanicalSpec.scaled(a.effect().amountPerRank(),a.rank(),128))));
        }
        int mutation=PermanentBuffs.amplifier(player,NightVisionProjection.MUTATION_ID);
        return new Grant(NightVisionProjection.combine(night,mutation),lava,astralStage,
            sightTier(player),(ActiveEffects.has(player,"water_vision")?1:0) |
            (io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers.rank(player,"spectral_sight")>0?2:0) | (MalumAttunement.stamina(player)?4:0));
    }
    private static int sightTier(ServerPlayer player){
        return ActiveEffects.type(player,"otherworld_sight").stream().mapToInt(a->a.effect().tier()).max().orElse(0);
    }
    public static int otherworldTier(ServerPlayer p){
        return usable(p)&&!NewbieMode.isNewbie(p)?sightTier(p):0;
    }
    public static boolean toggle(ServerPlayer p,String type){
        if(!type.equals(NIGHT)&&!type.equals(LAVA))return false;
        var matches=ActiveEffects.type(p,type);
        if(matches.isEmpty()||p.isCreative()||p.isSpectator()||NewbieMode.isNewbie(p))return false;
        boolean wasOn=matches.stream().anyMatch(a->enabled(p,a));
        if(!ProgressionApi.setMode(p,key(type),wasOn?"off":"on"))return false;
        reconcile(p,true);return true;
    }
    public static String mode(ServerPlayer p,String type){
        return ActiveEffects.type(p,type).stream().anyMatch(a->enabled(p,a))?"on":"off";
    }
    public static void reconcile(ServerPlayer p,boolean force){
        Grant next=grant(p),prior=LAST.put(p.getUUID(),next);
        // Heartbeat repairs missed initial/lifecycle synchronization; it is not a Night Vision expiry.
        int heartbeat=90;
        if(force||!next.equals(prior)||p.tickCount%heartbeat==0)
            VisionNetwork.send(p,next.nightAmplifier,next.lava,next.astralStage,next.otherworld,next.flags);
    }
    public static void forget(ServerPlayer p){LAST.remove(p.getUUID());}
}
