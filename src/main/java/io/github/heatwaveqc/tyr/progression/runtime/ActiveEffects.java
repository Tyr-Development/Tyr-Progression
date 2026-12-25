package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.data.ArsThreadSlots;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex;
import io.github.heatwaveqc.tyr.progression.foundation.EffectResolution;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Native host of the live effect resolver. No gameplay implementation or result cache. */
public final class ActiveEffects {
    private ActiveEffects(){}
    public static List<EffectRuntime.Active> all(ServerPlayer player){
        var snapshot=PathRegistry.snapshot();return resolve(player,snapshot,snapshot.effectIndex().all());
    }
    static List<EffectRuntime.Active> route(ServerPlayer player,PathRegistry.Snapshot snapshot,String route){
        return resolve(player,snapshot,snapshot.effectIndex().route(route));
    }
    public static List<EffectRuntime.Active> type(ServerPlayer player,String type){
        return type(player,PathRegistry.snapshot(),type);
    }
    static List<EffectRuntime.Active> type(ServerPlayer player,PathRegistry.Snapshot snapshot,String type){
        return resolve(player,snapshot,snapshot.effectIndex().type(type));
    }
    public static boolean has(ServerPlayer player,String type){return !type(player,type).isEmpty();}
    static List<EffectRuntime.Active> all(ServerPlayer player,Map<String,Definition.Path> paths){
        // Ad hoc definitions are not part of the reload-scoped index.
        return EffectResolution.resolve(EffectIndex.build(paths,type->null).all(),
            new PlayerState(player,PathRegistry.snapshot(),false),EffectRuntime.Active::new);
    }
    static List<EffectRuntime.Active> resolve(ServerPlayer p,PathRegistry.Snapshot snapshot,List<EffectIndex.PathEffects> groups){
        if(groups.isEmpty())return List.of();
        var owned=ProgressionApi.ownedEffects(p,snapshot,groups);
        return owned.isEmpty()?List.of():EffectResolution.resolve(owned,new PlayerState(p,snapshot,false),EffectRuntime.Active::new);
    }
    /** Owner-only, flat Path damage for each eligible item, independent of what is currently held. */
    static Map<ResourceLocation,Double> attackPreviews(ServerPlayer player){
        var snapshot=PathRegistry.snapshot();
        var owned=ProgressionApi.ownedEffects(player,snapshot,snapshot.access().attackPreviews());
        var active=EffectResolution.resolve(owned,
            new PlayerState(player,snapshot,true),EffectRuntime.Active::new);
        if(active.isEmpty())return Map.of();
        var bonuses=new HashMap<ResourceLocation,Double>();
        snapshot.capabilities().dispatchLocated(EffectHandlers.ATTRIBUTE_PROJECTION,active,(handler,a)->{
            var contribution=handler.attributeContribution(a.id(),a.rank());
            bonuses.merge(ResourceLocation.parse(a.id()),contribution.amount(),Double::sum);
        });
        return Map.copyOf(bonuses);
    }
    private record PlayerState(ServerPlayer player,PathRegistry.Snapshot snapshot,boolean preview) implements EffectResolution.Live{
        public Track track(String path){return ProgressionApi.track(player,path,snapshot);}
        public boolean pathEligible(String path){return snapshot.access().eligible(player,path);}
        public boolean powersSuspended(String path){return ClothingApi.powersSuspended(player,path);}
        public int effectiveRank(String path,String skill,int owned){
            int rank=snapshot.access().effectiveRank(player,path,skill,owned);
            if(rank==0||!ArsThreadSlots.thread(path,skill))return rank;
            int slot=SkillActivation.threadSlot(player,skill);
            return slot==0?0:ArsThreadSlots.tier(track(path),slot);
        }
        public boolean equipmentAllows(Definition.Skill skill,Definition.Effect effect){
            return EquipmentExclusion.TYPE.equals(effect.type())||!EquipmentExclusion.conflicts(player,skill);
        }
        public boolean hasActivation(String path,String skill){return snapshot.access().activation(path,skill)!=null;}
        public boolean activationActive(String path,String skill){return SkillActivation.active(player,path,skill,snapshot);}
        public boolean effectEligible(String path,String skill,int index){
            // Only the indexed item check moves to hover. All Path and skill gates still apply.
            return preview ? snapshot.access().skillEligible(player,path,skill)
                           : snapshot.access().effectEligible(player,path,skill,index);
        }
        public boolean sprinting(){return player.isSprinting();}
        public boolean sneaking(){return player.isCrouching();}
        public boolean emptyHand(){return player.getMainHandItem().isEmpty();}
        public boolean unarmored(){return ClothingApi.isUnarmored(player);}
    }
}
