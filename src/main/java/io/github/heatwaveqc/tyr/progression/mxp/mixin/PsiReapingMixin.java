package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.SpellTraining;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Psi 110 passes the actual focal point as the explosion source. */
@Pseudo
@Mixin(targets="vazkii.psi.common.spell.trick.PieceTrickExplode",remap=false)
public abstract class PsiReapingMixin {
    @WrapOperation(method="execute(Lvazkii/psi/api/spell/SpellContext;)Ljava/lang/Object;",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"),
            require=0,allow=1,remap=false)
    private Explosion tyr$blast(Level level, Entity focal, double x, double y, double z, float power,
                                 Level.ExplosionInteraction type, Operation<Explosion> original, @Coerce Object context) {
        return SpellTraining.psiExplosion(context,focal,()->original.call(level,focal,x,y,z,power,type));
    }
}
