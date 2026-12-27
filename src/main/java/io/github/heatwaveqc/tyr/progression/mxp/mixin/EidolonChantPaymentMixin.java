package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.ChantMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.sugar.Local;

@Pseudo
@Mixin(targets={"alexthw.eidolon_repraised.common.spell.FrostSpell",
    "alexthw.eidolon_repraised.common.spell.HealSpell",
    "alexthw.eidolon_repraised.common.spell.FireTouchSpell",
    "alexthw.eidolon_repraised.common.spell.LightSpell",
    "alexthw.eidolon_repraised.common.spell.WaterSpell"},remap=false)
public abstract class EidolonChantPaymentMixin {
    @ModifyArg(method="cast(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V",
        at=@At(value="INVOKE",target="Lalexthw/eidolon_repraised/api/capability/IMana;expendMana(Lnet/minecraft/world/entity/player/Player;I)V"),
        index=1,require=0,remap=false)
    private int tyr$debit(int amount,@Local(argsOnly=true) Player player){
        return ChantMagic.cost(this,player,amount);
    }
}
