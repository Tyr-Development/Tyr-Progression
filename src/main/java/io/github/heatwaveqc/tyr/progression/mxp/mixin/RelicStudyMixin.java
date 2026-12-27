package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.StudyAddresses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shared lookup used by the native screen and its server packet handlers. */
@Pseudo
@Mixin(targets="it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils",remap=false)
public abstract class RelicStudyMixin {
    @Inject(method="gatherRelicStack",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void tyr$paid(Player player,int slot,CallbackInfoReturnable<ItemStack> result) {
        if (StudyAddresses.internal(slot)) result.setReturnValue(RelicAssimilation.study(player,slot));
    }
}
