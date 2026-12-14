package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.HeightFallTrial;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe only movement through a fall-resetting surface or native water contact.
 * The ray can hit before position updates, and water contact resets before isInWater changes. */
@Mixin(Entity.class)
public abstract class FallResetMixin {
    @WrapOperation(method={"move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
                           "updateInWaterStateAndDoWaterCurrentPushing()V"},
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;resetFallDistance()V"),require=2)
    private void tyr$surfaceLanding(Entity entity,Operation<Void> original){
        if(entity instanceof ServerPlayer player && player.fallDistance>0){
            var start=((HeightFallTrial.FallStart)player).tyr$fallStart();
            if(start!=null){
                HeightFallTrial.aroundLanding(player,start,0,false,()->original.call(entity));
                return;
            }
        }
        original.call(entity);
    }
}
