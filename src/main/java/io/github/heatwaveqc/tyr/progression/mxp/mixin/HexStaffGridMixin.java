package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.library.compat.OptionalReflection;
import io.github.heatwaveqc.tyr.progression.runtime.HexStaffFocus;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Hex 0.11.1-19 closes the screen in tick if the casting hand lost its staff.
 * Leave every deliberate close and the offhand staff path untouched. */
@Pseudo
@Mixin(targets = "at.petrak.hexcasting.client.gui.GuiSpellcasting", remap = false)
public abstract class HexStaffGridMixin {
    @WrapOperation(method = "tick()V", at = @At(value = "INVOKE",
        target = "Lat/petrak/hexcasting/client/gui/GuiSpellcasting;closeForReal()V"), require = 0, allow = 1, remap = false)
    private void tyr$closeUnlessFocused(@Coerce Object screen, Operation<Void> original) {
        if (!HexStaffFocus.selected(Minecraft.getInstance().player)
                || OptionalReflection.field(screen, "handOpenedWith") != InteractionHand.MAIN_HAND)
            original.call(screen);
    }
}
