package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.MartialItems;
import java.util.Map;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="pixlepix.auracascade.enchantment.KaleidoscopicOriginalEffects",remap=false)
abstract class KaleidoscopicDamageMixin {
    // Wrap only the damage calculation. The same helper is used for block conversion and chain breaking.
    @WrapOperation(method="modifyDamage",at=@At(value="INVOKE",
        target="Lpixlepix/auracascade/enchantment/KaleidoscopicOriginalEffects;levels(Lnet/minecraft/world/entity/player/Player;)Ljava/util/Map;"),require=2,remap=false)
    private static Map<?,?> tyr$levels(Player owner,Operation<Map<?,?>> original){
        var physical=original.call(owner);
        if(!physical.isEmpty()||!owner.getMainHandItem().isEmpty())return physical;
        return MartialItems.pairLevels(owner,physical);
    }
}
