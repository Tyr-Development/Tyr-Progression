package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.PassivePowerGrants;
import io.github.heatwaveqc.tyr.progression.core.MutationPowerPolicy;
import io.github.heatwaveqc.tyr.progression.network.PassivePowerNetwork.Snapshot;
import io.github.heatwaveqc.tyr.progression.network.PassivePowerNetwork;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;

/**
 * Single server-authoritative registry for HUD-invisible Progression abilities.
 * Providers DERIVE ownership from current persisted progression (never a
 * saved second entitlement). The owner receives a read-only snapshot.
 *
 * E.g. a future Hunter tracking ability registers a source provider without
 * inventing a separate status-effect or client-side command.
 */
public final class PassivePowers {
    private PassivePowers() {}
    private static final Map<String, Function<ServerPlayer, Set<String>>> PROVIDERS =
            new TreeMap<>();
    private static final Map<UUID, Snapshot> LAST_SENT = new HashMap<>();

    public static void register(String power, Function<ServerPlayer, Set<String>> sourceResolver) {
        PassivePowerGrants.validate(power);
        if (sourceResolver == null || PROVIDERS.putIfAbsent(power, sourceResolver) != null)
            throw new IllegalArgumentException("Duplicate/empty passive power provider " + power);
        if (PROVIDERS.size() > PassivePowerGrants.MAX_POWERS) {
            PROVIDERS.remove(power);
            throw new IllegalStateException("Too many passive power providers");
        }
    }

    /** Server-side gameplay hooks NEVER trust the cached/client projection. */
    public static boolean active(ServerPlayer player, String power) {
        if (player == null || player instanceof net.neoforged.neoforge.common.util.FakePlayer || !player.isAlive() || player.isSpectator() || player.isCreative())
            return false;
        if (IntrinsicFocus.handles(IntrinsicFocus.MONK,power)) return power.equals(IntrinsicFocus.projected(player));
        var resolver = PROVIDERS.get(power);
        return resolver != null && !resolver.apply(player).isEmpty();
    }

    private static PassivePowerGrants calculate(ServerPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return PassivePowerGrants.empty();
        var grants = new HashMap<String, Set<String>>();
        PROVIDERS.forEach((power, resolve) -> {
            var sources = resolve.apply(player);
            if (sources != null && !sources.isEmpty()) grants.put(power,sources);
        });
        String focus = IntrinsicFocus.projected(player);
        if (focus != null) grants.put(focus,Set.of(focus));
        return new PassivePowerGrants(grants);
    }

    /** Send on change, dimension change, first sight or recovery heartbeat; only mining prediction expires. */
    public static void reconcile(ServerPlayer player, boolean force) {
        if (player == null || player.getServer() == null) return;
        PastelPowers.reconcile(player);
        String dimension = player.level().dimension().location().toString();
        String encoded = calculate(player).encodeActive();
        String mutations=MutationPowerPolicy.encode(PermanentBuffs.active(player));
        String mining=MiningPrediction.encode(player);
        var value = new Snapshot(dimension,encoded,mutations,mining,ActiveEffects.attackPreviews(player),new PassivePowerNetwork.SpellPreview(
            IronAssimilation.bonuses(player),io.github.heatwaveqc.tyr.progression.runtime.forms.DragonManaCapacity.rates(player),AurealFocus.ticks(player),CarriedMagic.preview(player)));
        var old = LAST_SENT.put(player.getUUID(), value);
        if (force || !value.equals(old) || player.tickCount % 20 == 0)
            PassivePowerNetwork.send(player,value);
    }

    /** Death/logout/respawn clears only the transient network cache. */
    public static void forget(ServerPlayer player) {
        LAST_SENT.remove(player.getUUID());
    }
}
