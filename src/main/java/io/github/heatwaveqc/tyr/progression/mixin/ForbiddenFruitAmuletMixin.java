package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.MartialItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="pixlepix.auracascade.item.AuraItems",remap=false)
abstract class ForbiddenFruitAmuletMixin {
    @WrapOperation(method="onFoodFinished",at=@At(value="INVOKE",
        target="Lpixlepix/auracascade/item/AuraItems;isAccessoryEquipped(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/Item;)Z"),
        require=1,remap=false)
    private static boolean tyr$amulet(Player owner,Item item,Operation<Boolean> original){
        return original.call(owner,item)||MartialItems.fruit(owner);
    }
}
