package io.github.heatwaveqc.tyr.progression.client;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.foundation.MxpFeedbackMath;
import io.github.heatwaveqc.tyr.progression.network.MxpGainNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;

/** Transient, server-driven MXP overlay. Does not replace vanilla XP. */
@EventBusSubscriber(modid=ProgressionMod.MOD_ID,value=Dist.CLIENT)
public final class MxpGainHud {
    private MxpGainHud(){}
    private static final int HOLD=60,FADE=20;
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID,"textures/gui/mxp_gain.png");
    private static WeakReference<LocalPlayer> owner=new WeakReference<>(null);
    private static int received=-1;
    private static long level;
    private static double fraction;
    private static BigDecimal earned=BigDecimal.ZERO;
    private record Row(MxpGainNetwork.Rank rank,int received){}
    private static final java.util.LinkedHashMap<String,Row> rows=new java.util.LinkedHashMap<>();
    private static void reset(LocalPlayer p){
        if(owner.get()!=p){rows.clear();received=-1;owner=new WeakReference<>(p);}
    }
    public static void accept(MxpGainNetwork.Rank rank){
        var p=Minecraft.getInstance().player;
        if(p==null||rank.rank()<1||rank.current()<1||rank.current()>rank.required())return;
        reset(p);
        rows.put(rank.key()+"#"+rank.rank(),new Row(rank,p.tickCount));
        while(rows.size()>32)rows.pollFirstEntry();
    }
    public static void accept(MxpGainNetwork.Gain gain){
        var p=Minecraft.getInstance().player;
        if(p==null||gain.level()<0||!Double.isFinite(gain.fraction())||gain.fraction()<0||gain.fraction()>1)return;
        try{
            BigDecimal delta=new BigDecimal(gain.amount());
            if(delta.signum()<=0||Math.abs((long)delta.scale())>128)return;
            reset(p);
            boolean burst=received>=0&&p.tickCount>=received&&p.tickCount-received<HOLD+FADE;
            earned=burst?earned.add(delta):delta;
            received=p.tickCount;level=gain.level();fraction=gain.fraction();
        }catch(NumberFormatException ignored){}
    }
    private static int alpha(int rgb,int a){return (a<<24)|(rgb&0xffffff);}
    private static int visibleBars(int width,int height){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||p!=owner.get()||!p.isAlive()||p.isSpectator()||p.isCreative()||mc.options.hideGui||mc.screen!=null||width<120)return 0;
        rows.values().removeIf(row->MxpFeedbackMath.alpha(p.tickCount-row.received(),HOLD,FADE)<8);
        int total=rows.size()+(mxpAlpha(p)>=8?1:0);
        int room=Math.max(0,(barY(height)+3)/21);
        return Math.min(total,Math.min(4,room));
    }
    private static int mxpAlpha(LocalPlayer p){
        return received<0?0:MxpFeedbackMath.alpha(p.tickCount-received,HOLD,FADE);
    }
    private static int barY(int guiHeight){
        var p=Minecraft.getInstance().player;
        int healthRows=Math.max(1,(int)Math.ceil((p.getMaxHealth()+p.getAbsorptionAmount())/20.0));
        // Above vanilla health, armor, air/vehicle indicators and actionbar.
        int y=guiHeight-90-Math.min(48,(healthRows-1)*5);
        if(p.getVehicle()!=null||p.isUnderWater())y-=12;
        return y;
    }
    /** Reserve vertical space for our own challenge overlay only while actually visible. */
    public static int challengeBottom(int width,int height,int normalBottom){
        int bars=visibleBars(width,height);
        return bars==0?normalBottom:Math.min(normalBottom,barY(height)-16-(bars-1)*21);
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();var g=event.getGuiGraphics();
        int bars=visibleBars(g.guiWidth(),g.guiHeight());if(bars==0)return;
        int width=Math.min(184,g.guiWidth()-20),x=(g.guiWidth()-width)/2,y=barY(g.guiHeight());
        var p=mc.player;
        int a=mxpAlpha(p);
        if(a>=8){
            String gain=earned.round(new java.math.MathContext(5)).stripTrailingZeros().toPlainString();
            draw(g,x,y,width,fraction,a,mc.font.plainSubstrByWidth("MXP "+level+"  +"+gain,width),false);
            y-=21;bars--;
        }
        if(bars==0)return;
        // Page overflow while retaining parallel progress from the same action.
        var list=java.util.List.copyOf(rows.values());
        int start=list.size()<=bars?0:(p.tickCount/20*bars)%list.size();
        for(int i=0;i<bars;i++){
            var row=list.get((start+i)%list.size());
            var rank=row.rank();
            boolean done=rank.current()==rank.required();
            String amount=rank.percentage()?(rank.current()<100?"<1%":rank.current()/100+"%")
                :rank.current()+"/"+rank.required();
            String suffix="  R"+rank.rank()+(done?" earned":"  "+amount);
            String title=mc.font.plainSubstrByWidth(rank.title(),Math.max(1,width-mc.font.width(suffix)))+suffix;
            draw(g,x,y,width,(double)rank.current()/rank.required(),
                MxpFeedbackMath.alpha(p.tickCount-row.received(),HOLD,FADE),title,true);
            y-=21;
        }
    }
    private static void draw(net.minecraft.client.gui.GuiGraphics g,int x,int y,int width,double fraction,int a,String title,boolean practice){
        var mc=Minecraft.getInstance();
        int filled=(int)Math.round((width-2)*fraction);
        if(practice&&fraction<1)filled=Math.clamp(filled,1,width-3);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f,1f,1f,a/255f);
        try{
            g.blit(TEXTURE,x,y,0f,0f,width,7,184,14);
            if(practice)com.mojang.blaze3d.systems.RenderSystem.setShaderColor(.92f,.70f,1f,a/255f);
            if(filled>0)g.blit(TEXTURE,x+1,y+1,1f,8f,filled,5,184,14);
        }finally{
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f,1f,1f,1f);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
        g.drawString(mc.font,title,x+(width-mc.font.width(title))/2,y-11,alpha(0xe6cbff,a),true);
    }
}
