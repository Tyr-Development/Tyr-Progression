package io.github.heatwaveqc.tyr.progression.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GroveAltar;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native altar processing finishes outside the crafting-table result slot. */
@Pseudo
@Mixin(targets="com.saphienyako.feywild.block.entity.FeyAltarBlockEntity",remap=false)
abstract class GroveAltarMixin {
    @Shadow(remap=false) public abstract IItemHandler getItemHandler();

    @Inject(method="craftItem()V",at=@At("RETURN"),require=0,remap=false)
    private void tyr$completed(CallbackInfo ci) {
        GroveAltar.completed((BlockEntity)(Object)this,getItemHandler());
    }
}
