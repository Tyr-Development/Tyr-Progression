package io.github.heatwaveqc.tmm.transformations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tmm.transformations.magic.MahouCatalystDustBridge;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Compare the three shared dusts against Mahou's own feeding list without replacing the held stack. */
@Pseudo
@Mixin(targets = "stepsword.mahoutsukai.entity.fae.FaeEntity", remap = false)
public abstract class MahouFaeFoodMixin {
    @ModifyExpressionValue(
        method = "isFood(Lnet/minecraft/world/item/ItemStack;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;", remap = false),
        remap = false,
        require = 1,
        allow = 1
    )
    private Item tmm$compareSharedDust(Item original) {
        return MahouCatalystDustBridge.eligibilityItem(original);
    }
}
