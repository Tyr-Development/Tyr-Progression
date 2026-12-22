package io.github.heatwaveqc.tyr.progression.mixin;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.heatwaveqc.tyr.progression.client.ClientVision;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apply earned water sight after More Darkness sets murky water at the default TAIL order (1000). */
@Mixin(FogRenderer.class)
public abstract class WaterVisionMixin {
    @Inject(method="setupFog(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/FogRenderer$FogMode;FZF)V",
        at=@At("TAIL"), order=1100, require=1)
    private static void tyr$waterVision(Camera camera, FogRenderer.FogMode mode, float far,
                                        boolean thickFog, float partialTick, CallbackInfo ci) {
        if (!ClientVision.clearWater(camera)) return;
        RenderSystem.setShaderFogStart(far - Math.clamp(far / 10f, 4f, 64f));
        RenderSystem.setShaderFogEnd(far);
        RenderSystem.setShaderFogShape(FogShape.CYLINDER);
    }
}
