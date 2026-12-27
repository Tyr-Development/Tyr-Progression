package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the active native helmet or suit may satisfy that provider's whole-set query. */
@Pseudo
@Mixin(targets={
    "velrondevs.botania.common.item.equipment.armor.terrasteel.TerrasteelArmorItem",
    "velrondevs.botania.common.item.equipment.armor.elementium.ElementiumArmorItem",
    "velrondevs.extrabotany.common.item.equipment.armor.goblin_slayer.GoblinSlayerArmorItem",
    "velrondevs.extrabotany.common.item.equipment.armor.shadow_warrior.ShadowWarriorArmorItem",
    "velrondevs.extrabotany.common.item.equipment.armor.pleiades_combat_maid.PleiadesCombatMaidArmorItem",
    "velrondevs.extrabotany.common.item.equipment.armor.miku.MikuArmorItem"
},remap=false)
abstract class BotanicalSetMixin {
    @Inject(method="hasArmorSetItem",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$set(Player p,EquipmentSlot slot,CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && BotanicalPowers.selected(p,this)) cir.setReturnValue(true);
    }
}
