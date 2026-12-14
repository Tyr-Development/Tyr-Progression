package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.HeightFallTrial;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Share vanilla's fall origin and guard the accepted server movement that resolves damage. */
@Mixin(ServerPlayer.class)
public abstract class HeightFallTrialMixin implements HeightFallTrial.FallStart {
    @Shadow private Vec3 startingToFallPosition;

    @Override public Vec3 tyr$fallStart(){return startingToFallPosition;}

    @WrapMethod(method="doCheckFallDamage(DDDZ)V")
    private void tyr$solidLanding(double dx,double dy,double dz,boolean onGround,Operation<Void> original){
        if(!onGround||startingToFallPosition==null){
            original.call(dx,dy,dz,onGround);
            return;
        }
        HeightFallTrial.aroundLanding((ServerPlayer)(Object)this,startingToFallPosition,dy,true,
            ()->original.call(dx,dy,dz,onGround));
    }
}
