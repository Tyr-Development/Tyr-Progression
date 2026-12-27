package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The outer click is one batch. Stamp before transfer so even split and merged results carry their own maker. */
@Mixin(AbstractContainerMenu.class)
abstract class PreparedCraftMixin {
    @WrapMethod(method="doClick")
    private void tyr$batch(int slot,int button,ClickType type,Player player,Operation<Void> original) {
        var menu=(AbstractContainerMenu)(Object)this;
        if (!(player instanceof ServerPlayer p)) {
            original.call(slot,button,type,player);
            return;
        }
        var reforge=io.github.heatwaveqc.tyr.progression.runtime.paths.forge.Smithing.observeReforge(menu,slot,p);
        if (reforge!=null) {
            original.call(slot,button,type,player);
            reforge.run();
            return;
        }
        var altar=io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GroveAltar.observe(menu,p);
        if (altar!=null) {
            original.call(slot,button,type,player);
            altar.run();
            return;
        }
        if (menu instanceof BrewingStandMenu && menu.getSlot(3).container instanceof BrewingStandBlockEntity stand) {
            var before=stand.getItem(3);
            int count=before.getCount();
            original.call(slot,button,type,player);
            var after=stand.getItem(3);
            if (after.isEmpty() && count>0) {
                stand.getPersistentData().remove("tyr_progression:brewer");
                stand.getPersistentData().remove("tyr_progression:ingredient");
                stand.setChanged();
            } else if (!after.isEmpty() && (after!=before || after.getCount()>count)) {
                stand.getPersistentData().putUUID("tyr_progression:brewer",p.getUUID());
                stand.getPersistentData().putString("tyr_progression:ingredient",after.getItem().toString());
                stand.setChanged();
            }
            return;
        }
        if (slot!=0 || menu.slots.isEmpty() || !(menu.getSlot(0) instanceof ResultSlot)) {
            original.call(slot,button,type,player);
            return;
        }
        Kitchen.begin();
        try {
            Runnable rollback=type==ClickType.QUICK_MOVE?() -> {}:Kitchen.prepare(menu,slot,p);
            try { original.call(slot,button,type,player); }
            finally { rollback.run(); }
        } finally { Kitchen.end(); }
    }

    @WrapOperation(method="doClick",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tyr$bulk(AbstractContainerMenu menu,Player player,int slot,Operation<ItemStack> original) {
        if (slot!=0 || !(player instanceof ServerPlayer p)) return original.call(menu,player,slot);
        var rollback=Kitchen.prepare(menu,slot,p);
        try { return original.call(menu,player,slot); }
        finally { rollback.run(); }
    }
}
