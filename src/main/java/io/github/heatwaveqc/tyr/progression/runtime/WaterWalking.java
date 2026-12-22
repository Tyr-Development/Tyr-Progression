package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.WaterWalkingPolicy;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A one-way floor for the owning client and the server's movement checks. */
public final class WaterWalking {
    private WaterWalking() {}
    private static final String POWER = "tyr_progression:water_walking";

    public static void register() {
        PassivePowers.register(POWER, p -> !NewbieMode.isNewbie(p) && ActiveEffects.has(p, "water_walk")
                ? Set.of("tyr_progression:owned_water_walking") : Set.of());
    }

    public static VoxelShape collision(Player player, FluidState fluid, BlockGetter level, BlockPos pos,
                                       CollisionContext context) {
        if (!fluid.is(FluidTags.WATER) || player.getAbilities().flying || player.isSwimming()) return Shapes.empty();
        if (!WaterWalkingPolicy.allowed(player.isCrouching(), player.isPassenger(),
                player.isUnderWater(), player.isFallFlying())) return Shapes.empty();
        // Let a long fall splash down normally instead of turning water into a damaging floor.
        if (player.fallDistance > player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)) return Shapes.empty();
        var surface = surface(fluid, level, pos, context);
        if (surface.isEmpty()) return surface;
        boolean allowed = player instanceof ServerPlayer server ? PassivePowers.active(server, POWER)
                : ClientPowerSnapshot.active(player, POWER);
        return allowed ? surface : Shapes.empty();
    }

    static VoxelShape surface(FluidState fluid, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context.isDescending() || !level.getFluidState(pos.above()).isEmpty()) return Shapes.empty();
        var shape = Shapes.box(0, 0, 0, 1, fluid.getOwnHeight(), 1);
        return context.isAbove(shape, pos, false) ? shape : Shapes.empty();
    }
}
