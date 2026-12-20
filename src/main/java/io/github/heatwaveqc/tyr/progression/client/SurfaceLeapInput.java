package io.github.heatwaveqc.tyr.progression.client;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.network.AbilityNetwork;
import io.github.heatwaveqc.tyr.progression.runtime.ClientPowerSnapshot;
import io.github.heatwaveqc.tyr.progression.runtime.SurfaceLeap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Send intent for native jump and empty attack inputs. The server resolves actual movement. */
@EventBusSubscriber(modid=ProgressionMod.MOD_ID,value=Dist.CLIENT)
public final class SurfaceLeapInput {
    private SurfaceLeapInput(){}
    private static LocalPlayer previous;
    private static boolean held;
    // Entity and block attacks already reach the server. Only an empty click needs a request.
    @SubscribeEvent public static void miss(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickEmpty event){
        var p=event.getEntity();
        if(!p.onGround() && p.getMainHandItem().isEmpty())
            PacketDistributor.sendToServer(new AbilityNetwork.Action("flying_kick"));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Pre event){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        boolean down=mc.options.keyJump.isDown();
        if(p!=previous){previous=p;held=down;return;}
        boolean pressed=down&&!held;
        held=down;
        if(p==null||mc.screen!=null||!pressed||!ClientPowerSnapshot.active(p,SurfaceLeap.POWER)
            ||!Double.isFinite(SurfaceLeap.depth(p)))return;
        PacketDistributor.sendToServer(new AbilityNetwork.Action("surface_leap"));
    }
}
