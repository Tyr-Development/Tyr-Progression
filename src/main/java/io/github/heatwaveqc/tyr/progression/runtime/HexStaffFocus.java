package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.Set;
import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/** The native staff opens Hex's own VM and pattern screen. Neither hand is replaced.
 * The focus is selected through normal exclusive skill activation. */

public final class HexStaffFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String POWER = "tyr_progression:hex_staff";
    private static final ResourceLocation STAFF = ResourceLocation.parse("hexcasting:staff/oak");
    private static boolean supported;
    HexStaffFocus() {}
    @Override public String id(){ return IntrinsicFocus.ROOT+"hex_staff"; }
    @Override public boolean supports(IntrinsicCasting.Input input){ return input==IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer player){ return supported; }
    @Override public boolean initiate(ServerPlayer player, IntrinsicCasting.Input input){
        if(!selected(player))return false;
        open(player);
        return true;
    }

    public static void register() {
        supported = ProviderVersions.from(NeoForgeProviderVersions.runtime())
                .exact("hexcasting", "0.11.1-19+neoforge.1.21.1");
        if (supported) PassivePowers.register(POWER, player ->
                PathPowers.rank(player, "monk/hex_staff") > 0 ? Set.of(POWER) : Set.of());
    }

    public static boolean selected(Player player) {
        if (!supported || player == null || !player.getMainHandItem().isEmpty()) return false;
        return player instanceof ServerPlayer server ? PassivePowers.active(server, POWER)
                : ClientPowerSnapshot.leased(player, POWER) && ClothingApi.isUnarmored(player);
    }

    public static void open(ServerPlayer player) {
        if (!selected(player) || player.isUsingItem() || player.isSleeping()
                || player.containerMenu != player.inventoryMenu) return;
        // The pinned ItemStaff.use reads the actual casting hand and the existing VM.
        // Sneaking, including the native clear-pattern packet, stays with the provider.
        BuiltInRegistries.ITEM.getOptional(STAFF).ifPresent(staff -> {
            if (staff.isEnabled(player.level().enabledFeatures()) && !player.getCooldowns().isOnCooldown(staff))
                staff.use(player.level(), player, InteractionHand.MAIN_HAND);
        });
    }

    /** A queued pattern cannot spend Media after losing the empty-hand focus.
     * Native staff and off-hand casts continue through the original path. */
    public static boolean rejectPattern(ServerPlayer player, Object message) {
        return supported && player.getMainHandItem().isEmpty()
                && io.github.heatwaveqc.tyr.library.compat.OptionalReflection.call(message, "handUsed") == InteractionHand.MAIN_HAND
                && !selected(player);
    }
}
