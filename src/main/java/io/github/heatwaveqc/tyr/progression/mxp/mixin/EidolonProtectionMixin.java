package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.curios.EidolonAccessories;
import java.util.Optional;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets={"alexthw.eidolon_repraised.common.item.curio.VoidAmuletItem",
    "alexthw.eidolon_repraised.common.item.curio.WardedMailItem"},remap=false)
abstract class EidolonProtectionMixin {
    @WrapOperation(method={"lambda$onDamage$0"},
        at=@At(value="INVOKE",target="Ltop/theillusivec4/curios/api/type/capability/ICuriosItemHandler;findFirstCurio(Lnet/minecraft/world/item/Item;)Ljava/util/Optional;"),
        require=0,remap=false)
    private static Optional<?> tyr$innerAccessory(@Coerce Object handler,Item item,Operation<Optional<?>> original) {
        return EidolonAccessories.lookup(handler,item,original.call(handler,item));
    }
}
