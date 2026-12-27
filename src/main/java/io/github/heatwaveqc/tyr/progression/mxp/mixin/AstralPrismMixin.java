package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.AstralBindings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="hellfirepvp.astralsorcery.common.event.helper.EnchantmentModifierHelper",remap=false)
abstract class AstralPrismMixin {
    @Inject(method="findEnchantmentModifiers",at=@At("RETURN"),cancellable=true,remap=false,require=0)
    private static void tyr$roll(Player player,CallbackInfoReturnable<List<ItemStack>> cir) {
        var prism=AstralBindings.prism(player,cir.getReturnValue());
        if (prism.isEmpty()) return;
        var list=new ArrayList<>(cir.getReturnValue());
        list.add(prism);
        cir.setReturnValue(list);
    }
}
