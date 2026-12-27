package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.forge.Smithing;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Scale initial and subsequent material payments before clamping to missing wear. */
@Mixin(AnvilMenu.class)
abstract class RestorationMixin extends ItemCombinerMenu {
    protected RestorationMixin(MenuType<?> type,int id,Inventory inventory,ContainerLevelAccess access) {
        super(type,id,inventory,access);
    }

    @ModifyArg(method="createResult",at=@At(value="INVOKE",target="Ljava/lang/Math;min(II)I"),index=1,require=2)
    private int tyr$restore(int quarter) {
        return player instanceof ServerPlayer p ? (int)Math.floor(quarter*(1+.3*DomesticPaths.scholar(p,"restoration"))) : quarter;
    }

    @Inject(method="createResult",at=@At("TAIL"))
    private void tyr$finishAnvil(CallbackInfo ci) {
        if (player instanceof ServerPlayer p) {
            var menu=(AnvilMenu)(Object)this;
            int cost=menu.getCost();
            int adjusted=Smithing.finishAnvil(p,menu.getSlot(2).getItem(),cost);
            if (cost!=adjusted) menu.setMaximumCost(adjusted);
        }
    }

    // Native consumption can clear the whole slot or shrink it in place. Refund only
    // after an actual debit, and never refund a book, donor item or rename operation.
    @WrapMethod(method="onTake")
    private void tyr$conserve(Player owner,ItemStack result,Operation<Void> original) {
        var menu=(AnvilMenu)(Object)this;
        var material=menu.getSlot(1).getItem();
        if (!(owner instanceof ServerPlayer p) || !Smithing.preserve(p,menu.getSlot(0).getItem(),material)) {
            original.call(owner,result);
            return;
        }
        int before=material.getCount();
        var saved=material.copyWithCount(1);
        original.call(owner,result);
        var remaining=menu.getSlot(1).getItem();
        if (remaining.isEmpty() || (ItemStack.isSameItemSameComponents(remaining,saved) && remaining.getCount()<before))
            p.getInventory().placeItemBackInInventory(saved);
    }
}
