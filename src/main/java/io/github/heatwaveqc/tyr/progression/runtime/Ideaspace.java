package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** The native storage belongs to a UUID, even when a different player or an offline connector uses it. */
public final class Ideaspace extends SavedData {
    public interface Owned { void tyr$owner(MinecraftServer server, UUID owner); }
    public static final String VERSION="1.21.1-0.10.10-hotfix";
    private static final String CORE="tyr_progression:core";
    private static final String SKILL="tyr_progression:ideaspace";
    private final Map<UUID,Integer> offline=new HashMap<>();

    static int capacity(int nativeLimit,int rank){
        return rank>=1 && rank<=4 ? Math.max(nativeLimit,256<<rank) : nativeLimit;
    }
    static int achieved(int types){
        int rank=0;
        while(rank<4 && types>=(256<<rank))rank++;
        return rank;
    }

    private static Ideaspace index(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(Ideaspace::new,Ideaspace::load),"tyr_progression_ideaspace");
    }

    private int rank(MinecraftServer server,UUID owner,int types){
        var player=server.getPlayerList().getPlayer(owner);
        if(player==null)return offline.getOrDefault(owner,0);
        int rank=PathPowers.rank(player,"ideaspace");
        // Only committed inventory changes may grant deeds. Never reward simulations or a menu read.
        if(achieved(types)>rank && TrainingRewards.eligible(player,CORE)){
            for(int next=rank+1;next<=achieved(types);next++){
                ProgressionApi.recordFiltered(player,Signal.external(SKILL+"/"+next),path->path.id().equals(CORE));
                rank=PathPowers.rank(player,"ideaspace");
                if(rank<next)break;
            }
        }
        if(offline.getOrDefault(owner,0)!=rank){
            if(rank==0)offline.remove(owner);
            else offline.put(owner,rank);
            setDirty();
        }
        return rank;
    }
    public static int limit(MinecraftServer server,UUID owner,int nativeLimit,int changedTypes){
        if(server==null || !server.isSameThread())return nativeLimit;
        var core=PathRegistry.get(CORE);
        if(core==null||core.skill(SKILL)==null)return nativeLimit;
        return capacity(nativeLimit,index(server).rank(server,owner,changedTypes));
    }

    private static Ideaspace load(CompoundTag tag,HolderLookup.Provider provider){
        var cache=new Ideaspace();
        for(String id:tag.getAllKeys()){
            int rank=tag.getInt(id);
            if(rank>0 && rank<=4)cache.offline.put(UUID.fromString(id),rank);
        }
        return cache;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        offline.forEach((id,rank)->tag.putInt(id.toString(),rank));
        return tag;
    }
}
