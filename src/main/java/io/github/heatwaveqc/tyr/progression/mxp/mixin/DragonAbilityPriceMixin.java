package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.runtime.forms.DragonManaCapacity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Only active abilities. Leave reserved mana, passive triggers, XP conversion
 * and the actual application of costs and timers entirely with Dragon Survival. */
@Pseudo
@Mixin(targets="by.dragonsurvivalteam.dragonsurvival.registry.dragon.ability.DragonAbilityInstance", remap=false)
public abstract class DragonAbilityPriceMixin {
    @Shadow(remap=false) public abstract boolean isPassive();

    @ModifyExpressionValue(method={"hasEnoughMana(Lnet/minecraft/world/entity/player/Player;)Z","tickActions(Lnet/minecraft/world/entity/player/Player;)V"},
        at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/activation/Activation;getInitialManaCost(I)F"),
        require=0,allow=2,remap=false)
    private float tyr$initial(float cost, Player player) {
        return cost > 0 && !isPassive() ? DragonManaCapacity.rates(player).price(cost) : cost;
    }

    // The TICKING local supplies both the affordability check and the native debit.
    @ModifyExpressionValue(method="tickActions(Lnet/minecraft/world/entity/player/Player;)V",
        at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/DragonAbilityInstance;getContinuousManaCost(Lby/dragonsurvivalteam/dragonsurvival/common/codecs/ability/ManaCost$ManaCostType;)F"),
        require=0,allow=1,remap=false)
    private float tyr$channel(float cost, Player player) {
        return cost > 0 && !isPassive() ? DragonManaCapacity.rates(player).price(cost) : cost;
    }

    @ModifyExpressionValue(method="release(Lnet/minecraft/world/entity/player/Player;)V",
        at=@At(value="INVOKE",target="Lby/dragonsurvivalteam/dragonsurvival/registry/dragon/ability/activation/Activation;getCooldown(I)I"),
        require=0,allow=1,remap=false)
    private int tyr$recovery(int ticks, Player player) {
        return ticks > 0 && !isPassive() ? DragonManaCapacity.rates(player).cooldown(ticks) : ticks;
    }
}
