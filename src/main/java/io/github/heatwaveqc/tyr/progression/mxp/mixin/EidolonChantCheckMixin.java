package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.ChantMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.player.Player;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

@Pseudo
@Mixin(targets="alexthw.eidolon_repraised.common.spell.StaticSpell",remap=false)
public abstract class EidolonChantCheckMixin {
    @ModifyExpressionValue(method="canCast(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lalexthw/eidolon_repraised/api/spells/SignSequence;)Z",
        at=@At(value="INVOKE",target="Lalexthw/eidolon_repraised/common/spell/StaticSpell;getCost()I"),require=0,remap=false)
    private int tyr$admission(int amount,@Local(argsOnly=true) Player player){
        return ChantMagic.cost(this,player,amount);
    }
}
