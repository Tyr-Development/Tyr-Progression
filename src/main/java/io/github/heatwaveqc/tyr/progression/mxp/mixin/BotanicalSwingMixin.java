package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A virtual feather is invisible to the native client-side empty-air check. Native
 * trySpawnAuraFire still owns the strength, same-tick guard, mana charge and projectile. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class BotanicalSwingMixin {
    @Shadow public ServerPlayer player;

    @Inject(method="handleAnimate",at=@At("TAIL"))
    private void tyr$jingwei(ServerboundSwingPacket packet,CallbackInfo ci) {
        if (packet.getHand()==InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()) BotanicalPowers.swing(player);
    }
}
