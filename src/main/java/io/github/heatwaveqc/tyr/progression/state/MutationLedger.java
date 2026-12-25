package io.github.heatwaveqc.tyr.progression.state;

import com.mojang.serialization.Codec;
import io.github.heatwaveqc.tyr.library.state.ImmutableState;
import io.github.heatwaveqc.tyr.progression.data.HunterMutationPolicy;
import java.util.Map;
import java.util.function.Predicate;

/** Each configured mutation policy owns a separate persistent state. */
public record MutationLedger(Map<String,HunterMutationState> paths){
    public MutationLedger{paths=Map.copyOf(paths);}
    public static MutationLedger empty(){return new MutationLedger(Map.of());}
    public static Codec<MutationLedger> codec(){return Codec.unboundedMap(Codec.STRING,HunterMutationState.codec()).xmap(MutationLedger::new,MutationLedger::paths);}
    /** No character projection for misses, even with other unlocked effects or partial brews. */
    public boolean hasUnlocked(String id){
        for(var state:paths.values())if(state.unlocked().containsKey(id))return true;
        return false;
    }
    public int amplifier(String id,Map<String,HunterMutationPolicy> policies,Predicate<String> eligible){
        int best=-1;
        for(var entry:paths.entrySet()){
            Integer rank=entry.getValue().unlocked().get(id);
            if(rank==null)continue;
            var policy=policies.get(entry.getKey());
            if(policy!=null&&policy.eligible(id,false)&&eligible.test(entry.getKey()))
                best=Math.max(best,Math.min(rank,policy.maximumAmplifier()));
        }
        return best;
    }
    public MutationLedger with(String id,HunterMutationState state){
        return new MutationLedger(ImmutableState.with(paths,id,state));
    }
}
