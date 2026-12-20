package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.network.AbilityNetwork;
import io.github.heatwaveqc.tyr.progression.runtime.ClientPowerSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Rising edges of the ordinary jump key issue requests only. Flight state stays on the server. */
@EventBusSubscriber(modid=ProgressionMod.MOD_ID,value=Dist.CLIENT)
public final class FlightInput {
    private FlightInput() {}
    private static boolean held;
    private static LocalPlayer previous;

    @SubscribeEvent public static void tick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        boolean down = mc.options.keyJump.isDown();
        boolean pressed = down && !held && previous==p;
        previous = p;
        held = down;
        if (!pressed || p==null || mc.screen!=null || p.onGround() || p.isFallFlying()
            || p.getAbilities().flying || !ClientPowerSnapshot.active(p,GrovePaths.JUMP)) return;
        PacketDistributor.sendToServer(new AbilityNetwork.Action("hearth_jump"));
    }
}
