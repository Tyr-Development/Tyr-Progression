package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The shrieker and the Warden share this source. Command effects never enter here. */
@Mixin(Warden.class)
abstract class NaturalDarknessMixin {
    @ModifyExpressionValue(method="applyDarknessAround",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/effect/MobEffectUtil;addEffectToPlayersAround(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;DLnet/minecraft/world/effect/MobEffectInstance;I)Ljava/util/List;"))
    private static List<ServerPlayer> tyr$natural(List<ServerPlayer> players) {
        Fieldwork.darkness(players);
        return players;
    }
}
