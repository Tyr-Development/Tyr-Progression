package io.github.heatwaveqc.tyr.progression.client;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.network.AbilityNetwork;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Read-only until an explicit selection. The server checks the prior selection again. */
public final class FocusWheel extends Screen {
    private record Choice(String id,String title) {}
    private static final int PAGE=8;
    private final List<Choice> choices=new ArrayList<>();
    private final String selected;
    private int page,index=-1;
    private boolean keyboard;

    public static void receive(AbilityNetwork.FocusList list) {
        var mc=Minecraft.getInstance();
        if (mc.screen==null && mc.player!=null && mc.player.isAlive()) mc.setScreen(new FocusWheel(list));
    }

    private FocusWheel(AbilityNetwork.FocusList list) {
        super(Component.literal("Intrinsic Focus"));
        selected=list.selected();
        JsonParser.parseString(list.choices()).getAsJsonObject().entrySet().forEach(entry->
            choices.add(new Choice(entry.getKey(),entry.getValue().getAsString())));
        choices.sort(Comparator.comparing(Choice::title).thenComparing(Choice::id));
        for(int i=0;i<choices.size();i++) if(choices.get(i).id().equals(selected)) {
            page=i/PAGE;
            index=i%PAGE;
        }
    }

    @Override public boolean isPauseScreen(){ return false; }
    private int count(){return Math.min(PAGE,choices.size()-page*PAGE);}
    private int pages(){return Math.max(1,(choices.size()+PAGE-1)/PAGE);}
    private int rx(){return Math.min(165,width/3);}
    private int ry(){return Math.min(104,(height-98)/2);}
    private int hit(double x,double y){
        if(count()==0)return -1;
        double dx=(x-width/2)/rx(),dy=(y-height/2)/ry();
        double r=dx*dx+dy*dy;
        if(r<.18 || r>2.6)return -1;
        return Math.floorMod((int)Math.round(Math.atan2(dx,-dy)*count()/(2*Math.PI)),count());
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xB00D0B16);
        int cx=width/2,cy=height/2;
        g.drawCenteredString(font,"Intrinsic Focus   "+(page+1)+" / "+pages(),cx,10,0xFFFFE4AE);
        int hover=keyboard?index:hit(mx,my);
        for(int i=0;i<count();i++) {
            Choice choice=choices.get(page*PAGE+i);
            double angle=i*2*Math.PI/count();
            int x=cx+(int)Math.round(rx()*Math.sin(angle)),y=cy-(int)Math.round(ry()*Math.cos(angle));
            boolean active=choice.id().equals(selected);
            int accent=active?0xFF61E6BA:hover==i?0xFFFFD38A:0xFF9187AE;
            int w=Math.min(width/6-4,65);
            g.fill(x-w,y-10,x+w,y+10,accent);
            g.fill(x-w+1,y-9,x+w-1,y+9,i==hover?0xFF403451:0xFF1C182B);
            String label=(i+1)+" "+choice.title();
            if(font.width(label)>2*w-6) label=font.plainSubstrByWidth(label,2*w-16)+"…";
            g.drawCenteredString(font,label,x,y-4,accent);
        }
        if(choices.isEmpty())g.drawCenteredString(font,"No focus learned yet",cx,cy-4,0xFFD4CBDF);
        else {
            String label=hover>=0?choices.get(page*PAGE+hover).title():"Cancel";
            g.drawCenteredString(font,font.plainSubstrByWidth(label,Math.max(96,rx())),cx,cy-4,0xFFFFFFFF);
        }
        g.drawCenteredString(font,"0  Off",cx,height-31,selected.equals(IntrinsicCasting.OFF)?0xFF61E6BA:0xFFFFD38A);
        g.drawCenteredString(font,"1–8 Select   •   Scroll or ← → Page   •   Esc Cancel",cx,height-15,0xFFD4CBDF);
    }

    private void choose(String id) {
        if(!id.equals(selected))PacketDistributor.sendToServer(
            new AbilityNetwork.Action("focus_select "+selected+" "+id));
        onClose();
    }
    private void changePage(int direction) {
        page=Math.floorMod(page+direction,pages());
        index=count()>0?0:-1;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button!=0){onClose();return true;}
        if(Math.abs(x-width/2)<34 && y>=height-35 && y<=height-19)choose(IntrinsicCasting.OFF);
        else {
            int i=hit(x,y);
            if(i<0)onClose();else choose(choices.get(page*PAGE+i).id());
        }
        return true;
    }
    @Override public void mouseMoved(double x,double y){keyboard=false;}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical!=0)changePage(vertical<0?1:-1);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        keyboard=true;
        if(key==GLFW.GLFW_KEY_0)choose(IntrinsicCasting.OFF);
        else if(key>=GLFW.GLFW_KEY_1 && key<GLFW.GLFW_KEY_1+count())
            choose(choices.get(page*PAGE+key-GLFW.GLFW_KEY_1).id());
        else if(key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_RIGHT)changePage(key==GLFW.GLFW_KEY_RIGHT?1:-1);
        else if(count()>0 && (key==GLFW.GLFW_KEY_UP || key==GLFW.GLFW_KEY_DOWN))
            index=index<0?0:Math.floorMod(index+(key==GLFW.GLFW_KEY_UP?-1:1),count());
        else if(key==GLFW.GLFW_KEY_ENTER && index>=0)choose(choices.get(page*PAGE+index).id());
        else return super.keyPressed(key,scan,mods);
        return true;
    }
}
