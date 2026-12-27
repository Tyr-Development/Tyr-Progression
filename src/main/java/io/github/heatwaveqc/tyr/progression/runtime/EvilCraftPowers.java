package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

public final class EvilCraftPowers {
    private EvilCraftPowers(){}
    private static final String RING="org.cyclops.evilcraft.item.ItemVengeanceRing";
    private static final boolean PINNED=ModList.get().getModContainerById("evilcraft")
        .map(c->"1.2.103".equals(c.getModInfo().getVersion().toString())).orElse(false);
    public static boolean invite(LivingDeathEvent death){
        return PINNED && death.getSource().getDirectEntity() instanceof ServerPlayer p
            && PathPowers.rank(p,"invite_vengeance")>0;
    }
    static void tick(ServerPlayer p){
        if(!PINNED || p.tickCount%5!=0 || PathPowers.rank(p,"invite_vengeance")<1)return;
        try{
            int range=Class.forName(RING+"Config").getField("areaOfEffect").getInt(null);
            MxpReflect.staticCall(RING,"toggleVengeanceArea",p.level(),p,range,true,true,false);
            MxpReflect.staticCall(RING,"updateRingPowers",p);
        }catch(ReflectiveOperationException|LinkageError unavailable){/* Native provider unavailable. */}
    }
    public static float extraction(float original,LivingDeathEvent death){
        if(!PINNED || !(death.getSource().getDirectEntity() instanceof ServerPlayer p)
                || !death.getSource().is(DamageTypes.PLAYER_ATTACK) || PathPowers.rank(p,"bloody_palm")==0)return original;
        try{
            return (float)Class.forName("org.cyclops.evilcraft.item.ItemVeinSwordConfig")
                .getField("extractionBoost").getDouble(null);
        }catch(ReflectiveOperationException|LinkageError unavailable){return original;}
    }
}
