package io.github.heatwaveqc.tyr.progression.client;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.network.PathResourceNetwork;
import io.github.heatwaveqc.tyr.progression.runtime.resources.ResourcePolicy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import java.lang.ref.WeakReference;
import java.util.List;

/** Personal read-only HUD. Never a local grant or persistent client meter. */
@EventBusSubscriber(modid=ProgressionMod.MOD_ID,value=Dist.CLIENT)
public final class PathResourceHud {
    private PathResourceHud(){}
    private static WeakReference<LocalPlayer> owner=new WeakReference<>(null);
    private static List<PathResourceNetwork.Meter> meters=List.of();
    private static int received=-1;
    private static float shield;
    private static int healthOffset;
    public static void accept(List<PathResourceNetwork.Meter> next,float fraction){
        var p=Minecraft.getInstance().player;
        owner=new WeakReference<>(p);received=p==null?-1:p.tickCount;
        meters=p==null?List.of():List.copyOf(next);
        shield=fraction>0&&fraction<=1?fraction:0;
    }
    private static boolean current(LocalPlayer p){
        return p!=null&&p==owner.get()&&p.isAlive()&&!p.isSpectator()
            &&received>=0&&p.tickCount>=received&&p.tickCount-received<=40;
    }
    @SubscribeEvent public static void beforeHealth(RenderGuiLayerEvent.Pre event){
        if(VanillaGuiLayers.PLAYER_HEALTH.equals(event.getName()))
            healthOffset=Minecraft.getInstance().gui.leftHeight;
    }
    @SubscribeEvent public static void afterHealth(RenderGuiLayerEvent.Post event){
        if(shield==0||!VanillaGuiLayers.PLAYER_HEALTH.equals(event.getName()))return;
        var mc=Minecraft.getInstance();var p=mc.player;
        // Inactive layers still fire events. Only draw if health actually occupied space.
        if(mc.gui.leftHeight<=healthOffset||mc.getCameraEntity()!=p||!current(p)||mc.options.hideGui)return;
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2-91,y=g.guiHeight()-healthOffset+6;
        // Absorption affects vanilla row spacing, never the length of the shield.
        int rows=(int)Math.ceil((p.getMaxHealth()+Math.ceil(p.getAbsorptionAmount()))/20);
        int step=Math.max(12-rows,3);
        int span=8*(int)Math.ceil(p.getMaxHealth()/2.0);
        for(int pixels=Math.round(span*shield);pixels>0&&y>=0;pixels-=80,y-=step)
            g.fill(x,y,x+Math.min(80,pixels),y+2,0xD035A8FF);
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(!current(p)||mc.options.hideGui||mc.screen!=null)return;
        var g=event.getGuiGraphics();int x=8,y=8,width=Math.min(154,g.guiWidth()-16);
        if(width<50)return;
        for(var m:meters){
            if(y+23>g.guiHeight()-40)break;
            String value=ResourcePolicy.display(m.value(),m.divisor())+" / "+ResourcePolicy.display(m.capacity(),m.divisor());
            int valueWidth=mc.font.width(value);
            String title=mc.font.plainSubstrByWidth(m.title(),Math.max(0,width-valueWidth-5));
            g.fill(x-2,y-2,x+width+2,y+20,0xA0101010);
            g.drawString(mc.font,title,x,y,0xffffffff,false);
            g.drawString(mc.font,value,x+width-valueWidth,y,0xffffffff,false);
            g.fill(x,y+12,x+width,y+18,0xff303030);
            int filled=(int)((long)width*m.value()/m.capacity());
            if(filled>0)g.fill(x,y+12,x+filled,y+18,0xff000000|m.color());
            y+=24;
        }
    }
}
