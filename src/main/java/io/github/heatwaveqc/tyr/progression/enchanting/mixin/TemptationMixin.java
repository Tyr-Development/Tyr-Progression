package io.github.heatwaveqc.tyr.progression.enchanting.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.heatwaveqc.tyr.progression.runtime.ApothicTechniques;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TemptGoal.class)
public abstract class TemptationMixin {
    @ModifyReturnValue(method="shouldFollow",at=@At("RETURN"))
    private boolean tyr$tempt(boolean original, LivingEntity candidate) {
        return original || ApothicTechniques.tempting(candidate);
    }
}
