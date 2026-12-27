package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native Relics handlers use these two item-specific queries. The two-argument
 * plural helper delegates to the predicate overload. No global Curios lookup is changed. */
@Pseudo
@Mixin(targets="it.hurts.sskirillss.relics.utils.EntityUtils",remap=false)
public abstract class RelicFinderMixin {
    @Inject(method="findEquippedCurio(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/Item;)Lnet/minecraft/world/item/ItemStack;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$one(Entity owner, Item item, CallbackInfoReturnable<ItemStack> result) {
        if (result.getReturnValue().isEmpty()) {
            var stack = RelicAssimilation.find(owner,item);
            if (!stack.isEmpty()) result.setReturnValue(stack);
        }
    }

    @Inject(method="findEquippedCurios(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/Item;Ljava/util/function/Predicate;)Ljava/util/List;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void tyr$matching(Entity owner, Item item, Predicate<ItemStack> match,
                                     CallbackInfoReturnable<List<ItemStack>> result) {
        if (result.getReturnValue().isEmpty()) {
            var stack = RelicAssimilation.find(owner,item);
            if (!stack.isEmpty() && match.test(stack)) result.setReturnValue(List.of(stack));
        }
    }
}
