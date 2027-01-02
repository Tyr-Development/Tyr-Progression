package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A native mana item only sees the bonus for the exact server-owned retained stack. */
@Pseudo
@Mixin(targets={
    "velrondevs.botania.common.item.ManaTabletItem$ManaItemImpl",
    "velrondevs.botania.common.item.equipment.bauble.BandOfManaItem$ManaItemImpl",
    "velrondevs.botania.common.item.equipment.bauble.GreaterBandOfManaItem$GreaterManaItemImpl",
    "velrondevs.masterfulbotany.common.item.equipment.bauble.GreatestManaRing$GreatestManaItemImpl"
},remap=false)
abstract class BotanicalCapacityMixin {
    @Unique private ItemStack tyr$retained;
    @Inject(method="<init>(Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"),require=0,remap=false)
    private void tyr$owner(ItemStack stack,CallbackInfo ci){tyr$retained=stack;}
    @ModifyReturnValue(method="getMaxMana",at=@At("RETURN"),require=0,remap=false)
    private int tyr$capacity(int original){return BotanicalPowers.capacity(tyr$retained,original);}
}
