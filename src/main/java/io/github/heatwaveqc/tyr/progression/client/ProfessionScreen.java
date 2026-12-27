package io.github.heatwaveqc.tyr.progression.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Read-only Path guide. The server checks the actual rite in the world. */
final class ProfessionScreen extends Screen {
    private final ProgressionScreen parent;
    private final JsonArray options;
    private int index,scroll,maxScroll;
    ProfessionScreen(ProgressionScreen parent,JsonArray options) {
        super(Component.literal("Path rites"));
        this.parent=parent;
        this.options=options;
    }
    private JsonObject selected(){return options.get(index).getAsJsonObject();}
    private void move(int delta) {
        scroll=0;
        index=Math.floorMod(index+delta,options.size());
    }
    @Override protected void init() {
        int left=width/2-Math.min(180,width/2-12),right=width-left;
        addRenderableWidget(Button.builder(Component.literal("<"),b->move(-1)).bounds(left,32,30,20).build());
        addRenderableWidget(Button.builder(Component.literal(">"),b->move(1)).bounds(right-30,32,30,20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(left,height-32,70,20).build());
        move(0);
    }
    @Override public void onClose(){Minecraft.getInstance().setScreen(parent);}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){}
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        int left=width/2-Math.min(180,width/2-12);
        g.fill(0,0,width,height,0xFF13101D);
        g.fill(left-5,26,width-left+5,height-39,0xFF211D30);
        g.drawCenteredString(font,title,width/2,10,0xFFE8DFC9);
        var option=selected();
        String name=option.get("title").getAsString()+"   "+(index+1)+" / "+options.size();
        g.drawCenteredString(font,name,width/2,38,0xFFD4C4F0);
        g.enableScissor(left,57,width-left,height-43);
        int y=62-scroll;
        String blocker=option.get("blocker").getAsString();
        for(String text:List.of(option.get("description").getAsString(),blocker)){
            if(text.isEmpty()) continue;
            int color=y==62-scroll?0xFFE8DFC9:0xFFFFBC96;
            for(var line:font.split(Component.literal(text),width-2*left-12)){
                g.drawString(font,line,left+6,y,color,false);
                y+=font.lineHeight+1;
            }
            y+=6;
        }
        g.disableScissor();
        maxScroll=Math.max(0,y+scroll-height+43);
        if(maxScroll>0) {
            int top=57+(height-112)*scroll/maxScroll;
            g.fill(width-left-2,top,width-left,top+12,0xFFD4C4F0);
        }
        super.render(g,mx,my,partial);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        scroll=Math.clamp(scroll-(int)Math.signum(dy)*22,0,maxScroll);
        return true;
    }
}
