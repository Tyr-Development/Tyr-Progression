package io.github.heatwaveqc.tyr.progression.client;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.runtime.ClientNightVision;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import io.github.heatwaveqc.tyr.progression.foundation.client.LavaFogHook;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import java.lang.ref.WeakReference;

/** Persistent server-projected visual powers, scoped to player identity and dimension. */
@EventBusSubscriber(modid=ProgressionMod.MOD_ID,value=Dist.CLIENT)
public final class ClientVision {
    private ClientVision(){}
    private static WeakReference<LocalPlayer> owner=new WeakReference<>(null);
    private static int lava,otherworld,astralStage;
    private static boolean water,spectral,stamina;
    private static String dimension="";
    public static void accept(String dimension,int nightAmplifier,int range,int astral,int otherworldTier,int flags){
        LocalPlayer player=Minecraft.getInstance().player;
        if(player==null||!player.level().dimension().location().toString().equals(dimension))return;
        ClientNightVision.accept(player,dimension,nightAmplifier);
        owner=new WeakReference<>(player);lava=Math.max(0,Math.min(128,range));
        astralStage=Math.max(-1,Math.min(4,astral));
        otherworld=Math.max(0,Math.min(2,otherworldTier));
        water=(flags&1)!=0; spectral=(flags&2)!=0; stamina=(flags&4)!=0;
        ClientVision.dimension=dimension;
    }
    private static boolean entitled(LivingEntity entity){
        var player=Minecraft.getInstance().player;
        return player!=null&&entity==player&&owner.get()==player&&player.isAlive()&&!player.isSpectator()
            &&!player.isCreative()&&player.level().dimension().location().toString().equals(dimension);
    }
    private static boolean valid(LivingEntity entity){
        return entitled(entity)&&!entity.hasEffect(MobEffects.BLINDNESS)&&!entity.hasEffect(MobEffects.DARKNESS);
    }
    public static int otherworldTier(LivingEntity entity){return entitled(entity)?otherworld:0;}
    public static boolean stamina(LivingEntity player){return stamina && entitled(player);}
    public static boolean spectral(){return spectral && valid(Minecraft.getInstance().player);}
    public static boolean night(LivingEntity entity){return ClientNightVision.amplifier(entity)>=0;}
    private static void clear(){
        ClientNightVision.clear();owner=new WeakReference<>(null);lava=otherworld=astralStage=0;water=spectral=stamina=false;dimension="";
    }
    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event){clear();}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){clear();}
    @SubscribeEvent public static void clonePlayer(ClientPlayerNetworkEvent.Clone event){clear();}
    /** Server-projected stage, never inferred from local Astral UI. */
    public static int astralStage(){
        LocalPlayer player=Minecraft.getInstance().player;
        return player!=null&&valid(player)?astralStage:0;
    }
    public static boolean clearWater(Camera camera){
        return water&&camera.getFluidInCamera()==FogType.WATER
            &&camera.getEntity() instanceof LivingEntity entity&&valid(entity);
    }
    @SubscribeEvent public static void fluidFog(ViewportEvent.RenderFog event){
        if(lava>0&&event.getCamera().getEntity() instanceof LivingEntity entity&&valid(entity))
            LavaFogHook.apply(event,true,lava);
    }
}
