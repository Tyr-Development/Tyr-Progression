package io.github.heatwaveqc.tyr.progression.mixin.domestic;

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
}
