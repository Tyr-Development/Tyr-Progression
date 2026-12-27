package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.ChantMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.player.Player;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.Shadow;

/** Only the final delay after the last sign. Native gear still controls the cadence of signs. */
@Pseudo
@Mixin(targets="alexthw.eidolon_repraised.common.entity.ChantCasterEntity",remap=false)
public abstract class EidolonChantDelayMixin {
    @Shadow(remap=false) Player caster;
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lalexthw/eidolon_repraised/api/spells/Spell;getDelay()I"),
        require=0,remap=false)
    private int tyr$delay(@Coerce Object spell,Operation<Integer> original){
        return ChantMagic.delay(spell,caster,original.call(spell));
    }
}
