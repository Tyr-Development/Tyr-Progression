package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.EidolonTechniques;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only the third item check is CleavingAxeItem. Leave the Codex and Reaper gates intact. */
@Pseudo
@Mixin(targets="alexthw.eidolon_repraised.event.Events",remap=false)
public abstract class EidolonCleavingMixin {
    @WrapOperation(method="onDeath(Lnet/neoforged/neoforge/event/entity/living/LivingDropsEvent;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;",ordinal=2),
        require=0,allow=1,remap=false)
    private Item tyr$cleaver(ItemStack stack,Operation<Item> original,LivingDropsEvent event) {
        Item actual = original.call(stack);
        return stack.isEmpty() ? EidolonTechniques.cleaver(actual,event) : actual;
    }
    @WrapOperation(method="onDeath(Lnet/neoforged/neoforge/event/entity/living/LivingDropsEvent;)V",
        at=@At(value="INVOKE",target="Lalexthw/eidolon_repraised/event/Events;beheading(Lnet/neoforged/neoforge/event/entity/living/LivingDropsEvent;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;I)V"),
        require=0,allow=1,remap=false)
    private void tyr$cleavingLoot(LivingDropsEvent event,LivingEntity attacker,LivingEntity victim,int rank,Operation<Void> original) {
        original.call(event,attacker,victim,EidolonTechniques.beheadingLoot(rank,event,attacker));
    }
}
