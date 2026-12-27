package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.curios.CurioAccess;
import io.github.heatwaveqc.tyr.progression.foundation.CurioCapacityMath;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Iron's 3.16.4: reuse native spell container validation, deduplication and selection. */
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.api.magic.SpellSelectionManager", remap = false)
public abstract class IronMultiSpellbookMixin {
    @Invoker(value = "initItem", remap = false)
    protected abstract void tmm$initItem(ItemStack stack, String equipmentSlot);

    @Inject(method = "initCurioItems", at = @At("HEAD"), remap = false, require = 1)
    private void tyr$booksWithoutPrimary(Player player, CallbackInfo ci) {
        tyr$indexedBooks(player,true);
    }

    @Inject(method = "initCurioItems", at = @At("TAIL"), remap = false, require = 1)
    private void tyr$booksWithPrimary(Player player, CallbackInfo ci) {
        tyr$indexedBooks(player,false);
    }

    @org.spongepowered.asm.mixin.Unique
    private void tyr$indexedBooks(Player player,boolean before) {
        int slots=CurioAccess.spellbookSlots(player);
        if(slots<2)return;
        // Curios findCurio(slot,index) already excludes inactive slots. Leave the
        // primary to Iron's and keep the real index even when earlier slots are empty.
        boolean primary=!CurioAccess.equipped(player,"spellbook",0).isEmpty();
        CurioCapacityMath.visitSecondary(slots,primary,before,index->{
            ItemStack stack=CurioAccess.equipped(player,"spellbook",index);
            if(!stack.isEmpty())tmm$initItem(stack,CurioCapacityMath.bookId(index));
        });
    }
}
