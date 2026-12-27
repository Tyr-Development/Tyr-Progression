package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.AstralBindings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="hellfirepvp.astralsorcery.common.perk.source.provider.lumen.LumenBindingSourceProvider",remap=false)
abstract class AstralSourceMixin implements AstralBindings.Refresh {
    @Shadow protected abstract void update(ServerPlayer player);

    @Override public void tyr$refreshLumen(ServerPlayer p) { update(p); }

    @WrapOperation(method="updateSource(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"),
        remap=false,require=0)
    private ItemStack tyr$source(ItemStack real,Operation<ItemStack> original,ServerPlayer p,EquipmentSlot slot,ItemStack supplied) {
        return original.call(AstralBindings.role(p,slot,real));
    }
}
