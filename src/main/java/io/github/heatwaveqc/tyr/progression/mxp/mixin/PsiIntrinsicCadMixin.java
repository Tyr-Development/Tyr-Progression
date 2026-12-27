package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.heatwaveqc.tyr.progression.runtime.PsiFocus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="vazkii.psi.api.PsiAPI",remap=false)
abstract class PsiIntrinsicCadMixin {
    // PlayerData, battery regeneration, the native compiler and PsiTweaks all use this lookup.
    @ModifyReturnValue(method="getPlayerCAD",at=@At("RETURN"),require=0,remap=false)
    private static ItemStack tyr$innerCad(ItemStack original,Player player) {
        return original.isEmpty() ? PsiFocus.resolve(player) : original;
    }
}
