package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Apply a brewed duration to the drinker, never to a splash or coated projectile. */
@Mixin(PotionItem.class)
abstract class HearthPotionMixin {
    @WrapOperation(method="finishUsingItem",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/item/alchemy/PotionContents;forEachEffect(Ljava/util/function/Consumer;)V"))
    private void tyr$drink(PotionContents contents,Consumer<MobEffectInstance> effects,Operation<Void> original,
                            @Local(argsOnly=true) ItemStack stack,@Local(argsOnly=true) LivingEntity user) {
        if (user instanceof ServerPlayer p) {
            Consumer<MobEffectInstance> apply=effect -> effects.accept(Kitchen.potion(p,stack,effect));
            original.call(contents,apply);
        } else original.call(contents,effects);
    }
}
