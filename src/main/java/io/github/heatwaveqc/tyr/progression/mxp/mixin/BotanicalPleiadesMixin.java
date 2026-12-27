package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.BotanicalPowers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Keep native critical checks, damage tags, mana requests and target selection intact. */
@Pseudo
@Mixin(targets="velrondevs.extrabotany.common.item.equipment.armor.pleiades_combat_maid.PleiadesCombatMaidSuitItem$EventHandler",remap=false)
abstract class BotanicalPleiadesMixin {
    @WrapOperation(method={"onEntityAttacked","onPlayerAttacked"},
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"),require=0,remap=false)
    private static ItemStack tyr$armor(Player p,EquipmentSlot slot,Operation<ItemStack> original) {
        return BotanicalPowers.armor(p,slot,original.call(p,slot));
    }
}
