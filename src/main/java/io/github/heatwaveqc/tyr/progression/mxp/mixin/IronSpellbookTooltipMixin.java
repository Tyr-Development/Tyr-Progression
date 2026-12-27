package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.curios.CurioAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Iron's 3.16.4 client tooltip: preserve exact stack identity and local spell
 * index, accepting the selected indexed secondary book as a spellbook. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.item.SpellBook",remap=false)
public abstract class IronSpellbookTooltipMixin {
    @Redirect(method="appendHoverText",at=@At(value="INVOKE",
        target="Lio/redspace/ironsspellbooks/api/util/Utils;getPlayerSpellbookStack(Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/item/ItemStack;"),require=1,remap=false)
    private ItemStack tyr$selectedBook(Player player) {
        return CurioAccess.selectedSpellbookForTooltip(player);
    }

    @Redirect(method="appendHoverText",at=@At(value="INVOKE",target="Ljava/lang/String;equals(Ljava/lang/Object;)Z"),require=1,remap=false)
    private boolean tyr$bookIdentity(String actual,Object expected) {
        return actual.equals(expected) || ("spellbook".equals(expected)
            && io.github.heatwaveqc.tyr.progression.foundation.CurioCapacityMath.bookSlot(actual)>0);
    }
}
