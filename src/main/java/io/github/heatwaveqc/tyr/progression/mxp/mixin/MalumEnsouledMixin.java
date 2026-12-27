package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.CombatSpirits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Some combat drops use the cached harvest when the ensouled carrier expires. */
@Pseudo
@Mixin(targets="com.sammy.malum.core.handlers.EnsouledItemHarvestHandler",remap=false)
public abstract class MalumEnsouledMixin {
    @WrapOperation(method="onItemExpire",at=@At(value="INVOKE",
        target="Lcom/sammy/malum/core/handlers/SoulHarvestHandler$SpiritSpawner;spawnSpirits(Lnet/minecraft/world/level/Level;)V"),
        require=0,allow=1,remap=false)
    private static void tyr$harvest(@Coerce Object spawner,Level level,Operation<Void> original){
        CombatSpirits.harvest(spawner,()->original.call(spawner,level));
    }
}
