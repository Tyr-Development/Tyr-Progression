package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.ChantMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.sugar.Local;

@Pseudo
@Mixin(targets="alexthw.eidolon_repraised.common.spell.HealSpell",remap=false)
public abstract class EidolonHealMixin {
    @ModifyArg(method="cast(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"),index=0,require=0,remap=false)
    private float tyr$amount(float amount,@Local(argsOnly=true) Player player){
        return ChantMagic.heal(player,amount);
    }
}
