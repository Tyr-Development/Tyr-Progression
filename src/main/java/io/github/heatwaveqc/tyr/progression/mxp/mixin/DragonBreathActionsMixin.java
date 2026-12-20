package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.ascension.DragonProvider;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Route the native breath's actions and restrictions. Its slot, debit and recovery stay native. */
@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance", remap=false)
public abstract class DragonBreathActionsMixin implements DragonProvider.BreathHost {
    @Shadow(remap=false) public abstract ResourceLocation location();

    @WrapOperation(method="tick(Lnet/minecraft/world/entity/player/Player;)V",
        at=@At(value="INVOKE", target="Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;cannotReserve(Lnet/minecraft/world/entity/player/Player;)Z"),
        require=0, remap=false)
    private boolean tyr$suspend(@Coerce Object instance, Player p, Operation<Boolean> call) {
        return call.call(instance, p) || p instanceof ServerPlayer server && DragonProvider.suspended(server, location());
    }

    @WrapOperation(method="tickActions(Lnet/minecraft/world/entity/player/Player;)V",
        at=@At(value="INVOKE", target="Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbility;tickDefaultActions(Lnet/minecraft/server/level/ServerPlayer;Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;I)V"),
        require=0, remap=false)
    private void tyr$breath(@Coerce Object ability, ServerPlayer p, @Coerce Object instance, int tick, Operation<Void> call) {
        DragonProvider.actions(p, instance, ability, tick, selected -> call.call(selected, p, instance, tick));
    }

    @WrapOperation(method="tick(Lnet/minecraft/world/entity/player/Player;)V",
        at=@At(value="INVOKE", target="Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbility;usageBlocked()Ljava/util/Optional;"),
        require=0, remap=false)
    private Optional<?> tyr$restrictions(@Coerce Object ability, Operation<Optional<?>> call, Player p) {
        return call.call(p instanceof ServerPlayer server ? DragonProvider.selected(server, this, ability) : ability);
    }
}
