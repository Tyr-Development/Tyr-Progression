package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.data.PermanentBuffSpec;
import io.github.heatwaveqc.tyr.progression.core.MutationPowerPolicy;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Single effect-ID/amplifier resolver for mutation and declarative skill grants.
 * No extra save state; ownership, activation and conditions come from existing Paths.
 */
public final class PermanentBuffs {
    private PermanentBuffs(){}
    private static final ThreadLocal<Boolean> RESOLVING=new ThreadLocal<>();
    private static final Set<String> WARNED=new HashSet<>();

    public static Map<String,Integer> active(ServerPlayer player){
        if(player==null||!player.isAlive()||player.isCreative()||player.isSpectator()
            ||NewbieMode.isNewbie(player)||player instanceof net.neoforged.neoforge.common.util.FakePlayer
            ||Boolean.TRUE.equals(RESOLVING.get()))return Map.of();
        RESOLVING.set(true);
        try{
            var result=new TreeMap<>(HunterMutations.active(player));
            for(var a:ActiveEffects.type(player,PermanentBuffSpec.TYPE)){
                String id=a.effect().params().get("effect");
                if(!MutationPowerPolicy.validId(id))continue;
                var holder=BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(id)).orElse(null);
                if(holder==null||holder.value().isInstantenous()){
                    if(WARNED.add(id))ProgressionMod.LOGGER.warn("Ignoring unavailable or instant permanent buff {}",id);
                    continue;
                }
                // Duplicate permanent sources use the strongest amplifier, not repeated callbacks.
                result.merge(id,PermanentBuffSpec.amplifier(a.effect(),a.rank()),Math::max);
            }
            return Map.copyOf(result);
        }finally{RESOLVING.remove();}
    }
}
