package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.curios.CurioAccess;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Extend the provider’s own equipment calculation. Never synthesize or refill a barrier. */
public final class PastelPowers {
    private PastelPowers(){}
    private static final String CORE="azuresque_dike_core";
    private static final Map<String,String> SLOTS=Map.of("azure_dike_ring","ring","azure_dike_belt","belt",CORE,"pin");
    private static final Map<ServerPlayer,Set<String>> LAST=new WeakHashMap<>();
    public static boolean accepts(ServerPlayer p,String skill){
        if(!skill.startsWith(IntrinsicFocus.ROOT))return true;
        var key=skill.substring(IntrinsicFocus.ROOT.length());
        String name=switch(key){
            case "nightfalls_blade" -> "equipment/nightfalls_blade";
            case "resonance" -> "enchantments/resonance_crafting";
            default -> SLOTS.containsKey(key)?"trinkets/"+key:null;
        };
        if(name==null)return true;
        var a=p.getServer().getAdvancements().get(ResourceLocation.parse("pastel:unlocks/"+name));
        return a!=null&&p.getAdvancements().getOrStartProgress(a).isDone();
    }
    private static boolean enabled(ServerPlayer p,String key){
        return PathPowers.rank(p,"monk/"+key)>0&&accepts(p,IntrinsicFocus.ROOT+key);
    }
    static boolean resonance(ServerPlayer p){return enabled(p,"resonance");}
    public static boolean vulnerable(LivingEntity e){return e instanceof ServerPlayer p&&enabled(p,CORE);}
    static void reconcile(ServerPlayer p){
        var next=new HashSet<String>();
        for(String key:SLOTS.keySet())if(enabled(p,key))next.add(key);
        var prior=LAST.get(p);
        if(next.equals(prior))return;
        var item=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("pastel:azure_dike_ring"));
        if(item.isEmpty())return;
        LAST.put(p,Set.copyOf(next));
        MxpReflect.call(item.get(),"recalculate",p);
    }
    public static List<?> contributions(List<?> original,LivingEntity wearer){
        if(!(wearer instanceof ServerPlayer p))return original;
        List<Object> result=new ArrayList<>(original);
        for(var entry:SLOTS.entrySet()){
            if(!enabled(p,entry.getKey()))continue;
            var item=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("pastel:"+entry.getKey()));
            if(item.isEmpty()||original.stream().anyMatch(r->MxpReflect.call(r,"stack") instanceof ItemStack s&&s.is(item.get())))continue;
            var slot=CurioAccess.contribution(p,entry.getValue(),item.get().getDefaultInstance());
            if(slot!=null)result.add(slot);
        }
        return result;
    }
}
