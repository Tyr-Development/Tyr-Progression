package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Untouched vanilla tables are consumed exactly once, including empty rolls. */
@Mixin(RandomizableContainer.class)
interface FieldContainerMixin {
    @Inject(method="unpackLootTable",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/storage/loot/LootTable;fill(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V",shift=At.Shift.AFTER))
    private void tyr$discovered(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer p) Fieldwork.opened(p);
    }
}
