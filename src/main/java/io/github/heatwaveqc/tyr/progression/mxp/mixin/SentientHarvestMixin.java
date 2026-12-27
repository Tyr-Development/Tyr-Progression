package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.SentientPowers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.breakinblocks.neovitae.spiritus.SpiritusEventHandler",remap=false)
abstract class SentientHarvestMixin {
    @WrapOperation(method="onLivingDeath",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"),
        require=0,remap=false)
    private static ItemStack tyr$harvest(Player actor,Operation<ItemStack> original,LivingDeathEvent event) {
        return SentientPowers.harvest(event,original.call(actor));
    }
}
