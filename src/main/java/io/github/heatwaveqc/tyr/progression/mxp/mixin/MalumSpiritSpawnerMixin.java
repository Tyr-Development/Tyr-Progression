package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.CombatSpirits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.sammy.malum.core.handlers.SoulHarvestHandler$SpiritSpawner",remap=false)
public abstract class MalumSpiritSpawnerMixin {
    @Inject(method="createSpiritEntity",at=@At("RETURN"),require=0,remap=false)
    private void tyr$origin(ItemStack stack,Vec3 position,CallbackInfoReturnable<Entity> result){
        CombatSpirits.created(this,stack,result.getReturnValue());
    }
}
