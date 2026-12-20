package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.BareZerker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the personal Fast Miner tick. An alchemy array is not a personal cast. */
@Pseudo
@Mixin(targets="com.breakinblocks.neovitae.api.sigil.effects.FastMinerSigilEffect",remap=false)
public abstract class PaidMinerMixin {
    @Inject(method="activeTick",at=@At("RETURN"),require=0,remap=false)
    private void tyr$miner(Level level, Player player, ItemStack stack, int slot, boolean selected, CallbackInfo ci) {
        BareZerker.mining(player,stack);
    }
}
